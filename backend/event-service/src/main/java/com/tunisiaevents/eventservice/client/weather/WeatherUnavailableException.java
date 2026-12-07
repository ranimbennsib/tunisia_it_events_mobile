package com.tunisiaevents.eventservice.client.weather;

// Levée par les fallbacks quand Open-Meteo ne répond pas (panne, délai dépassé, circuit ouvert)
public class WeatherUnavailableException extends RuntimeException {
    public WeatherUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
