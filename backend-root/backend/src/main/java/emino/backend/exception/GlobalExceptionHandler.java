package emino.backend.exception;

import java.sql.SQLException;

import org.springframework.core.NestedRuntimeException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import emino.backend.database.DatabaseUnavailableException;


@ControllerAdvice
public class GlobalExceptionHandler {
    
    @ExceptionHandler(AuthenticationException.class) 
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.UNAUTHORIZED, ex.getMessage())
            .build();

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateEmailException(DuplicateEmailException ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.CONFLICT, ex.getMessage())
            .build();

        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
    }

    @ExceptionHandler(DuplicateCompanyException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateCompanyException(DuplicateCompanyException ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.CONFLICT, ex.getMessage())
            .build();

        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
    }

    @ExceptionHandler(DuplicateReservationException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateReservationException(DuplicateReservationException ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.CONFLICT, "Dana wizyta już została zarezerwowana")
            .build();

        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalStateException(IllegalStateException ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.CONFLICT, ex.getMessage())
            .build();

        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        String message;
        if ("23P01".equals(sqlState(ex))) {
            message = "Termin koliduje z inną zmianą";
        } else if (violatesActiveReservationIndex(ex)) {
            // Unikalny indeks reservation_one_active_per_shift (PostgreSQL i MongoDB)
            message = "Dana wizyta już została zarezerwowana";
        } else {
            message = "Podane dane są już w użyciu";
        }
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.CONFLICT, message)
            .build();

        return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.INTERNAL_SERVER_ERROR, "Wystąpił błąd serwera")
            .build();

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(Exception ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.FORBIDDEN, "Brak dostępu")
            .build();

        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(errorResponse);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentialsException(Exception ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.UNAUTHORIZED, "Niepoprawne aktualne hasło")
            .build();

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
    }

    // Reguły biznesowe zapisane w wyzwalaczach bazy obiektowo-relacyjnej (RAISE EXCEPTION, SQLSTATE P0001)
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDataAccessException(DataAccessException ex) {
        String state = sqlState(ex);
        if (state != null && state.startsWith("P0")) {
            ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.CONFLICT, databaseMessage(ex))
                .build();
            return ResponseEntity.status(HttpStatus.CONFLICT).body(errorResponse);
        }
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.INTERNAL_SERVER_ERROR, "Wystąpił błąd bazy danych")
            .build();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }

    @ExceptionHandler({ CannotGetJdbcConnectionException.class, DatabaseUnavailableException.class })
    public ResponseEntity<ErrorResponse> handleDatabaseUnavailable(Exception ex) {
        ErrorResponse errorResponse = ErrorResponse.builder(ex, HttpStatus.SERVICE_UNAVAILABLE, "Wybrana baza danych jest niedostępna")
            .build();
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(errorResponse);
    }

    private static SQLException sqlException(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException) {
                return sqlException;
            }
        }
        return null;
    }

    private static boolean violatesActiveReservationIndex(Throwable ex) {
        String message = ex.getMessage();
        Throwable cause = ex instanceof NestedRuntimeException nested ? nested.getMostSpecificCause() : ex.getCause();
        String causeMessage = cause == null ? null : cause.getMessage();
        return (message != null && message.contains("reservation_one_active_per_shift"))
            || (causeMessage != null && causeMessage.contains("reservation_one_active_per_shift"));
    }

    private static String sqlState(Throwable ex) {
        SQLException sqlException = sqlException(ex);
        return sqlException != null ? sqlException.getSQLState() : null;
    }

    /** "ERROR: treść\n  Where: ..." -> "treść" */
    private static String databaseMessage(Throwable ex) {
        SQLException sqlException = sqlException(ex);
        String message = sqlException != null && sqlException.getMessage() != null ? sqlException.getMessage() : ex.getMessage();
        message = message.lines().findFirst().orElse(message);
        return message.replaceFirst("^(ERROR|BŁĄD):\\s*", "");
    }
}
