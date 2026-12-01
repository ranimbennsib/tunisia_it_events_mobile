package com.tunisiaevents.accountservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "profile-service", fallbackFactory = ProfileClientFallbackFactory.class)
public interface ProfileClient {

    @PostMapping("/internal/profiles")
    void createProfile(@RequestBody Map<String, Object> body);

    @DeleteMapping("/internal/profiles/{accountId}")
    void deleteProfile(@PathVariable("accountId") Long accountId);
}