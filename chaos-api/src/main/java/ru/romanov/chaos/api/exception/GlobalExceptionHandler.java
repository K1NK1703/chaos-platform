package ru.romanov.chaos.api.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.romanov.chaos.api.dto.response.ErrorResponse;
import ru.romanov.chaos.api.util.ClockUtil;
import ru.romanov.chaos.api.util.constants.ErrorMessages;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ChaosValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(ChaosValidationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("VALIDATION_ERROR", ex.getMessage(), ClockUtil.now()));
    }

    @ExceptionHandler(ChaosNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ChaosNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("NOT_FOUND", ex.getMessage(), ClockUtil.now()));
    }

    @ExceptionHandler({ChaosDeploymentException.class, ChaosNamespaceDeletionException.class})
    public ResponseEntity<ErrorResponse> handleServerError(ChaosException ex) {
        log.error("Internal chaos error: {}", ex.getMessage(), ex.getCause());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("INTERNAL_ERROR", ErrorMessages.UNEXPECTED_ERROR, ClockUtil.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("INTERNAL_ERROR", ErrorMessages.UNEXPECTED_ERROR, ClockUtil.now()));
    }
}
