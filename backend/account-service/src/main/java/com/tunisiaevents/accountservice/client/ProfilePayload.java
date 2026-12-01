package com.tunisiaevents.accountservice.client;

import com.tunisiaevents.accountservice.entity.Role;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ProfilePayload {

    private static final List<String> PROFILE_FIELDS = List.of(
            "occupation", "institution",
            "organizationName", "description", "website", "logo");

    private ProfilePayload() {}

    public static Map<String, Object> of(Long accountId, Role role, Map<String, Object> profile) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accountId", accountId);
        body.put("role", role == Role.ADMIN ? "ADMINISTRATOR" : role.name());
        for (String field : PROFILE_FIELDS) {
            Object value = profile.get(field);
            if (value != null) {
                body.put(field, value);
            }
        }
        return body;
    }
}