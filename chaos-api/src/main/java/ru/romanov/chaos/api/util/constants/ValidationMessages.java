package ru.romanov.chaos.api.util.constants;

public final class ValidationMessages {

    private ValidationMessages() {}

    public static final String FILE_EMPTY = "File must not be empty";
    public static final String FILE_TOO_LARGE = "File size exceeds the maximum allowed size of 1 MB";
    public static final String FILE_INVALID_TYPE = "Invalid file type. Only .yml and .yaml files are allowed";
}
