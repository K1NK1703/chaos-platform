package ru.romanov.chaos.api.validation;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import ru.romanov.chaos.api.exception.ChaosValidationException;
import ru.romanov.chaos.api.util.constants.ValidationLimits;
import ru.romanov.chaos.api.util.constants.ValidationMessages;

@Component
public class ComposeFileValidator {

    public void validate(MultipartFile file) {
        if (file.isEmpty()) {
            throw new ChaosValidationException(ValidationMessages.FILE_EMPTY);
        }
        if (file.getSize() > ValidationLimits.MAX_COMPOSE_FILE_SIZE_BYTES) {
            throw new ChaosValidationException(ValidationMessages.FILE_TOO_LARGE);
        }
        if (!isYamlFile(file)) {
            throw new ChaosValidationException(ValidationMessages.FILE_INVALID_TYPE);
        }
    }

    private boolean isYamlFile(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename != null) {
            String lower = filename.toLowerCase();
            if (lower.endsWith(".yml") || lower.endsWith(".yaml")) {
                return true;
            }
        }
        String contentType = file.getContentType();
        return contentType != null && (
                contentType.equals("application/yaml") ||
                contentType.equals("application/x-yaml") ||
                contentType.equals("text/yaml")
        );
    }
}
