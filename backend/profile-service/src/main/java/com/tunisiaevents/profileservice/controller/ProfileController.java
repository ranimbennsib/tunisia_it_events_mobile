package com.tunisiaevents.profileservice.controller;

import com.tunisiaevents.profileservice.dto.ProfileResponse;
import com.tunisiaevents.profileservice.dto.UpdateProfileRequest;
import com.tunisiaevents.profileservice.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profiles")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> me(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return ResponseEntity.ok(profileService.me(authorization));
    }

    @PutMapping("/me")
    public ResponseEntity<ProfileResponse> update(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(profileService.updateMe(authorization, request));
    }

    @GetMapping("/organizers/{accountId}")
    public ResponseEntity<ProfileResponse> organizer(@PathVariable Long accountId) {
        return ResponseEntity.ok(profileService.organizerProfile(accountId));
    }
}