package com.tunisiaevents.apigateway.config;

import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import org.springframework.cloud.gateway.discovery.DiscoveryClientRouteDefinitionLocator;
import org.springframework.cloud.gateway.discovery.DiscoveryLocatorProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DynamicRoutesConfig {

    @Bean
    public DiscoveryClientRouteDefinitionLocator dynamicRoutes(ReactiveDiscoveryClient rdc,
                                                               DiscoveryLocatorProperties dlp) {
        dlp.setLowerCaseServiceId(true);
        dlp.setIncludeExpression(
                "!serviceId.equalsIgnoreCase('api-gateway') and !serviceId.equalsIgnoreCase('config-service')");
        return new DiscoveryClientRouteDefinitionLocator(rdc, dlp);
    }
}