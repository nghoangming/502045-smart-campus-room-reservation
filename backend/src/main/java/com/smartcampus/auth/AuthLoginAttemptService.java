package com.smartcampus.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthLoginAttemptService {
    private static final int MAX_FAILURES = 5;
    private final JdbcTemplate jdbc;
    private final byte[] secret;

    public AuthLoginAttemptService(JdbcTemplate jdbc, @Value("${app.jwt.secret}") String secret) {
        this.jdbc = jdbc;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public boolean isLocked(String email) {
        List<Boolean> rows = jdbc.query("""
                SELECT locked_until IS NOT NULL AND locked_until > CURRENT_TIMESTAMP
                FROM auth_login_attempts WHERE identifier_hash=?
                """, (rs, row) -> rs.getBoolean(1), identifierHash(email));
        return !rows.isEmpty() && rows.getFirst();
    }

    @Transactional
    public boolean recordFailure(String email) {
        String hash = identifierHash(email);
        jdbc.update("""
                INSERT INTO auth_login_attempts(identifier_hash, failure_count, window_started_at, updated_at)
                VALUES (?, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                ON CONFLICT (identifier_hash) DO NOTHING
                """, hash);
        List<Attempt> rows = jdbc.query("""
                SELECT locked_until FROM auth_login_attempts
                WHERE identifier_hash=? FOR UPDATE
                """, (rs, row) -> new Attempt(rs.getTimestamp(1) == null ? null : rs.getTimestamp(1).toInstant()), hash);
        Attempt attempt = rows.getFirst();
        Instant now = jdbc.queryForObject("SELECT CURRENT_TIMESTAMP", java.sql.Timestamp.class).toInstant();
        if (attempt.lockedUntil() != null && attempt.lockedUntil().isAfter(now)) return true;
        jdbc.update("DELETE FROM auth_login_failures WHERE identifier_hash=? AND failed_at <= CURRENT_TIMESTAMP - INTERVAL '15 minutes'", hash);
        jdbc.update("INSERT INTO auth_login_failures(identifier_hash, failed_at) VALUES (?, CURRENT_TIMESTAMP)", hash);
        Integer failures = jdbc.queryForObject("SELECT count(*) FROM auth_login_failures WHERE identifier_hash=? AND failed_at > CURRENT_TIMESTAMP - INTERVAL '15 minutes'", Integer.class, hash);
        boolean locked = failures != null && failures >= MAX_FAILURES;
        jdbc.update("""
                UPDATE auth_login_attempts
                SET failure_count=?, window_started_at=COALESCE((
                    SELECT min(failed_at) FROM auth_login_failures WHERE identifier_hash=?
                ), CURRENT_TIMESTAMP),
                    locked_until=CASE WHEN ? THEN CURRENT_TIMESTAMP + INTERVAL '15 minutes' ELSE NULL END,
                    updated_at=CURRENT_TIMESTAMP
                WHERE identifier_hash=?
                """, failures, hash, locked, hash);
        if (ThreadLocalRandom.current().nextInt(1_000) == 0) {
            jdbc.update("DELETE FROM auth_login_failures WHERE failed_at < CURRENT_TIMESTAMP - INTERVAL '1 day'");
            jdbc.update("DELETE FROM auth_login_attempts WHERE updated_at < CURRENT_TIMESTAMP - INTERVAL '30 days'");
        }
        return locked;
    }

    @Transactional
    public void clear(String email) {
        String hash = identifierHash(email);
        jdbc.update("DELETE FROM auth_login_failures WHERE identifier_hash=?", hash);
        jdbc.update("DELETE FROM auth_login_attempts WHERE identifier_hash=?", hash);
    }

    private record Attempt(Instant lockedUntil) { }

    private String identifierHash(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot protect login identifier", ex);
        }
    }
}
