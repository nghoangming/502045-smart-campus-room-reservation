package com.smartcampus.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final String REFRESH_COOKIE = "SC_REFRESH_TOKEN";
    private static final String CSRF_HEADER = "X-Auth-Request";
    private static final String DUMMY_PASSWORD_HASH = new BCryptPasswordEncoder().encode(UUID.randomUUID().toString());
    private final JdbcTemplate jdbc;
    private final AuthSessionService sessions;
    private final AuthLoginAttemptService attempts;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final boolean secureCookie;

    public AuthController(JdbcTemplate jdbc, AuthSessionService sessions,
            AuthLoginAttemptService attempts, @Value("${app.auth.cookie-secure:false}") boolean secureCookie) {
        this.jdbc = jdbc;
        this.sessions = sessions;
        this.attempts = attempts;
        this.secureCookie = secureCookie;
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) { }
    public record LoginResponse(String accessToken, Instant expiresAt, Long id, String name, String email, List<String> roles) { }
    public record RefreshResponse(String accessToken, Instant expiresAt, Long id) { }
    private record User(long id, String name, String email, String passwordHash) { }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse response) {
        preventCaching(response);
        String email = request.email().trim();
        if (attempts.isLocked(email)) throw locked(response);
        List<User> users = jdbc.query("""
            SELECT user_id, full_name, email, password_hash FROM users
            WHERE lower(email) = lower(?) AND email_verified = TRUE
            """, (rs, row) -> new User(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)), email);
        String passwordHash = users.isEmpty() ? DUMMY_PASSWORD_HASH : users.getFirst().passwordHash();
        boolean passwordMatches = passwords.matches(request.password(), passwordHash);
        if (users.isEmpty() || !passwordMatches) {
            if (attempts.recordFailure(email)) throw locked(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng.");
        }
        User user = users.getFirst();
        attempts.clear(email);
        List<String> roles = jdbc.query("""
            SELECT r.role_name FROM user_roles ur JOIN roles r ON r.role_id = ur.role_id
            WHERE ur.user_id = ? ORDER BY r.role_name
            """, (rs, row) -> rs.getString(1), user.id());
        AuthSessionService.RefreshResult refresh = sessions.create(user.id(), optionalRefreshToken(httpRequest));
        setRefreshCookie(response, refresh.token(), refresh.expiresAt());
        return new LoginResponse(refresh.accessToken(), refresh.accessExpiresAt(), user.id(), user.name(), user.email(), roles);
    }

    @PostMapping("/refresh")
    public RefreshResponse refresh(HttpServletRequest request, HttpServletResponse response,
            @RequestHeader(value = CSRF_HEADER, required = false) String requestMarker) {
        preventCaching(response);
        requireSameSiteRequest(requestMarker);
        AuthSessionService.RefreshResult result = sessions.refresh(refreshToken(request));
        if (result.status() == AuthSessionService.RefreshStatus.RETRY)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Phiên đăng nhập đang được làm mới. Vui lòng thử lại.");
        if (result.status() != AuthSessionService.RefreshStatus.ROTATED)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
        setRefreshCookie(response, result.token(), result.expiresAt());
        return new RefreshResponse(result.accessToken(), result.accessExpiresAt(), result.userId());
    }

    @PostMapping("/logout")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response,
            @RequestHeader(value = CSRF_HEADER, required = false) String requestMarker) {
        preventCaching(response);
        requireSameSiteRequest(requestMarker);
        sessions.revoke(optionalRefreshToken(request));
        clearRefreshCookie(response);
    }

    private void requireSameSiteRequest(String marker) {
        if (!"1".equals(marker))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Yêu cầu xác thực không hợp lệ.");
    }

    private String refreshToken(HttpServletRequest request) {
        String token = optionalRefreshToken(request);
        if (token != null) return token;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
    }

    private String optionalRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) for (Cookie cookie : cookies)
            if (REFRESH_COOKIE.equals(cookie.getName())) return cookie.getValue();
        return null;
    }

    private void setRefreshCookie(HttpServletResponse response, String value, Instant expiresAt) {
        long maxAge = Math.max(0, Duration.between(Instant.now(), expiresAt).toSeconds());
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true).secure(secureCookie).sameSite("Strict")
                .path("/api/v1/auth").maxAge(Duration.ofSeconds(maxAge)).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearRefreshCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true).secure(secureCookie).sameSite("Strict")
                .path("/api/v1/auth").maxAge(Duration.ZERO).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void preventCaching(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
    }

    private ResponseStatusException locked(HttpServletResponse response) {
        response.setHeader("Retry-After", "900");
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Bạn đã nhập sai mật khẩu quá nhiều lần. Vui lòng thử lại sau 15 phút.");
    }
}
