package com.smartcampus.auth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class AuthLoginAttemptServiceTest {
    private static final String SECRET = "test-secret-with-at-least-thirty-two-characters";

    @Test
    void reportsCurrentLockState() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthLoginAttemptService service = new AuthLoginAttemptService(jdbc, SECRET);
        stubLockedQuery(jdbc, true);
        assertTrue(service.isLocked("user@example.test"));

        stubLockedQuery(jdbc, false);
        assertFalse(service.isLocked("user@example.test"));
    }

    @Test
    void recordsFailuresAndLocksAfterFifthRecentFailure() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthLoginAttemptService service = new AuthLoginAttemptService(jdbc, SECRET);
        stubFailureQueries(jdbc, null, 4);
        assertFalse(service.recordFailure("user@example.test"));

        stubFailureQueries(jdbc, null, 5);
        assertTrue(service.recordFailure("user@example.test"));
    }

    @Test
    void doesNotCountAnotherFailureWhileStillLockedAndCanClearHistory() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthLoginAttemptService service = new AuthLoginAttemptService(jdbc, SECRET);
        stubFailureQueries(jdbc, Instant.now().plusSeconds(300), 5);

        assertTrue(service.recordFailure("user@example.test"));
        service.clear("user@example.test");
        verify(jdbc).update(eq("DELETE FROM auth_login_attempts WHERE identifier_hash=?"), any(Object[].class));
    }

    private void stubLockedQuery(JdbcTemplate jdbc, boolean locked) throws Exception {
        doAnswer(invocation -> {
            @SuppressWarnings("rawtypes") RowMapper mapper = invocation.getArgument(1);
            ResultSet rs = mock(ResultSet.class);
            when(rs.getBoolean(1)).thenReturn(locked);
            return List.of(mapper.mapRow(rs, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
    }

    private void stubFailureQueries(JdbcTemplate jdbc, Instant lockedUntil, int failures) throws Exception {
        Instant now = Instant.now();
        when(jdbc.queryForObject(eq("SELECT CURRENT_TIMESTAMP"), eq(Timestamp.class)))
                .thenReturn(Timestamp.from(now));
        when(jdbc.queryForObject(eq("SELECT count(*) FROM auth_login_failures WHERE identifier_hash=? AND failed_at > CURRENT_TIMESTAMP - INTERVAL '15 minutes'"), eq(Integer.class), any(Object.class)))
                .thenReturn(failures);
        doReturn(1).when(jdbc).update(anyString(), any(Object[].class));
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            @SuppressWarnings("rawtypes") RowMapper mapper = invocation.getArgument(1);
            ResultSet rs = mock(ResultSet.class);
            if (sql.contains("SELECT locked_until IS NOT NULL")) {
                when(rs.getBoolean(1)).thenReturn(lockedUntil != null && lockedUntil.isAfter(now));
            } else {
                when(rs.getTimestamp(1)).thenReturn(lockedUntil == null ? null : Timestamp.from(lockedUntil));
            }
            return List.of(mapper.mapRow(rs, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
    }
}
