package com.tunisiaevents.profileservice.exception;

public class OperationNotAllowedException extends RuntimeException {
    public OperationNotAllowedException(String message) { super(message); }
}