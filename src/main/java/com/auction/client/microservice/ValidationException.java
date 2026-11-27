package com.auction.client.microservice;

public class ValidationException extends Exception {
    public ValidationException(String message) {
        super(message);
    }
}