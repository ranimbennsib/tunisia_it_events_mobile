package com.tunisiaevents.profileservice.client;

import com.tunisiaevents.profileservice.exception.AccountServiceUnavailableException;
import com.tunisiaevents.profileservice.exception.OperationNotAllowedException;
import feign.FeignException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class AccountClientFallbackFactory implements FallbackFactory<AccountClient> {

    @Override
    public AccountClient create(Throwable cause) {
        return authorization -> {
            if (cause instanceof FeignException fe
                    && (fe.status() == 401 || fe.status() == 403)) {
                throw new OperationNotAllowedException("Account service refused the token");
            }
            throw new AccountServiceUnavailableException(
                    "Account service is unavailable, please try again later");
        };
    }
}