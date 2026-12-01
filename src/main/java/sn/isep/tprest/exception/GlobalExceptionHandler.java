package sn.isep.tprest.exception;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import sn.isep.tprest.dto.ApiError;
import sn.isep.tprest.entity.Role;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Centralise les erreurs au format {status, message, errors?, path, timestamp}.
 * Jamais de valeur rejetée recopiée (un mot de passe pourrait l'être), ni de détail SQL ou de trace.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String INVALID_DATA = "Données invalides";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.merge(error.getField(), String.valueOf(error.getDefaultMessage()), GlobalExceptionHandler::join);
        }
        for (ObjectError error : ex.getBindingResult().getGlobalErrors()) {
            errors.merge(error.getObjectName(), String.valueOf(error.getDefaultMessage()), GlobalExceptionHandler::join);
        }
        return build(HttpStatus.BAD_REQUEST, INVALID_DATA, errors, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        Throwable cause = ex.getCause();
        Map<String, String> errors = new LinkedHashMap<>();
        String message = "Corps JSON illisible ou non conforme";
        if (cause instanceof UnrecognizedPropertyException upe) {
            errors.put(upe.getPropertyName(), "Champ non autorisé pour cette opération");
            message = INVALID_DATA;
        } else if (cause instanceof InvalidFormatException ife && ife.getTargetType() != null
                && ife.getTargetType().isEnum()) {
            String allowed = ife.getTargetType() == Role.class
                    ? "USER ou ADMIN"
                    : Arrays.stream(ife.getTargetType().getEnumConstants()).map(Object::toString)
                    .collect(Collectors.joining(", "));
            errors.put(fieldPath(ife), "Valeur inconnue, valeurs acceptées : " + allowed);
            message = INVALID_DATA;
        } else if (cause instanceof MismatchedInputException mie && !mie.getPath().isEmpty()) {
            errors.put(fieldPath(mie), "Type de valeur invalide");
            message = INVALID_DATA;
        } else if (cause == null || !(cause instanceof JsonProcessingException)) {
            message = "Corps de requête manquant ou illisible";
        }
        return build(HttpStatus.BAD_REQUEST, message, errors, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                       HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Paramètre mal formé",
                Map.of(ex.getName(), "Valeur non convertible dans le type attendu"), request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleBadCredentials(InvalidCredentialsException ex, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, InvalidCredentialsException.MESSAGE, Map.of(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of(), request);
    }

    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ResponseEntity<ApiError> handleEmailConflict(EmailAlreadyUsedException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), Map.of("email", ex.getMessage()), request);
    }

    /** Seule la contrainte d'unicité de l'email devient 409 ; les autres erreurs de base restent des 500 génériques. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        if (DatabaseErrors.isEmailUniqueViolation(ex)) {
            return handleEmailConflict(new EmailAlreadyUsedException(), request);
        }
        log.error("Violation d'intégrité non prévue sur {}", request.getRequestURI());
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne", Map.of(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "Ressource inexistante", Map.of(), request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethod(HttpRequestMethodNotSupportedException ex,
                                                 HttpServletRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Méthode HTTP non supportée", Map.of(), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex,
                                                    HttpServletRequest request) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content-Type non supporté (application/json attendu)",
                Map.of(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        // Journal sans message d'exception (pourrait contenir des données) : type uniquement
        log.error("Erreur inattendue sur {} : {}", request.getRequestURI(), ex.getClass().getName());
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne", Map.of(), request);
    }

    private static String fieldPath(JsonMappingException ex) {
        return ex.getPath().stream()
                .map(ref -> ref.getFieldName() != null ? ref.getFieldName() : "[" + ref.getIndex() + "]")
                .collect(Collectors.joining("."));
    }

    private static String join(String a, String b) {
        return a.equals(b) ? a : a + " ; " + b;
    }

    private static ResponseEntity<ApiError> build(HttpStatus status, String message, Map<String, String> errors,
                                                  HttpServletRequest request) {
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), message, errors, request.getRequestURI()));
    }
}
