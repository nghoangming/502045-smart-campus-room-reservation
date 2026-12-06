package com.smartcampus.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AuthControllerCoverageTest {
    private final AuthSessionService sessions = mock(AuthSessionService.class);
    private final AuthLoginAttemptService attempts = mock(AuthLoginAttemptService.class);
    private JdbcTemplate jdbc;
    private AuthController controller;

    @BeforeEach
    void setUp() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:auth-controller-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE users (user_id BIGINT PRIMARY KEY, full_name VARCHAR(100), email VARCHAR(100), password_hash VARCHAR(100), email_verified BOOLEAN)");
        jdbc.execute("CREATE TABLE roles (role_id BIGINT PRIMARY KEY, role_name VARCHAR(50))");
        jdbc.execute("CREATE TABLE user_roles (user_id BIGINT, role_id BIGINT)");
        controller = new AuthController(jdbc, sessions, attempts, true);
    }

    private static AuthSessionService.RefreshResult result(AuthSessionService.RefreshStatus status) {
        return new AuthSessionService.RefreshResult(status, 7L, UUID.randomUUID(), "next-refresh",
                Instant.now().plusSeconds(3600), "access", Instant.now().plusSeconds(900));
    }

    @Test
    void loginReturnsRolesAndSecureRefreshCookieAndClearsFailures() {
        String hash = new BCryptPasswordEncoder().encode("correct-password");
        jdbc.update("INSERT INTO users VALUES (7, 'Student', 'student@example.com', ?, TRUE)", hash);
        jdbc.update("INSERT INTO roles VALUES (1, 'STUDENT'), (2, 'TEACHER')");
        jdbc.update("INSERT INTO user_roles VALUES (7, 1), (7, 2)");
        when(sessions.create(7L, "old-refresh")).thenReturn(result(AuthSessionService.RefreshStatus.ROTATED));
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("SC_REFRESH_TOKEN", "old-refresh"));
        var response = new MockHttpServletResponse();

        var login = controller.login(new AuthController.LoginRequest(" student@example.com ", "correct-password"), request, response);

        assertEquals(7L, login.id());
        assertEquals("access", login.accessToken());
        assertEquals(java.util.List.of("STUDENT", "TEACHER"), login.roles());
        assertTrue(response.getHeader("Set-Cookie").contains("Secure"));
        assertTrue(response.getHeader("Set-Cookie").contains("SameSite=Strict"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
        verify(attempts).clear("student@example.com");
    }

    @Test
    void loginRejectsUnknownAndUnverifiedUsersAndTracksFailures() {
        jdbc.update("INSERT INTO users VALUES (7, 'Student', 'student@example.com', ?, FALSE)",
                new BCryptPasswordEncoder().encode("correct-password"));
        var response = new MockHttpServletResponse();

        var error = assertThrows(ResponseStatusException.class, () -> controller.login(
                new AuthController.LoginRequest("student@example.com", "correct-password"),
                new MockHttpServletRequest(), response));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verify(attempts).recordFailure("student@example.com");
        verifyNoInteractions(sessions);
    }

    @Test
    void loginLockSetsRetryAfterForExistingLockAndThresholdFailure() {
        when(attempts.isLocked("locked@example.com")).thenReturn(true);
        var response = new MockHttpServletResponse();
        var locked = assertThrows(ResponseStatusException.class, () -> controller.login(
                new AuthController.LoginRequest("locked@example.com", "wrong"),
                new MockHttpServletRequest(), response));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, locked.getStatusCode());
        assertEquals("900", response.getHeader("Retry-After"));

        when(attempts.recordFailure("threshold@example.com")).thenReturn(true);
        var thresholdResponse = new MockHttpServletResponse();
        var threshold = assertThrows(ResponseStatusException.class, () -> controller.login(
                new AuthController.LoginRequest("threshold@example.com", "wrong"),
                new MockHttpServletRequest(), thresholdResponse));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, threshold.getStatusCode());
        assertEquals("900", thresholdResponse.getHeader("Retry-After"));
    }

    @Test
    void refreshRequiresMarkerAndCookieAndRotatesValidSession() {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.refresh(request, response, null)).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> controller.refresh(request, response, "1")).getStatusCode());
        request.setCookies(new Cookie("other", "ignored"), new Cookie("SC_REFRESH_TOKEN", "refresh-token"));
        when(sessions.refresh("refresh-token")).thenReturn(result(AuthSessionService.RefreshStatus.ROTATED));

        var refreshed = controller.refresh(request, response, "1");

        assertEquals("access", refreshed.accessToken());
        assertEquals(7L, refreshed.id());
        assertTrue(response.getHeader("Set-Cookie").contains("next-refresh"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void refreshMapsRetryAndInvalidSessionToConflictAndUnauthorized() {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("SC_REFRESH_TOKEN", "refresh-token"));
        when(sessions.refresh("refresh-token")).thenReturn(result(AuthSessionService.RefreshStatus.RETRY),
                result(AuthSessionService.RefreshStatus.INVALID));

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.refresh(request, new MockHttpServletResponse(), "1")).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> controller.refresh(request, new MockHttpServletResponse(), "1")).getStatusCode());
    }

    @Test
    void logoutRevokesOptionalCookieAndClearsIt() {
        var request = new MockHttpServletRequest();
        request.setCookies(new Cookie("SC_REFRESH_TOKEN", "refresh-token"));
        var response = new MockHttpServletResponse();

        controller.logout(request, response, "1");

        verify(sessions).revoke("refresh-token");
        assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=0"));
        assertEquals("no-cache", response.getHeader("Pragma"));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.logout(request, new MockHttpServletResponse(), "0")).getStatusCode());
    }
}
