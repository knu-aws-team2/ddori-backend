package com.knuawsteam2.backend.alert;

public class EasyMessageConversionException extends RuntimeException {

    public EasyMessageConversionException(String message) {
        super(message);
    }

    public EasyMessageConversionException(String message, Throwable cause) {
        super(message, cause);
    }
}
