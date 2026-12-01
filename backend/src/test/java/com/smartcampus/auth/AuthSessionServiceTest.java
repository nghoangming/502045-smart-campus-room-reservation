package com.smartcampus.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class AuthSessionServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final JwtService jwt = mock(JwtService.class);
    private final AuthSessionService service = new AuthSessionService(jdbc, jwt);
    private final UUID sessionId = UUID.randomUUID();

    @BeforeEach
    void stubUpdates() {
        doReturn(1).when(jdbc).update(anyString(), any(Object[].class));
    }

    @Test
    void createsSessionAndRotatesRefreshToken() throws Exception {
        Instant now = Instant.now();
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(42L))).thenReturn(3);
        stubQueries(null);
        when(jwt.issue(eq(42L), any(UUID.class)))
                .thenReturn(new JwtService.IssuedToken("access-token", now.plusSeconds(900)));

        AuthSessionService.RefreshResult created = service.create(42L, null);

        assertEquals(AuthSessionService.RefreshStatus.ROTATED, created.status());
        assertEquals(42L, created.userId());
        assertNotNull(created.sessionId());
        assertNotNull(created.token());
        assertEquals("access-token", created.accessToken());

        stubQueries(new RefreshData(null, null, now.plusSeconds(3600), null, 42L, 3,
                now.plusSeconds(86400), 3));
        AuthSessionService.RefreshResult rotated = service.refresh("presented-refresh-token");

        assertEquals(AuthSessionService.RefreshStatus.ROTATED, rotated.status());
        assertEquals(42L, rotated.userId());
        assertNotNull(rotated.token());
        verify(jwt, times(2)).issue(eq(42L), any(UUID.class));
    }

    @Test
    void returnsInvalidWhenRefreshTokenDoesNotExist() {
        stubQueries(null);

        assertEquals(AuthSessionService.RefreshStatus.INVALID, service.refresh("unknown-token").status());
    }

    @Test
    void allowsBriefRetryThenRevokesSessionOnRefreshTokenReuse() {
        Instant now = Instant.now();
        stubQueries(new RefreshData(now.minusSeconds(1), null, now.plusSeconds(3600), null,
                42L, 3, now.plusSeconds(86400), 3));

        assertEquals(AuthSessionService.RefreshStatus.RETRY, service.refresh("racing-token").status());

        stubQueries(new RefreshData(now.minusSeconds(10), null, now.plusSeconds(3600), null,
                42L, 3, now.plusSeconds(86400), 3));
        assertEquals(AuthSessionService.RefreshStatus.REUSED, service.refresh("reused-token").status());
        verify(jdbc).update(eq("UPDATE auth_sessions SET revoked_at=COALESCE(revoked_at, CURRENT_TIMESTAMP) WHERE session_id=?"),
                any(Object[].class));
    }

    @Test
    void rejectsRefreshWhenSessionWasRevoked() {
        Instant now = Instant.now();
        stubQueries(new RefreshData(null, null, now.plusSeconds(3600), now.minusSeconds(1),
                42L, 3, now.plusSeconds(86400), 3));

        assertEquals(AuthSessionService.RefreshStatus.INVALID, service.refresh("revoked-session-token").status());
    }

    private void stubQueries(RefreshData data) {
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            @SuppressWarnings("rawtypes") RowMapper mapper = invocation.getArgument(1);
            if (sql.contains("SELECT session_id FROM auth_refresh_tokens")) return List.of(sessionId);
            if (data == null) return List.of();
            ResultSet rs = mock(ResultSet.class);
            when(rs.getTimestamp(1)).thenReturn(timestamp(data.consumedAt()));
            when(rs.getTimestamp(2)).thenReturn(timestamp(data.tokenRevokedAt()));
            when(rs.getTimestamp(3)).thenReturn(timestamp(data.tokenExpiresAt()));
            when(rs.getTimestamp(4)).thenReturn(timestamp(data.sessionRevokedAt()));
            when(rs.getLong(5)).thenReturn(data.userId());
            when(rs.getInt(6)).thenReturn(data.sessionAuthVersion());
            when(rs.getTimestamp(7)).thenReturn(timestamp(data.absoluteExpiresAt()));
            when(rs.getInt(8)).thenReturn(data.currentAuthVersion());
            when(rs.getObject(9)).thenReturn(sessionId);
            return List.of(mapper.mapRow(rs, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
    }

    private Timestamp timestamp(Instant value) { return value == null ? null : Timestamp.from(value); }

    private record RefreshData(Instant consumedAt, Instant tokenRevokedAt, Instant tokenExpiresAt,
            Instant sessionRevokedAt, long userId, int sessionAuthVersion, Instant absoluteExpiresAt,
            int currentAuthVersion) { }
}
