package com.tunisiaevents.accountservice.client;

import com.tunisiaevents.accountservice.exception.ProfileRejectedException;
import com.tunisiaevents.accountservice.exception.ProfileServiceUnavailableException;
import feign.FeignException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ProfileClientFallbackFactory implements FallbackFactory<ProfileClient> {

    @Override
    public ProfileClient create(Throwable cause) {
        return new ProfileClient() {

            @Override
            public void createProfile(Map<String, Object> body) {
                if (cause instanceof FeignException fe
                        && (fe.status() == 400 || fe.status() == 409 || fe.status() == 422)) {
                    throw new ProfileRejectedException(
                            "Profile rejected by profile-service (HTTP " + fe.status() + ")");
                }
                throw new ProfileServiceUnavailableException(
                        "Profile service is unavailable, please try again later");
            }

            @Override
            public void deleteProfile(Long accountId) {
                // profil déjà absent : rien à supprimer
                if (cause instanceof FeignException fe && fe.status() == 404) {
                    return;
                }
                throw new ProfileServiceUnavailableException(
                        "Could not delete profile of account " + accountId);
            }
        };
    }
}