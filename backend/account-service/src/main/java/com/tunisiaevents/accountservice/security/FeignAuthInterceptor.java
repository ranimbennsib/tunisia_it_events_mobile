package com.tunisiaevents.accountservice.security;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FeignAuthInterceptor implements RequestInterceptor {

    private final ServiceTokenProvider tokens;

    @Override
    public void apply(RequestTemplate template) {
        template.header("Authorization", "Bearer " + tokens.getToken());
    }
}