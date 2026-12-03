package com.tunisiaevents.profileservice.client;

// Seuls les champs utiles de la réponse de /api/accounts/me
public record AccountSummary(Long id, String role) {}