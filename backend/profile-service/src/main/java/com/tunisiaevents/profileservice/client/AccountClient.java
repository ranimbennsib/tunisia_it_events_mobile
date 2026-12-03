package com.tunisiaevents.profileservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "account-service", fallbackFactory = AccountClientFallbackFactory.class)
public interface AccountClient {

    // Le jeton de l'utilisateur est transmis tel quel à l'Account Service
    @GetMapping("/api/accounts/me")
    AccountSummary me(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);
}