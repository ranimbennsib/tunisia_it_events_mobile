package com.tunisiaevents.accountservice.exception;

public class ProfileServiceUnavailableException extends RuntimeException {
    public ProfileServiceUnavailableException(String message) {
        super(message);
    }
}