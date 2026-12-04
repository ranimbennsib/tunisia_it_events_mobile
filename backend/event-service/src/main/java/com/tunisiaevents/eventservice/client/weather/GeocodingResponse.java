package com.tunisiaevents.eventservice.client.weather;

import java.util.List;

// Réponse JSON de /v1/search (seuls les champs utiles sont lus)
public record GeocodingResponse(List<Place> results) {

    public record Place(String name,
                        double latitude,
                        double longitude,
                        String country,
                        String admin1) {
    }
}
