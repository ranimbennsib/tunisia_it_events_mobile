package com.tunisiaevents.eventservice.client.weather;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// Réponse JSON de /v1/forecast : une liste de valeurs par jour pour chaque mesure
public record ForecastResponse(Daily daily) {

    public record Daily(
            List<String> time,
            @JsonProperty("weather_code") List<Integer> weatherCode,
            @JsonProperty("temperature_2m_max") List<Double> temperatureMax,
            @JsonProperty("temperature_2m_min") List<Double> temperatureMin,
            @JsonProperty("precipitation_probability_max") List<Integer> precipitationProbabilityMax,
            @JsonProperty("wind_speed_10m_max") List<Double> windSpeedMax
    ) {
    }
}
