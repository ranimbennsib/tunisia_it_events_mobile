package com.tunisiaevents.eventservice.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

/**
 * Météo prévue pour un événement.
 * available = false : pas de prévision (événement trop lointain ou terminé, ville inconnue,
 * ou Open-Meteo indisponible) ; le motif est dans message.
 * source = "open-meteo" (réponse réelle) ou "fallback" (réponse de secours du circuit breaker).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WeatherResponse(
        Long eventId,
        String city,
        LocalDate date,
        boolean available,
        String message,
        String source,
        Double latitude,
        Double longitude,
        Integer weatherCode,
        String description,
        Double temperatureMin,
        Double temperatureMax,
        Integer precipitationProbability,
        Double windSpeedMax
) {

    public static WeatherResponse unavailable(Long eventId, String city, LocalDate date,
                                              String message, String source) {
        return new WeatherResponse(eventId, city, date, false, message, source,
                null, null, null, null, null, null, null, null);
    }
}
