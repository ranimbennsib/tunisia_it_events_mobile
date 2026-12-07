package com.tunisiaevents.eventservice.client.weather;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

// Circuit breaker : appelé quand le géocodage Open-Meteo échoue ou que le circuit est ouvert
@Component
public class GeocodingClientFallbackFactory implements FallbackFactory<GeocodingClient> {

    private static final Logger log = LoggerFactory.getLogger(GeocodingClientFallbackFactory.class);

    @Override
    public GeocodingClient create(Throwable cause) {
        return (city, count, language, countryCode) -> {
            log.warn("Open-Meteo (géocodage) indisponible pour '{}' : {}", city, cause.toString());
            throw new WeatherUnavailableException("Géocodage Open-Meteo indisponible", cause);
        };
    }
}
