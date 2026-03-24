package ru.romanov.chaos.target.exception;

public abstract class TargetException extends RuntimeException {

    protected TargetException(String message) {
        super(message);
    }

    protected TargetException(String message, Throwable cause) {
        super(message, cause);
    }
}
