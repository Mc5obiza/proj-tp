package com.medapp.authservice.exception;

public class InvalidRegistrationRoleException extends RuntimeException {

    public InvalidRegistrationRoleException() {
        super("The ADMIN role cannot be assigned during public registration");
    }
}