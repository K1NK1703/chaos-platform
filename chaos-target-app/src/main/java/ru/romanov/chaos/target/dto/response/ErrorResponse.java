package ru.romanov.chaos.target.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record ErrorResponse(

        @JsonProperty("errorCode")
        String errorCode,

        @JsonProperty("message")
        String message,

        @JsonProperty("timestamp")
        LocalDateTime timestamp
        
) {}
