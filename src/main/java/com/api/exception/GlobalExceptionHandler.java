package com.api.exception;

import com.api.logging.HttpRequestLoggingFilter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, WebRequest request) {
        String message = ex.getBindingResult().getAllErrors().stream()
                .map(erreur -> erreur.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return creerReponse(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> handleBadRequest(Exception ex, WebRequest request) {
        return creerReponse(HttpStatus.BAD_REQUEST, "Requete invalide.", request);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> handleBadRequestException(BadRequestException ex, WebRequest request) {
        return creerReponse(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<SecurityApiError> handleForbiddenException(ForbiddenException ex, WebRequest request) {
        // Keep controller ownership failures in the same JSON format as filter-chain failures.
        return creerSecurityReponse(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    @ExceptionHandler({AuthenticationException.class, UnauthorizedException.class})
    public ResponseEntity<SecurityApiError> handleUnauthorized(Exception ex, WebRequest request) {
        String message = ex instanceof UnauthorizedException
                ? ex.getMessage()
                : "Identifiants invalides.";
        return creerSecurityReponse(HttpStatus.UNAUTHORIZED, message, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<SecurityApiError> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        return creerSecurityReponse(HttpStatus.FORBIDDEN, "Accès interdit.", request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleResourceNotFound(ResourceNotFoundException ex, WebRequest request) {
        return creerReponse(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusinessException(BusinessException ex, WebRequest request) {
        request.setAttribute(HttpRequestLoggingFilter.CONFLICT_REASON, ex.getReason(), RequestAttributes.SCOPE_REQUEST);
        return creerReponse(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<ApiError> handleDatabaseConflict(Exception ex, WebRequest request) {
        String message = "L'operation viole une contrainte d'integrite des donnees.";
        boolean concurrence = ex instanceof OptimisticLockingFailureException;
        request.setAttribute(HttpRequestLoggingFilter.CONFLICT_REASON,
                concurrence ? "concurrent_update" : "data_integrity", RequestAttributes.SCOPE_REQUEST);
        if (concurrence) {
            message = "Les disponibilites ont change. Veuillez reessayer.";
        }
        return creerReponse(HttpStatus.CONFLICT, message, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGlobalException(Exception ex, WebRequest request) {
        return creerReponse(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne.", request);
    }

    private ResponseEntity<ApiError> creerReponse(HttpStatus statut, String message, WebRequest request) {
        LocalDateTime date = LocalDateTime.now();
        String chemin = request.getDescription(false).replace("uri=", "");

        ApiError erreur = new ApiError(
                date,
                statut.value(),
                statut.getReasonPhrase(),
                message,
                chemin
        );

        return new ResponseEntity<>(erreur, statut);
    }

    private ResponseEntity<SecurityApiError> creerSecurityReponse(
            HttpStatus statut, String message, WebRequest request) {
        String chemin = request.getDescription(false).replace("uri=", "");
        SecurityApiError erreur = new SecurityApiError(
                LocalDateTime.now(),
                statut.value(),
                statut.name(),
                message,
                chemin
        );
        return new ResponseEntity<>(erreur, statut);
    }
}
