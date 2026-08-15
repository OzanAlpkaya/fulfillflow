package com.ozanalpkaya.fulfillflow.customer.exception;

public class CustomerEmailAlreadyExistsException extends RuntimeException {

    public CustomerEmailAlreadyExistsException(String email) {
        super("Customer email already exists: " + email);
    }
}
