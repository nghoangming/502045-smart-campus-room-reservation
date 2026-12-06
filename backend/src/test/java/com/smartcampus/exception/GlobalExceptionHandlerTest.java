package com.smartcampus.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.SQLException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void deadlockReturnsRetryableConflictInsteadOfServerError() {
        var error = new DataIntegrityViolationException("concurrent booking",
                new SQLException("deadlock detected", "40P01"));

        var response = handler.handleDatabaseError(error);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(409, response.getBody().status());
        assertEquals("Concurrent update detected. Please retry.", response.getBody().message());
    }

    @Test
    void serializationFailureReturnsRetryableConflict() {
        var error = new DataIntegrityViolationException("concurrent booking",
                new SQLException("serialization failure", "40001"));

        assertEquals(HttpStatus.CONFLICT, handler.handleDatabaseError(error).getStatusCode());
    }

    @ParameterizedTest
    @CsvSource({"42501,FORBIDDEN", "P0002,NOT_FOUND", "23505,CONFLICT", "23P01,CONFLICT", "23514,BAD_REQUEST"})
    void databaseSqlStateMapsToHttpStatus(String state, HttpStatus status) {
        var response = handler.handleDatabaseError(new DataIntegrityViolationException("database error",
                new SQLException("specific database error", state)));
        assertEquals(status, response.getStatusCode());
        assertEquals("specific database error", response.getBody().message());
        assertEquals(status.value(), response.getBody().status());
    }

    @Test
    void unknownDatabaseErrorsDoNotExposeDetails() {
        var sqlError = handler.handleDatabaseError(new DataIntegrityViolationException("secret",
                new SQLException("secret", "99999")));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, sqlError.getStatusCode());
        assertEquals("Database request failed", sqlError.getBody().message());
        var otherError = handler.handleDatabaseError(new DataIntegrityViolationException("secret"));
        assertEquals("Database request failed", otherError.getBody().message());
    }

    @Test
    void responseStatusAndDomainErrorsHaveExpectedBodies() {
        var status = handler.handleResponseStatus(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertEquals("Request failed", status.getBody().message());
        assertEquals(404, handler.handleResourceNotFound(new ResourceNotFoundException("missing")).status());
        assertEquals(409, handler.handleConflict(new ReservationConflictException("busy")).status());
        assertEquals(409, handler.handleSeatConflict(new SeatConflictException("occupied")).status());
        assertEquals(409, handler.handleLockConflict(new IllegalStateException()).status());
        assertEquals(400, handler.handleBadRequest(new IllegalArgumentException("bad input")).status());
    }
}
