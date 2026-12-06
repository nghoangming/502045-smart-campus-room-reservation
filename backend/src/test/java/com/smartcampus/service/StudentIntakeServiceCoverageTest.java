package com.smartcampus.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class StudentIntakeServiceCoverageTest {
    @Mock JdbcTemplate jdbc;
    @Mock UserInvitationService invitations;
    StudentIntakeService service;
    StudentIntakeService.Submission valid = new StudentIntakeService.Submission(
            "Test Student", "012345678", LocalDate.of(2005, 1, 1), "OTHER", "student@test.local", "A", 2025);

    @BeforeEach void setUp() { service = new StudentIntakeService(jdbc, invitations, "school.test"); }

    private StudentIntakeService.Intake intake(String status, Long userId) {
        return new StudentIntakeService.Intake(7L, "Test Student", "012345678", LocalDate.of(2005, 1, 1),
                "OTHER", "student@test.local", "A", "Công nghệ thông tin", 2025, status, userId,
                OffsetDateTime.parse("2026-01-01T10:00:00Z"));
    }

    private StudentIntakeService.Intake map(RowMapper<StudentIntakeService.Intake> mapper,
                                             StudentIntakeService.Intake intake) throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getLong(1)).thenReturn(intake.id());
        when(rs.getString(2)).thenReturn(intake.name());
        when(rs.getString(3)).thenReturn(intake.phone());
        when(rs.getObject(4, LocalDate.class)).thenReturn(intake.birthDate());
        when(rs.getString(5)).thenReturn(intake.gender());
        when(rs.getString(6)).thenReturn(intake.personalEmail());
        when(rs.getString(7)).thenReturn(intake.facultyCode());
        when(rs.getInt(8)).thenReturn(intake.entryYear());
        when(rs.getString(9)).thenReturn(intake.status());
        when(rs.getObject(10, Long.class)).thenReturn(intake.userId());
        when(rs.getObject(11, OffsetDateTime.class)).thenReturn(intake.createdAt());
        return mapper.mapRow(rs, 0);
    }

    @SuppressWarnings("unchecked")
    private void returnMappedIntake(String sql, Long id, StudentIntakeService.Intake intake) {
        when(jdbc.query(contains(sql), any(RowMapper.class), eq(id))).thenAnswer(invocation ->
                List.of(map((RowMapper<StudentIntakeService.Intake>) invocation.getArgument(1), intake)));
    }

    @SuppressWarnings("unchecked")
    private void returnMappedIntakeById(Long id, StudentIntakeService.Intake... intakes) {
        AtomicInteger call = new AtomicInteger();
        when(jdbc.queryForObject(contains("FROM student_intake WHERE intake_id=?"), any(RowMapper.class), eq(id)))
                .thenAnswer(invocation -> {
                    int index = Math.min(call.getAndIncrement(), intakes.length - 1);
                    return map((RowMapper<StudentIntakeService.Intake>) invocation.getArgument(1), intakes[index]);
                });
    }

    @Test void rejectsInvalidRegistrationBeforeWriting() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.submit(null)).getStatusCode());
        for (StudentIntakeService.Submission invalid : List.of(
                new StudentIntakeService.Submission(" ", null, null, null, "student@test.local", "A", 2025),
                new StudentIntakeService.Submission("N".repeat(101), null, null, null, "student@test.local", "A", 2025),
                new StudentIntakeService.Submission("Student", null, null, null, " ", "A", 2025),
                new StudentIntakeService.Submission("Student", null, null, null, "e".repeat(101), "A", 2025),
                new StudentIntakeService.Submission("Student", null, null, null, "bad", "A", 2025),
                new StudentIntakeService.Submission("Student", null, null, null, "student@test.local", " ", 2025),
                new StudentIntakeService.Submission("Student", null, null, null, "student@test.local", "AA", 2025),
                new StudentIntakeService.Submission("Student", null, null, null, "student@test.local", "Z", 2025),
                new StudentIntakeService.Submission("Student", null, null, null, "student@test.local", "A", 1999),
                new StudentIntakeService.Submission("Student", null, null, null, "student@test.local", "A", LocalDate.now().getYear() + 1),
                new StudentIntakeService.Submission("Student", "1".repeat(21), null, null, "student@test.local", "A", 2025),
                new StudentIntakeService.Submission("Student", null, null, "INVALID", "student@test.local", "A", 2025))) {
            assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                    () -> service.submit(invalid)).getStatusCode());
        }
        verifyNoInteractions(jdbc);
    }

    @Test void duplicatePersonalEmailReturnsConflict() {
        when(jdbc.queryForObject(contains("INSERT INTO student_intake"), eq(Long.class), any(Object[].class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.submit(valid)).getStatusCode());
    }

    @Test void retryRejectsUnknownOrProcessedApplication() {
        when(jdbc.query(contains("FOR UPDATE"), org.mockito.ArgumentMatchers.<RowMapper<StudentIntakeService.Intake>>any(), eq(7L)))
                .thenReturn(List.of());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.retry(7L, 1L)).getStatusCode());

        when(jdbc.query(contains("FOR UPDATE"), org.mockito.ArgumentMatchers.<RowMapper<StudentIntakeService.Intake>>any(), eq(8L)))
                .thenReturn(List.of(intake("APPROVED", 10L)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.retry(8L, 1L)).getStatusCode());
    }

    @Test void rejectRequiresPendingApplication() {
        when(jdbc.update(contains("UPDATE student_intake SET status='REJECTED'"), eq(7L))).thenReturn(0);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.reject(7L)).getStatusCode());
    }

    @Test void invalidSchoolDomainPreventsApproval() {
        StudentIntakeService badDomain = new StudentIntakeService(jdbc, invitations, "invalid");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                () -> badDomain.retry(7L, 1L)).getStatusCode());
        verifyNoInteractions(jdbc);
    }

    @Test void registrationCompletesPendingIntakeAndBuildsStudentAccount() {
        when(jdbc.queryForObject(contains("INSERT INTO student_intake"), eq(Long.class), any(Object[].class)))
                .thenReturn(7L);
        returnMappedIntakeById(7L, intake("PENDING", null), intake("APPROVED", 12L));
        returnMappedIntake("FOR UPDATE", 7L, intake("PENDING", null));
        when(jdbc.queryForObject(contains("INSERT INTO student_code_sequence"), eq(Integer.class), eq("A"), eq("25")))
                .thenReturn(42);
        when(invitations.inviteTo(any(UserInvitationService.InviteRequest.class), eq(99L), eq("student@test.local")))
                .thenReturn(new UserInvitationService.InviteResponse(12L, "sa2500042@school.test", "STUDENT", "Công nghệ thông tin"));

        var created = service.register(valid, 99L);

        assertEquals("SA2500042", created.code());
        assertEquals("sa2500042@school.test", created.schoolEmail());
        assertEquals("APPROVED", created.intake().status());
        assertEquals(12L, created.intake().userId());
        verify(invitations).inviteTo(new UserInvitationService.InviteRequest(
                "SA2500042", "Test Student", "sa2500042@school.test", "STUDENT", "Công nghệ thông tin"),
                99L, "student@test.local");
        verify(jdbc).update(contains("UPDATE users SET phone"), eq("012345678"), eq(LocalDate.of(2005, 1, 1)),
                eq("student@test.local"), eq("OTHER"), eq(2025), eq(12L));
    }

    @Test void approvalRejectsExhaustedSequenceAndRejectsPendingIntake() {
        returnMappedIntake("FOR UPDATE", 7L, intake("PENDING", null));
        when(jdbc.queryForObject(contains("INSERT INTO student_code_sequence"), eq(Integer.class), eq("A"), eq("25")))
                .thenReturn(100000);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.retry(7L, 99L)).getStatusCode());

        when(jdbc.update(contains("UPDATE student_intake SET status='REJECTED'"), eq(9L))).thenReturn(1);
        returnMappedIntakeById(9L, intake("REJECTED", null));
        assertEquals("REJECTED", service.reject(9L).status());
    }
}
