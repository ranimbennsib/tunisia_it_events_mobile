package com.tunisiaevents.eventservice.service;

import com.tunisiaevents.eventservice.client.weather.ForecastClient;
import com.tunisiaevents.eventservice.client.weather.ForecastResponse;
import com.tunisiaevents.eventservice.client.weather.GeocodingClient;
import com.tunisiaevents.eventservice.client.weather.GeocodingResponse;
import com.tunisiaevents.eventservice.client.weather.WeatherUnavailableException;
import com.tunisiaevents.eventservice.dto.EventResponse;
import com.tunisiaevents.eventservice.dto.WeatherResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Service externe : météo prévue dans la ville de l'événement, le jour de l'événement.
 * 1. géocodage de la ville (Open-Meteo Geocoding) -> latitude / longitude
 * 2. prévisions journalières (Open-Meteo Forecast) pour la date de l'événement
 * Les deux appels passent par Feign + circuit breaker Resilience4j.
 */
@Service
public class WeatherService {

    public static final String SOURCE_API = "open-meteo";
    public static final String SOURCE_FALLBACK = "fallback";

    private final UserEventService userEventService;
    private final GeocodingClient geocodingClient;
    private final ForecastClient forecastClient;
    private final ZoneId zone;
    private final String countryCode;
    private final int forecastDays;

    public WeatherService(UserEventService userEventService,
                          GeocodingClient geocodingClient,
                          ForecastClient forecastClient,
                          @Value("${weather.timezone:Africa/Tunis}") String timezone,
                          @Value("${weather.country-code:TN}") String countryCode,
                          @Value("${weather.forecast-days:16}") int forecastDays) {
        this.userEventService = userEventService;
        this.geocodingClient = geocodingClient;
        this.forecastClient = forecastClient;
        this.zone = ZoneId.of(timezone);
        this.countryCode = countryCode;
        this.forecastDays = forecastDays;
    }

    public WeatherResponse forEvent(Long eventId) {
        // même règle que GET /api/events/{id} : 404 si l'événement n'existe pas ou n'est pas approuvé
        EventResponse event = userEventService.getById(eventId);

        String city = cleanCity(event.city());
        LocalDate today = LocalDate.now(zone);
        LocalDate start = event.startDate().toLocalDate();
        LocalDate end = event.endDate().toLocalDate();

        if (city == null) {
            return WeatherResponse.unavailable(eventId, null, start,
                    "Ville de l'événement non renseignée", null);
        }
        if (end.isBefore(today)) {
            return WeatherResponse.unavailable(eventId, city, start,
                    "Événement terminé : pas de prévision météo", null);
        }

        // événement déjà commencé (sur plusieurs jours) : météo d'aujourd'hui
        LocalDate date = start.isBefore(today) ? today : start;

        // Open-Meteo ne prévoit que les 16 prochains jours (aujourd'hui compris)
        LocalDate lastForecastDay = today.plusDays(forecastDays - 1L);
        if (date.isAfter(lastForecastDay)) {
            return WeatherResponse.unavailable(eventId, city, date,
                    "Prévision disponible à partir du " + date.minusDays(forecastDays - 1L), null);
        }

        try {
            GeocodingResponse geo = geocodingClient.search(city, 1, "fr", countryCode);
            if (geo == null || geo.results() == null || geo.results().isEmpty()) {
                return WeatherResponse.unavailable(eventId, city, date,
                        "Ville introuvable dans le service météo : " + city, SOURCE_API);
            }
            GeocodingResponse.Place place = geo.results().get(0);

            ForecastResponse forecast = forecastClient.dailyForecast(
                    place.latitude(), place.longitude(), ForecastClient.DAILY_FIELDS,
                    zone.getId(), date.toString(), date.toString());

            ForecastResponse.Daily daily = forecast == null ? null : forecast.daily();
            if (daily == null || daily.time() == null || daily.time().isEmpty()) {
                return WeatherResponse.unavailable(eventId, city, date,
                        "Aucune prévision renvoyée pour cette date", SOURCE_API);
            }

            Integer code = first(daily.weatherCode());
            return new WeatherResponse(
                    eventId,
                    place.name(),
                    date,
                    true,
                    null,
                    SOURCE_API,
                    place.latitude(),
                    place.longitude(),
                    code,
                    WeatherCodes.describe(code),
                    first(daily.temperatureMin()),
                    first(daily.temperatureMax()),
                    first(daily.precipitationProbabilityMax()),
                    first(daily.windSpeedMax()));

        } catch (WeatherUnavailableException e) {
            // réponse de secours : la page de l'événement reste utilisable sans la météo
            return WeatherResponse.unavailable(eventId, city, date,
                    "Service météo indisponible pour le moment, réessayez plus tard", SOURCE_FALLBACK);
        }
    }

    // "Sousse, Tunisie" -> "Sousse" ; vide -> null
    private static String cleanCity(String city) {
        if (city == null) {
            return null;
        }
        String name = city.split(",")[0].trim();
        return name.isEmpty() ? null : name;
    }

    private static <T> T first(List<T> values) {
        return values == null || values.isEmpty() ? null : values.get(0);
    }
}
