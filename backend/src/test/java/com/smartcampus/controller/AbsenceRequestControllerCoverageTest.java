package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import com.smartcampus.auth.AccessService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;

class AbsenceRequestControllerCoverageTest {
    @Test
    void listShowsOwnAndTaughtStudentRequestsButHidesOtherStudents() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:absences-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE bookings (booking_id BIGINT, user_id BIGINT)");
        jdbc.execute("CREATE TABLE class_sessions (class_session_id BIGINT, booking_id BIGINT)");
        jdbc.execute("CREATE TABLE roles (role_id BIGINT, role_name VARCHAR(30))");
        jdbc.execute("CREATE TABLE user_roles (user_id BIGINT, role_id BIGINT)");
        jdbc.execute("CREATE TABLE absence_requests (absence_request_id BIGINT, user_id BIGINT, class_session_id BIGINT, request_type VARCHAR(30), reason VARCHAR(200), status VARCHAR(30), reviewed_by BIGINT, created_at TIMESTAMP WITH TIME ZONE, reviewed_at TIMESTAMP WITH TIME ZONE)");
        jdbc.update("INSERT INTO bookings VALUES (10, 7), (20, 8)");
        jdbc.update("INSERT INTO class_sessions VALUES (100, 10), (200, 20)");
        jdbc.update("INSERT INTO absence_requests VALUES (1, 7, 200, 'STUDENT', 'Own', 'PENDING', NULL, CURRENT_TIMESTAMP, NULL)");
        jdbc.update("INSERT INTO absence_requests VALUES (2, 8, 100, 'STUDENT', 'Taught', 'PENDING', NULL, CURRENT_TIMESTAMP, NULL)");
        jdbc.update("INSERT INTO absence_requests VALUES (3, 8, 200, 'STUDENT', 'Private', 'PENDING', NULL, CURRENT_TIMESTAMP, NULL)");

        var controller = new AbsenceRequestController(jdbc, mock(AccessService.class));
        var visible = controller.list(7L);

        assertEquals(2, visible.size());
        assertTrue(visible.stream().anyMatch(a -> a.reason().equals("Own")));
        assertTrue(visible.stream().anyMatch(a -> a.reason().equals("Taught")));
        assertFalse(visible.stream().anyMatch(a -> a.reason().equals("Private")));
    }

    @Test
    void studentRequestAndTeacherReviewRejectWrongRoleBeforeDatabaseCall() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AccessService access = mock(AccessService.class);
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(access).requireRole(7L, "STUDENT");
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(access).requireRole(7L, "TEACHER");
        var controller = new AbsenceRequestController(jdbc, access);

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.request(100L, new AbsenceRequestController.Reason("Sick"), 7L)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.review(1L, new AbsenceRequestController.Decision(true, "OK"), 7L)).getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test
    void requestAndReviewReturnThePersistedAbsenceRecord() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:absence-workflow-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = spy(new JdbcTemplate(dataSource));
        jdbc.execute("CREATE TABLE absence_requests (absence_request_id BIGINT, user_id BIGINT, class_session_id BIGINT, request_type VARCHAR(30), reason VARCHAR(200), status VARCHAR(30), reviewed_by BIGINT, created_at TIMESTAMP WITH TIME ZONE, reviewed_at TIMESTAMP WITH TIME ZONE)");
        jdbc.update("INSERT INTO absence_requests VALUES (1, 7, 100, 'STUDENT', 'Sick', 'PENDING', NULL, CURRENT_TIMESTAMP, NULL)");
        doReturn(1L).when(jdbc).queryForObject(startsWith("SELECT absence_request_id FROM request_student_absence"),
                eq(Long.class), eq(100L), eq(7L), eq("Sick"));
        doReturn(1L).when(jdbc).queryForObject(startsWith("SELECT absence_request_id FROM review_student_absence"),
                eq(Long.class), eq(1L), eq(9L), eq(true), eq("Approved"));
        var access = mock(AccessService.class);
        var controller = new AbsenceRequestController(jdbc, access);

        var requested = controller.request(100L, new AbsenceRequestController.Reason("Sick"), 7L);
        assertEquals(1L, requested.id());
        assertEquals("PENDING", requested.status());
        var reviewed = controller.review(1L, new AbsenceRequestController.Decision(true, "Approved"), 9L);
        assertEquals(1L, reviewed.id());
        verify(access).requireRole(7L, "STUDENT");
        verify(access).requireRole(9L, "TEACHER");
    }
}
