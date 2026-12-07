package com.tunisiaevents.eventservice.client.weather;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Service externe : API publique de géocodage Open-Meteo (gratuite, sans clé).
 * L'attribut url fixe l'adresse : ce client ne passe donc pas par Eureka.
 * Exemple : GET https://geocoding-api.open-meteo.com/v1/search?name=Sousse&count=1&language=fr&countryCode=TN
 */
@FeignClient(name = "open-meteo-geocoding",
        url = "${weather.geocoding-url:https://geocoding-api.open-meteo.com}",
        fallbackFactory = GeocodingClientFallbackFactory.class)
public interface GeocodingClient {

    @GetMapping("/v1/search")
    GeocodingResponse search(@RequestParam("name") String city,
                             @RequestParam("count") int count,
                             @RequestParam("language") String language,
                             @RequestParam("countryCode") String countryCode);
}
