package com.tunisiaevents.profileservice.controller;

import com.tunisiaevents.profileservice.dto.ProfileResponse;
import com.tunisiaevents.profileservice.service.ProfileService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/profiles")
public class AdminProfileController {

    private final ProfileService profileService;

    public AdminProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<ProfileResponse> get(@PathVariable Long accountId) {
        return ResponseEntity.ok(profileService.getByAccountId(accountId));
    }
}