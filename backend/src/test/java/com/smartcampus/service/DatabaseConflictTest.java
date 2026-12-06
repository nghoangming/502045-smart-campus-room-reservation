package com.smartcampus.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

class DatabaseConflictTest {
    @Test
    void findsSqlStateThroughNestedCauses() {
        var nested = new IllegalStateException("outer", new SQLException("deadlock", "40P01"));
        assertTrue(DatabaseConflict.hasSqlState(nested, "40P01"));
        assertFalse(DatabaseConflict.hasSqlState(nested, "23505"));
        assertFalse(DatabaseConflict.hasSqlState(new IllegalArgumentException("no SQL cause"), "40P01"));
    }

    @Test
    void constraintMustMatchBothPostgresStateAndConstraintName() {
        PSQLException postgres = mock(PSQLException.class);
        ServerErrorMessage server = mock(ServerErrorMessage.class);
        when(postgres.getSQLState()).thenReturn("23505");
        when(postgres.getServerErrorMessage()).thenReturn(server);
        when(server.getConstraint()).thenReturn("users_email_key");
        var nested = new RuntimeException("insert failed", postgres);

        assertTrue(DatabaseConflict.isConstraint(nested, "23505", "users_email_key"));
        assertFalse(DatabaseConflict.isConstraint(nested, "23P01", "users_email_key"));
        assertFalse(DatabaseConflict.isConstraint(nested, "23505", "other_constraint"));
        assertFalse(DatabaseConflict.isConstraint(new SQLException("same state", "23505"),
                "23505", "users_email_key"));
    }

    @Test
    void missingServerErrorDoesNotCountAsNamedConstraint() {
        PSQLException postgres = mock(PSQLException.class);
        when(postgres.getSQLState()).thenReturn("23505");
        assertFalse(DatabaseConflict.isConstraint(postgres, "23505", "users_email_key"));
    }
}
