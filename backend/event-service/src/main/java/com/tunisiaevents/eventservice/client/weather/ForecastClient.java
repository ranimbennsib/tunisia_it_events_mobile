package com.tunisiaevents.eventservice.client.weather;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Service externe : API publique de prévisions Open-Meteo (gratuite, sans clé).
 * Exemple : GET https://api.open-meteo.com/v1/forecast?latitude=35.82&longitude=10.63
 *           &daily=weather_code,temperature_2m_max,...&timezone=Africa/Tunis&start_date=2026-12-10&end_date=2026-12-10
 */
@FeignClient(name = "open-meteo-forecast",
        url = "${weather.forecast-url:https://api.open-meteo.com}",
        fallbackFactory = ForecastClientFallbackFactory.class)
public interface ForecastClient {

    String DAILY_FIELDS =
            "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max";

    @GetMapping("/v1/forecast")
    ForecastResponse dailyForecast(@RequestParam("latitude") double latitude,
                                   @RequestParam("longitude") double longitude,
                                   @RequestParam("daily") String daily,
                                   @RequestParam("timezone") String timezone,
                                   @RequestParam("start_date") String startDate,
                                   @RequestParam("end_date") String endDate);
}
