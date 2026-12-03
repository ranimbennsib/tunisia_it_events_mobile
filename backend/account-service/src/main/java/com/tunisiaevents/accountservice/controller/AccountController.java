package com.tunisiaevents.accountservice.controller;

import com.tunisiaevents.accountservice.dto.AccountResponse;
import com.tunisiaevents.accountservice.dto.UpdateAccountRequest;
import com.tunisiaevents.accountservice.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping("/me")
    public ResponseEntity<AccountResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(AccountResponse.from(accountService.currentAccount(jwt)));
    }

    @PutMapping("/me")
    public ResponseEntity<AccountResponse> update(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody UpdateAccountRequest request) {
        return ResponseEntity.ok(accountService.update(jwt, request));
    }
}