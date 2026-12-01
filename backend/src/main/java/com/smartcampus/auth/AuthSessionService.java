package com.smartcampus.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthSessionService {
    private static final long IDLE_DAYS = 7;
    private static final long ABSOLUTE_DAYS = 30;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final JwtService jwt;

    public AuthSessionService(JdbcTemplate jdbc, JwtService jwt) { this.jdbc = jdbc; this.jwt = jwt; }

    public enum RefreshStatus { ROTATED, INVALID, REUSED, RETRY }
    public record RefreshResult(RefreshStatus status, Long userId, UUID sessionId, String token, Instant expiresAt,
            String accessToken, Instant accessExpiresAt) { }
    private record RefreshRow(Instant consumedAt, Instant tokenRevokedAt, Instant tokenExpiresAt,
            Instant sessionRevokedAt, long userId, int sessionAuthVersion, Instant absoluteExpiresAt,
            int currentAuthVersion, UUID sessionId) { }

    @Transactional
    public RefreshResult create(long userId, String previousToken) {
        Instant now = Instant.now();
        Instant idleExpiresAt = now.plus(IDLE_DAYS, ChronoUnit.DAYS);
        Instant absoluteExpiresAt = now.plus(ABSOLUTE_DAYS, ChronoUnit.DAYS);
        Integer authVersion = jdbc.queryForObject("SELECT auth_version FROM users WHERE user_id=?", Integer.class, userId);
        UUID sessionId = UUID.randomUUID();
        String token = randomToken();
        revokeKnownToken(previousToken);
        jdbc.update("DELETE FROM auth_sessions WHERE absolute_expires_at < CURRENT_TIMESTAMP - INTERVAL '30 days'");
        jdbc.update("""
                INSERT INTO auth_sessions(session_id, user_id, auth_version, created_at, last_used_at,
                    idle_expires_at, absolute_expires_at)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?)
                """, sessionId, userId, authVersion, timestamp(idleExpiresAt), timestamp(absoluteExpiresAt));
        insertToken(sessionId, token, idleExpiresAt);
        JwtService.IssuedToken access = jwt.issue(userId, sessionId);
        return new RefreshResult(RefreshStatus.ROTATED, userId, sessionId, token, idleExpiresAt,
                access.value(), access.expiresAt());
    }

    @Transactional
    public RefreshResult refresh(String presentedToken) {
        List<RefreshRow> rows = jdbc.query("""
                SELECT t.consumed_at, t.revoked_at, t.expires_at, s.revoked_at, s.user_id,
                       s.auth_version, s.absolute_expires_at, u.auth_version, s.session_id
                FROM auth_refresh_tokens t
                JOIN auth_sessions s ON s.session_id=t.session_id
                JOIN users u ON u.user_id=s.user_id
                WHERE t.token_hash=?
                FOR UPDATE OF t, s
                """, (rs, row) -> new RefreshRow(instant(rs.getTimestamp(1)), instant(rs.getTimestamp(2)),
                instant(rs.getTimestamp(3)), instant(rs.getTimestamp(4)), rs.getLong(5), rs.getInt(6),
                rs.getTimestamp(7).toInstant(), rs.getInt(8), (UUID) rs.getObject(9)), hash(presentedToken));
        if (rows.isEmpty()) return new RefreshResult(RefreshStatus.INVALID, null, null, null, null, null, null);
        RefreshRow row = rows.getFirst();
        Instant now = Instant.now();
        if (row.consumedAt() != null) {
            if (row.tokenRevokedAt() != null || row.sessionRevokedAt() != null
                    || row.sessionAuthVersion() != row.currentAuthVersion()
                    || !row.absoluteExpiresAt().isAfter(now)) {
                revokeKnownToken(presentedToken);
                return new RefreshResult(RefreshStatus.INVALID, null, null, null, null, null, null);
            }
            if (row.consumedAt().isAfter(now.minusSeconds(5)))
                return new RefreshResult(RefreshStatus.RETRY, null, null, null, null, null, null);
            revokeKnownToken(presentedToken);
            return new RefreshResult(RefreshStatus.REUSED, null, null, null, null, null, null);
        }
        if (row.tokenRevokedAt() != null || row.sessionRevokedAt() != null
                || !row.tokenExpiresAt().isAfter(now) || !row.absoluteExpiresAt().isAfter(now)
                || row.sessionAuthVersion() != row.currentAuthVersion()) {
            revokeKnownToken(presentedToken);
            return new RefreshResult(RefreshStatus.INVALID, null, null, null, null, null, null);
        }

        Instant nextExpiresAt = min(now.plus(IDLE_DAYS, ChronoUnit.DAYS), row.absoluteExpiresAt());
        String nextToken = randomToken();
        jdbc.update("UPDATE auth_refresh_tokens SET consumed_at=CURRENT_TIMESTAMP WHERE token_hash=?", hash(presentedToken));
        jdbc.update("UPDATE auth_sessions SET last_used_at=CURRENT_TIMESTAMP, idle_expires_at=? WHERE session_id=(SELECT session_id FROM auth_refresh_tokens WHERE token_hash=?)",
                timestamp(nextExpiresAt), hash(presentedToken));
        insertToken(row.sessionId(), nextToken, nextExpiresAt);
        JwtService.IssuedToken access = jwt.issue(row.userId(), row.sessionId());
        return new RefreshResult(RefreshStatus.ROTATED, row.userId(), row.sessionId(), nextToken,
                nextExpiresAt, access.value(), access.expiresAt());
    }

    @Transactional
    public void revoke(String presentedToken) {
        if (presentedToken == null || presentedToken.isBlank()) return;
        revokeKnownToken(presentedToken);
    }

    private void revokeKnownToken(String presentedToken) {
        if (presentedToken == null || presentedToken.isBlank()) return;
        List<UUID> sessions = jdbc.query("SELECT session_id FROM auth_refresh_tokens WHERE token_hash=?", (rs, row) -> (UUID) rs.getObject(1), hash(presentedToken));
        if (!sessions.isEmpty()) revokeSession(sessions.getFirst());
    }

    private void revokeSession(UUID sessionId) {
        jdbc.update("UPDATE auth_sessions SET revoked_at=COALESCE(revoked_at, CURRENT_TIMESTAMP) WHERE session_id=?", sessionId);
        jdbc.update("UPDATE auth_refresh_tokens SET revoked_at=COALESCE(revoked_at, CURRENT_TIMESTAMP) WHERE session_id=?", sessionId);
    }

    private void insertToken(UUID sessionId, String token, Instant expiresAt) {
        jdbc.update("INSERT INTO auth_refresh_tokens(token_hash, session_id, created_at, expires_at) VALUES (?, ?, CURRENT_TIMESTAMP, ?)",
                hash(token), sessionId, timestamp(expiresAt));
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException("Cannot hash refresh token", ex); }
    }

    private java.sql.Timestamp timestamp(Instant value) { return java.sql.Timestamp.from(value); }
    private Instant instant(java.sql.Timestamp value) { return value == null ? null : value.toInstant(); }
    private Instant min(Instant first, Instant second) { return first.isBefore(second) ? first : second; }
}
