package ru.romanov.chaos.api.exception;

public abstract class ChaosException extends RuntimeException {

    protected ChaosException(String message) {
        super(message);
    }

    protected ChaosException(String message, Throwable cause) {
        super(message, cause);
    }
}
