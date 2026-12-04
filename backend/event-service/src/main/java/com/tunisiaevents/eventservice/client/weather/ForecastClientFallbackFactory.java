package com.tunisiaevents.eventservice.client.weather;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

// Circuit breaker : appelé quand les prévisions Open-Meteo échouent ou que le circuit est ouvert
@Component
public class ForecastClientFallbackFactory implements FallbackFactory<ForecastClient> {

    private static final Logger log = LoggerFactory.getLogger(ForecastClientFallbackFactory.class);

    @Override
    public ForecastClient create(Throwable cause) {
        return (latitude, longitude, daily, timezone, startDate, endDate) -> {
            log.warn("Open-Meteo (prévisions) indisponible : {}", cause.toString());
            throw new WeatherUnavailableException("Prévisions Open-Meteo indisponibles", cause);
        };
    }
}
