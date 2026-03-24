package ru.romanov.chaos.target.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ru.romanov.chaos.target.util.constants.ValidationLimits;
import ru.romanov.chaos.target.util.constants.ValidationMessages;

public record ItemRequest(

        @JsonProperty("name")
        @NotBlank(message = ValidationMessages.NAME_BLANK)
        @Size(max = ValidationLimits.MAX_NAME_LENGTH, message = ValidationMessages.NAME_TOO_LONG)
        String name,

        @JsonProperty("description")
        @Size(max = ValidationLimits.MAX_DESCRIPTION_LENGTH, message = ValidationMessages.DESCRIPTION_TOO_LONG)
        String description

) {}
