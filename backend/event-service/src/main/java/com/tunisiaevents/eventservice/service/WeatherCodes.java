package com.tunisiaevents.eventservice.service;

// Codes météo WMO renvoyés par Open-Meteo (champ weather_code) -> libellé français
final class WeatherCodes {

    private WeatherCodes() {
    }

    static String describe(Integer code) {
        if (code == null) {
            return null;
        }
        return switch (code) {
            case 0 -> "Ciel dégagé";
            case 1 -> "Plutôt dégagé";
            case 2 -> "Partiellement nuageux";
            case 3 -> "Couvert";
            case 45, 48 -> "Brouillard";
            case 51, 53, 55 -> "Bruine";
            case 56, 57 -> "Bruine verglaçante";
            case 61 -> "Pluie faible";
            case 63 -> "Pluie modérée";
            case 65 -> "Pluie forte";
            case 66, 67 -> "Pluie verglaçante";
            case 71, 73, 75, 77 -> "Neige";
            case 80, 81, 82 -> "Averses de pluie";
            case 85, 86 -> "Averses de neige";
            case 95 -> "Orage";
            case 96, 99 -> "Orage avec grêle";
            default -> "Code météo " + code;
        };
    }
}
