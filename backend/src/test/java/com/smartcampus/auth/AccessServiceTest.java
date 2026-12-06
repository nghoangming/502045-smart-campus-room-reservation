package com.smartcampus.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;

class AccessServiceTest {
    private AccessService access;

    @BeforeEach
    void setUp() {
        var source = new DriverManagerDataSource("jdbc:h2:mem:access-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(source);
        jdbc.execute("CREATE TABLE roles (role_id BIGINT PRIMARY KEY, role_name VARCHAR(30))");
        jdbc.execute("CREATE TABLE user_roles (user_id BIGINT, role_id BIGINT)");
        jdbc.execute("CREATE TABLE permissions (permission_id BIGINT PRIMARY KEY, permission_name VARCHAR(50))");
        jdbc.execute("CREATE TABLE role_permissions (role_id BIGINT, permission_id BIGINT)");
        jdbc.update("INSERT INTO roles VALUES (1, 'ADMIN'), (2, 'STUDENT')");
        jdbc.update("INSERT INTO user_roles VALUES (7, 2), (9, 1)");
        jdbc.update("INSERT INTO permissions VALUES (1, 'VIEW_ROOMS'), (2, 'EDIT_ROOMS')");
        jdbc.update("INSERT INTO role_permissions VALUES (2, 1), (1, 1), (1, 2)");
        access = new AccessService(jdbc);
    }

    @Test
    void rolesReflectActualMembershipAndRequireRoleRejectsMissingRole() {
        assertTrue(access.hasRole(7L, "STUDENT"));
        assertFalse(access.hasRole(7L, "ADMIN"));
        access.requireRole(9L, "ADMIN");
        var error = assertThrows(ResponseStatusException.class, () -> access.requireRole(7L, "ADMIN"));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void permissionsRequireBothAssignedRoleAndPermission() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AccessService permissionAccess = new AccessService(jdbc);
        when(jdbc.queryForObject(contains("JOIN permissions"), eq(Integer.class), eq(7L), eq("STUDENT"), eq("VIEW_ROOMS")))
                .thenReturn(1);
        when(jdbc.queryForObject(contains("JOIN permissions"), eq(Integer.class), eq(7L), eq("STUDENT"), eq("EDIT_ROOMS")))
                .thenReturn(0);
        assertTrue(permissionAccess.hasPermission(7L, "STUDENT", "VIEW_ROOMS"));
        assertFalse(permissionAccess.hasPermission(7L, "STUDENT", "EDIT_ROOMS"));
        assertFalse(permissionAccess.hasPermission(7L, "ADMIN", "VIEW_ROOMS"));
        permissionAccess.requirePermission(7L, "STUDENT", "VIEW_ROOMS");
        var error = assertThrows(ResponseStatusException.class,
                () -> permissionAccess.requirePermission(7L, "STUDENT", "EDIT_ROOMS"));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void ownerOrAdminAllowsOwnerAndAdminButRejectsOtherStudent() {
        access.requireOwnerOrAdmin(7L, 7L);
        access.requireOwnerOrAdmin(9L, 7L);
        var error = assertThrows(ResponseStatusException.class,
                () -> access.requireOwnerOrAdmin(7L, 9L));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void nullCountsAreTreatedAsNoAccess() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AccessService nullAccess = new AccessService(jdbc);
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(7L), eq("STUDENT")))
                .thenReturn(null);
        when(jdbc.queryForObject(contains("JOIN permissions"), eq(Integer.class), eq(7L), eq("STUDENT"), eq("VIEW_ROOMS")))
                .thenReturn(null);
        assertFalse(nullAccess.hasRole(7L, "STUDENT"));
        assertFalse(nullAccess.hasPermission(7L, "STUDENT", "VIEW_ROOMS"));
    }
}
