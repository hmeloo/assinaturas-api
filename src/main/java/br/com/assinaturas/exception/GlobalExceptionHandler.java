package br.com.assinaturas.exception;

import br.com.assinaturas.dto.response.ErrorResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException ex) {
        log.warn("Erro de negócio: {} - {}", ex.getCode(), ex.getMessage());
        HttpStatus status = "ACTIVE_SUBSCRIPTION_EXISTS".equals(ex.getCode()) 
            ? HttpStatus.CONFLICT 
            : HttpStatus.BAD_REQUEST;
        return buildErrorResponse(ex.getCode(), ex.getMessage(), status);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        Map<String, String> errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        error -> error.getDefaultMessage() != null ? error.getDefaultMessage() : "Valor inválido",
                        (existing, replacement) -> existing
                ));

        log.warn("Erro de validação: {}", errors);
        return buildErrorResponse("VALIDATION_ERROR", ErrorMessages.VALIDATION_ERROR, HttpStatus.BAD_REQUEST, errors);
    }

    public ResponseEntity<ErrorResponse> handleConstraintViolationException(ConstraintViolationException ex) {
        Map<String, String> errors = ex.getConstraintViolations()
                .stream()
                .collect(Collectors.toMap(
                        violation -> violation.getPropertyPath().toString(),
                        ConstraintViolation::getMessage,
                        (existing, replacement) -> existing
                ));

        log.warn("Erro de constraint: {}", errors);
        return buildErrorResponse("CONSTRAINT_VIOLATION", ErrorMessages.CONSTRAINT_VIOLATION, HttpStatus.BAD_REQUEST, errors);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException ex) {
        String message = ex.getMessage();
        if (message != null && message.contains("idx_subscriptions_one_active_per_user")) {
            log.warn("Tentativa de criar múltiplas assinaturas ativas para o mesmo usuário");
            return buildErrorResponse("ACTIVE_SUBSCRIPTION_EXISTS", ErrorMessages.ACTIVE_SUBSCRIPTION_EXISTS, HttpStatus.CONFLICT);
        }
        log.warn("Violação de integridade de dados: {}", message);
        return buildErrorResponse("DATA_INTEGRITY_VIOLATION", ErrorMessages.DATA_INTEGRITY_VIOLATION, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex) {
        log.warn("Erro de autenticação: {}", ex.getMessage());
        return buildErrorResponse("UNAUTHORIZED", ErrorMessages.UNAUTHORIZED, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("Acesso negado: {}", ex.getMessage());
        return buildErrorResponse("FORBIDDEN", ErrorMessages.FORBIDDEN, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        String message = ex.getMessage();
        if (message != null && message.contains("Plan")) {
            String availablePlans = String.join(", ", Arrays.stream(br.com.assinaturas.entity.Plan.values())
                .map(Enum::name)
                .toArray(String[]::new));
            log.warn("Plano inválido fornecido. Planos disponíveis: {}", availablePlans);
            return buildErrorResponse("INVALID_PLAN", ErrorMessages.invalidPlanWithAvailable(availablePlans), HttpStatus.BAD_REQUEST);
        }
        log.warn("Erro ao ler mensagem HTTP: {}", message);
        return buildErrorResponse("INVALID_REQUEST", ErrorMessages.INVALID_REQUEST, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        log.warn("Argumento inválido: {}", ex.getMessage());
        String message = ex.getMessage();
        if (message != null && message.contains("UUID")) {
            return buildErrorResponse("INVALID_UUID", ErrorMessages.INVALID_UUID, HttpStatus.BAD_REQUEST);
        }
        return buildErrorResponse("INVALID_ARGUMENT", ErrorMessages.INVALID_ARGUMENT, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(RuntimeException ex) {
        log.error("Erro inesperado (RuntimeException)", ex);
        return buildErrorResponse("INTERNAL_ERROR", ErrorMessages.INTERNAL_ERROR, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ResponseEntity<ErrorResponse> buildErrorResponse(String code, String message, HttpStatus status) {
        return buildErrorResponse(code, message, status, null);
    }

    private ResponseEntity<ErrorResponse> buildErrorResponse(String code, String message, HttpStatus status, Map<String, String> details) {
        String requestId = MDC.get("requestId");
        ErrorResponse errorResponse = ErrorResponse.builder()
            .code(code)
            .message(message)
            .requestId(requestId)
            .timestamp(Instant.now())
            .details(details != null ? new HashMap<>(details) : null)
            .build();

        return ResponseEntity.status(status).body(errorResponse);
    }
}

