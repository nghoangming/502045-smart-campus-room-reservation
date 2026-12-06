package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.smartcampus.auth.AccessService;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class UserProfileCoverageTest {
    @Mock JdbcTemplate jdbc;
    @Mock AccessService access;
    UserProfileController controller;
    @BeforeEach void setUp() { controller = new UserProfileController(jdbc, access); }

    private ResultSet profileRow(Long id) throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getLong(1)).thenReturn(id);
        when(rs.getString(2)).thenReturn("SA2500001");
        when(rs.getString(3)).thenReturn("Student Name");
        when(rs.getString(4)).thenReturn("student@school.test");
        when(rs.getString(5)).thenReturn("Faculty A");
        when(rs.getObject(6, OffsetDateTime.class)).thenReturn(OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        when(rs.getBoolean(7)).thenReturn(true);
        when(rs.getObject(8, LocalDate.class)).thenReturn(LocalDate.of(2005, 1, 2));
        when(rs.getString(9)).thenReturn("0900000000");
        when(rs.getString(10)).thenReturn("personal@example.test");
        when(rs.getBoolean(11)).thenReturn(true);
        when(rs.getString(12)).thenReturn("IT-1");
        when(rs.getObject(13, Integer.class)).thenReturn(2025);
        return rs;
    }

    @SuppressWarnings("unchecked")
    private void returnProfile(Long id) throws Exception {
        when(jdbc.query(contains("FROM users WHERE user_id = ?"), any(RowMapper.class), eq(id))).thenAnswer(invocation -> {
            RowMapper<UserProfileController.Profile> mapper = invocation.getArgument(1);
            when(jdbc.query(contains("SELECT r.role_name"), any(RowMapper.class), eq(id))).thenReturn(List.of("STUDENT"));
            return List.of(mapper.mapRow(profileRow(id), 0));
        });
    }

    @Test void filtersAdminUsersByFaculty() {
        when(jdbc.query(contains("FROM users u JOIN user_roles"), org.mockito.ArgumentMatchers.<RowMapper<UserProfileController.AdminUser>>any(), any(Object[].class)))
                .thenReturn(List.of());
        assertEquals(List.of(), controller.users(1L, null));
        assertEquals(List.of(), controller.users(1L, "IT"));
        verify(jdbc).query(contains("WHERE u.faculty = ?"), org.mockito.ArgumentMatchers.<RowMapper<UserProfileController.AdminUser>>any(), eq("IT"));
        assertEquals(List.of(), controller.users(1L, "  "));
    }

    @Test void facultyUpdateRequiresExistingUserAndKnownFaculty() {
        when(jdbc.query(contains("SELECT user_code"), org.mockito.ArgumentMatchers.<RowMapper<String>>any(), eq(3L)))
                .thenReturn(List.of());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> controller.setFaculty(3L, 1L, new UserProfileController.UpdateFaculty("IT"))).getStatusCode());
        when(jdbc.query(contains("SELECT user_code"), org.mockito.ArgumentMatchers.<RowMapper<String>>any(), eq(3L)))
                .thenReturn(List.of("SA2500001"));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.setFaculty(3L, 1L, new UserProfileController.UpdateFaculty("UNKNOWN"))).getStatusCode());
        when(jdbc.query(contains("FROM faculties"), org.mockito.ArgumentMatchers.<RowMapper<String[]>>any(), any(), any()))
                .thenReturn(java.util.Collections.singletonList(new String[] {"B", "Other"}));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.setFaculty(3L, 1L, new UserProfileController.UpdateFaculty("B"))).getStatusCode());
    }

    @Test void profileUpdateRejectsInvalidYearPhoneAndStudentCodeMismatch() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.update(3L, new UserProfileController.UpdateProfile("Name", null, null, null, 1800))).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.update(3L, new UserProfileController.UpdateProfile("Name", null, "abc", null, null))).getStatusCode());
        when(access.hasRole(3L, "STUDENT")).thenReturn(true);
        when(jdbc.queryForObject(contains("SELECT user_code"), eq(String.class), eq(3L))).thenReturn("SA2500001");
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.update(3L, new UserProfileController.UpdateProfile("Name", null, null, null, 2024))).getStatusCode());
    }

    @Test void changingPasswordNeedsOldPasswordAndDifferentNewPassword() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.changePassword(3L, new UserProfileController.ChangePassword("wrong", "newpassword"))).getStatusCode());
        when(jdbc.query(contains("SELECT password_hash"), org.mockito.ArgumentMatchers.<RowMapper<String>>any(), eq(3L)))
                .thenReturn(List.of(new BCryptPasswordEncoder().encode("oldpassword")));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.changePassword(3L, new UserProfileController.ChangePassword("oldpassword", "oldpassword"))).getStatusCode());
        controller.changePassword(3L, new UserProfileController.ChangePassword("oldpassword", "newpassword"));
        verify(jdbc).update(contains("auth_version=auth_version+1"), anyString(), eq(3L));
        when(jdbc.query(contains("SELECT password_hash"), org.mockito.ArgumentMatchers.<RowMapper<String>>any(), eq(4L)))
                .thenReturn(List.of());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.changePassword(4L, new UserProfileController.ChangePassword("old", "newpassword")))
                .getStatusCode());
    }

    @Test void missingPublicTeacherAndProfileReturn404() {
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> controller.publicTeacher(7L)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> controller.me(7L)).getStatusCode());
    }

    @Test void mapsAdminTeacherAndProfileRowsAndUpdatesStudentProfile() throws Exception {
        when(jdbc.query(contains("FROM users u JOIN user_roles"), org.mockito.ArgumentMatchers.<RowMapper<UserProfileController.AdminUser>>any(), any(Object[].class)))
                .thenAnswer(invocation -> {
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getLong(1)).thenReturn(3L);
                    when(rs.getString(2)).thenReturn("SA2500001");
                    when(rs.getString(3)).thenReturn("Student Name");
                    when(rs.getString(4)).thenReturn("student@school.test");
                    when(rs.getString(5)).thenReturn("Faculty A");
                    when(rs.getString(6)).thenReturn("STUDENT");
                    when(rs.getBoolean(7)).thenReturn(true);
                    return List.of(((RowMapper<UserProfileController.AdminUser>) invocation.getArgument(1)).mapRow(rs, 0));
                });
        assertEquals("STUDENT", controller.users(1L, "Faculty A").getFirst().role());

        when(jdbc.query(contains("SELECT user_id, user_code, full_name, email, faculty FROM users WHERE user_id=?"),
                org.mockito.ArgumentMatchers.<RowMapper<UserProfileController.PublicTeacher>>any(), eq(9L)))
                .thenAnswer(invocation -> {
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getLong(1)).thenReturn(9L);
                    when(rs.getString(2)).thenReturn("T0009");
                    when(rs.getString(3)).thenReturn("Teacher");
                    when(rs.getString(4)).thenReturn("teacher@school.test");
                    when(rs.getString(5)).thenReturn("Faculty A");
                    return List.of(((RowMapper<UserProfileController.PublicTeacher>) invocation.getArgument(1)).mapRow(rs, 0));
                });
        assertEquals("Teacher", controller.publicTeacher(9L).name());

        when(access.hasRole(3L, "STUDENT")).thenReturn(true);
        when(access.hasRole(3L, "ADMIN")).thenReturn(false);
        when(jdbc.queryForObject(contains("SELECT user_code"), eq(String.class), eq(3L))).thenReturn("SA2500001");
        returnProfile(3L);
        var updated = controller.update(3L,
                new UserProfileController.UpdateProfile("  New Name  ", LocalDate.of(2005, 2, 3), " 12345678 ", "  CS-1  ", 2025));
        assertEquals("Student Name", updated.name());
        verify(jdbc).update(contains("UPDATE users SET full_name = ?"), eq("New Name"), eq(LocalDate.of(2005, 2, 3)),
                eq("12345678"), eq("CS-1"), eq(2025), eq(3L));
        assertEquals("STUDENT", controller.me(3L).roles().getFirst());
        assertEquals(2025, controller.getUser(3L, 1L).entryYear());
    }

    @Test void allowsFacultyUpdateForNonstandardUserCodeAndCleansBlankFields() throws Exception {
        when(jdbc.query(contains("SELECT user_code"), org.mockito.ArgumentMatchers.<RowMapper<String>>any(), eq(3L)))
                .thenReturn(List.of("TEACHER-CODE"));
        when(jdbc.query(contains("FROM faculties"), org.mockito.ArgumentMatchers.<RowMapper<String[]>>any(), any(), any()))
                .thenReturn(java.util.Collections.singletonList(new String[] {"B", "Other"}));
        returnProfile(3L);
        assertEquals("Student Name", controller.setFaculty(3L, 1L,
                new UserProfileController.UpdateFaculty(" B ")).name());
        verify(jdbc).update(contains("SET faculty = ?"), eq("Other"), eq("B"), eq(3L));

        when(access.hasRole(4L, "STUDENT")).thenReturn(false);
        when(access.hasRole(4L, "ADMIN")).thenReturn(false);
        returnProfile(4L);
        controller.update(4L, new UserProfileController.UpdateProfile("Name", null, "  ", "ignored", null));
        verify(jdbc).update(contains("UPDATE users SET full_name = ?"), eq("Name"), isNull(), isNull(),
                isNull(), isNull(), eq(4L));
    }
}
