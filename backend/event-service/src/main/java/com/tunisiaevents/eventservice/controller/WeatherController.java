package com.tunisiaevents.eventservice.controller;

import com.tunisiaevents.eventservice.dto.WeatherResponse;
import com.tunisiaevents.eventservice.service.WeatherService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Public (GET /api/events/** est ouvert dans SecurityConfig) : météo prévue pour un événement approuvé
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class WeatherController {

    private final WeatherService weatherService;

    @GetMapping("/{id}/weather")
    public WeatherResponse weather(@PathVariable Long id) {
        return weatherService.forEvent(id);
    }
}
