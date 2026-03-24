package ru.romanov.chaos.target.util.constants;

public final class ValidationLimits {

    private ValidationLimits() {}

    public static final int MAX_NAME_LENGTH = 255;
    public static final int MAX_DESCRIPTION_LENGTH = 1000;

    public static final int DEFAULT_SLOW_DELAY_MS = 3000;
    public static final int DEFAULT_STRESS_ITERATIONS = 1_000_000;
}
