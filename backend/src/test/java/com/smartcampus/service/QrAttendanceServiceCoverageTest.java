package com.smartcampus.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.smartcampus.controller.QrAttendanceController.AttendanceResponse;
import com.smartcampus.controller.QrAttendanceController.CheckInRequest;
import com.smartcampus.controller.QrAttendanceController.CorrectionRequest;
import com.smartcampus.controller.QrAttendanceController.QrResponse;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class QrAttendanceServiceCoverageTest {
    @Mock JdbcTemplate jdbc;
    QrAttendanceService service;
    @BeforeEach void setUp() {
        service = new QrAttendanceService(jdbc);
        TransactionSynchronizationManager.setActualTransactionActive(true);
    }
    @AfterEach void tearDown() { TransactionSynchronizationManager.setActualTransactionActive(false); }

    private void allow(Long userId, String role, String permission) {
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(userId), eq(role), eq(permission)))
                .thenReturn(1);
    }

    private void setIdentity(Long userId, String role) {
        doReturn(userId.toString()).when(jdbc).queryForObject("SELECT set_config('app.user_id', ?, true)",
                String.class, userId.toString());
        doReturn(role).when(jdbc).queryForObject("SELECT set_config('app.role', ?, true)", String.class, role);
    }

    private ResultSet attendanceRow(Long id, long sessionId, long userId, long seatId, int seatNumber,
                                    String status, String name) throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getLong(1)).thenReturn(id == null ? 0L : id);
        when(rs.getLong(2)).thenReturn(sessionId);
        when(rs.getLong(3)).thenReturn(userId);
        when(rs.getLong(4)).thenReturn(seatId);
        when(rs.getInt(5)).thenReturn(seatNumber);
        when(rs.getString(6)).thenReturn(status);
        when(rs.getObject(7, OffsetDateTime.class)).thenReturn(OffsetDateTime.parse("2026-06-01T09:00:00Z"));
        when(rs.getString(8)).thenReturn(name);
        return rs;
    }

    private ResultSet listAttendanceRow(Long id, long userId, long seatId, int seatNumber,
                                        String status, String name) throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getObject(1, Long.class)).thenReturn(id);
        when(rs.getLong(2)).thenReturn(userId);
        when(rs.getLong(3)).thenReturn(seatId);
        when(rs.getInt(4)).thenReturn(seatNumber);
        when(rs.getString(5)).thenReturn(status);
        when(rs.getObject(6, OffsetDateTime.class)).thenReturn(OffsetDateTime.parse("2026-06-01T09:00:00Z"));
        when(rs.getString(7)).thenReturn(name);
        return rs;
    }

    @SuppressWarnings("unchecked")
    private AttendanceResponse mapAttendance(org.springframework.jdbc.core.RowMapper<AttendanceResponse> mapper,
                                             Long id, long sessionId, long userId, long seatId, int seatNumber,
                                             String status, String name) throws Exception {
        return mapper.mapRow(attendanceRow(id, sessionId, userId, seatId, seatNumber, status, name), 0);
    }

    private AttendanceResponse mapListAttendance(org.springframework.jdbc.core.RowMapper<AttendanceResponse> mapper,
                                                Long id, long userId, long seatId, int seatNumber,
                                                String status, String name) throws Exception {
        return mapper.mapRow(listAttendanceRow(id, userId, seatId, seatNumber, status, name), 0);
    }

    @Test void rejectsCheckInWithoutPermissionOrSession() {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.checkIn(new CheckInRequest("CODE", "QR", 5L), 3L)).getStatusCode());
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(3L), eq("STUDENT"), eq("CHECK_IN_QR"))).thenReturn(1);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.checkIn(new CheckInRequest("CODE", "MANUAL_CODE", null), 3L)).getStatusCode());
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(4L), eq("STUDENT"), eq("CHECK_IN_QR")))
                .thenReturn(0);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.checkIn(new CheckInRequest("CODE", "QR", 5L), 4L)).getStatusCode());
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(3L), eq("STUDENT"), eq("CHECK_IN_QR")))
                .thenReturn(1);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.checkIn(new CheckInRequest("CODE", "invalid", 5L), 3L)).getStatusCode());
    }

    @Test void teacherMayOnlyListOwnSession() {
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(7L), eq("TEACHER"), eq("VIEW_ATTENDANCE"))).thenReturn(1);
        doReturn("7").when(jdbc).queryForObject("SELECT set_config('app.user_id', ?, true)", String.class, "7");
        doReturn("TEACHER").when(jdbc).queryForObject("SELECT set_config('app.role', ?, true)", String.class, "TEACHER");
        when(jdbc.queryForObject(contains("SELECT b.user_id"), eq(Long.class), eq(5L))).thenReturn(8L);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.list(5L, 7L)).getStatusCode());
    }

    @Test void missingAttendanceCannotBeCancelled() {
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(7L), eq("TEACHER"), eq("MANAGE_ATTENDANCE"))).thenReturn(1);
        when(jdbc.query(contains("FROM attendance WHERE attendance_id=?"), org.mockito.ArgumentMatchers.<RowMapper<long[]>>any(), eq(10L))).thenReturn(List.of());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.cancel(10L, 7L)).getStatusCode());
    }

    @Test void teacherCanRevokeExistingCheckIn() {
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(7L), eq("TEACHER"), eq("MANAGE_ATTENDANCE"))).thenReturn(1);
        doReturn("7").when(jdbc).queryForObject("SELECT set_config('app.user_id', ?, true)", String.class, "7");
        doReturn("TEACHER").when(jdbc).queryForObject("SELECT set_config('app.role', ?, true)", String.class, "TEACHER");
        when(jdbc.query(contains("FROM attendance WHERE attendance_id=?"), org.mockito.ArgumentMatchers.<RowMapper<long[]>>any(), eq(10L)))
                .thenReturn(java.util.Collections.singletonList(new long[] {5L, 3L}));
        service.cancel(10L, 7L);
        verify(jdbc).queryForObject("SELECT attendance_id FROM revoke_class_checkin(?,?,?)", Long.class, 5L, 3L, 7L);
    }

    @Test void correctionRejectsBlankReasonAndMissingAttendance() {
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(7L), eq("TEACHER"), eq("MANAGE_ATTENDANCE"))).thenReturn(1);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.correct(10L, new CorrectionRequest("PRESENT", " "), 7L)).getStatusCode());
        when(jdbc.query(contains("FROM attendance WHERE attendance_id=?"), org.mockito.ArgumentMatchers.<RowMapper<Long>>any(), eq(10L))).thenReturn(List.of());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.correct(10L, new CorrectionRequest("PRESENT", "Correction"), 7L)).getStatusCode());
    }

    @Test void finalizationRequiresExistingSession() {
        when(jdbc.queryForObject(contains("FROM user_roles"), eq(Integer.class), eq(7L), eq("TEACHER"), eq("MANAGE_ATTENDANCE"))).thenReturn(1);
        when(jdbc.query(contains("FROM class_sessions cs JOIN bookings b"), org.mockito.ArgumentMatchers.<RowMapper<Long>>any(), eq(5L))).thenReturn(List.of());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.finalizeAttendance(5L, 7L)).getStatusCode());
    }

    @Test void generatesChallengeAndChecksInUsingNormalizedManualCode() throws Exception {
        allow(7L, "TEACHER", "MANAGE_ATTENDANCE");
        setIdentity(7L, "TEACHER");
        when(jdbc.queryForObject(contains("issue_checkin_challenge"), any(RowMapper.class), eq(5L), eq(7L)))
                .thenAnswer(invocation -> {
                    ResultSet rs = mock(ResultSet.class);
                    when(rs.getLong(1)).thenReturn(5L);
                    when(rs.getString(2)).thenReturn("signed-token");
                    when(rs.getString(3)).thenReturn("123456");
                    when(rs.getObject(4, OffsetDateTime.class)).thenReturn(OffsetDateTime.parse("2026-06-01T09:00:00Z"));
                    return ((RowMapper<QrResponse>) invocation.getArgument(1)).mapRow(rs, 0);
                });
        var qr = service.generate(5L, 7L);
        assertEquals("signed-token", qr.token());
        assertEquals("123456", qr.manualCode());

        allow(3L, "STUDENT", "CHECK_IN_QR");
        setIdentity(3L, "STUDENT");
        when(jdbc.queryForObject("SELECT submit_class_checkin(?,?,?,?)", Long.class,
                5L, 3L, "MANUAL_CODE", "CODE")).thenReturn(44L);
        when(jdbc.queryForObject(contains("WHERE a.checkin_id=?"), any(RowMapper.class), eq(44L)))
                .thenAnswer(invocation -> mapAttendance((org.springframework.jdbc.core.RowMapper<AttendanceResponse>) invocation.getArgument(1),
                        44L, 5L, 3L, 12L, 2, "PRESENT", "Student"));

        var checkedIn = service.checkIn(new CheckInRequest(" CODE ", "manual_code", 5L), 3L);

        assertEquals(44L, checkedIn.id());
        assertEquals("Student", checkedIn.studentName());
        verify(jdbc).queryForObject("SELECT submit_class_checkin(?,?,?,?)", Long.class,
                5L, 3L, "MANUAL_CODE", "CODE");
    }

    @Test void listsOwnAttendanceWithAndWithoutCheckIn() throws Exception {
        allow(7L, "TEACHER", "VIEW_ATTENDANCE");
        setIdentity(7L, "TEACHER");
        when(jdbc.queryForObject(contains("SELECT b.user_id"), eq(Long.class), eq(5L))).thenReturn(7L);
        when(jdbc.query(contains("LEFT JOIN attendance a"), any(RowMapper.class), eq(5L))).thenAnswer(invocation -> {
            var mapper = (org.springframework.jdbc.core.RowMapper<AttendanceResponse>) invocation.getArgument(1);
            return List.of(mapListAttendance(mapper, null, 3L, 12L, 2, null, "Student"),
                    mapListAttendance(mapper, 45L, 4L, 13L, 3, "LATE", "Other Student"));
        });

        var attendance = service.list(5L, 7L);

        assertEquals("NOT_CHECKED_IN", attendance.get(0).status());
        assertEquals("LATE", attendance.get(1).status());

        allow(3L, "STUDENT", "VIEW_OWN_ATTENDANCE");
        setIdentity(3L, "STUDENT");
        when(jdbc.query(contains("FROM own_attendance a"), any(RowMapper.class), eq(3L))).thenAnswer(invocation ->
                List.of(mapAttendance((org.springframework.jdbc.core.RowMapper<AttendanceResponse>) invocation.getArgument(1),
                        45L, 5L, 3L, 12L, 2, "PRESENT", "Student")));
        assertEquals("PRESENT", service.myAttendance(3L).getFirst().status());
    }

    @Test void correctsAttendanceAndFinalizesOwnedSession() {
        allow(7L, "TEACHER", "MANAGE_ATTENDANCE");
        setIdentity(7L, "TEACHER");
        when(jdbc.query(contains("FROM attendance WHERE attendance_id=?"), org.mockito.ArgumentMatchers.<RowMapper<Long>>any(), eq(10L)))
                .thenReturn(List.of(5L));
        when(jdbc.queryForObject(contains("correct_attendance"), eq(Long.class), eq(10L), eq("EXCUSED"), eq("Approved reason")))
                .thenReturn(10L);
        when(jdbc.queryForObject(contains("WHERE a.attendance_id=?"), any(RowMapper.class), eq(10L)))
                .thenAnswer(invocation -> mapAttendance((org.springframework.jdbc.core.RowMapper<AttendanceResponse>) invocation.getArgument(1),
                        10L, 5L, 3L, 12L, 2, "EXCUSED", "Student"));
        var corrected = service.correct(10L, new CorrectionRequest("EXCUSED", " Approved reason "), 7L);
        assertEquals("EXCUSED", corrected.status());

        when(jdbc.query(contains("FROM class_sessions cs JOIN bookings b"), org.mockito.ArgumentMatchers.<RowMapper<Long>>any(), eq(5L)))
                .thenReturn(List.of(7L));
        when(jdbc.queryForObject("SELECT finalize_class_attendance(?)", Integer.class, 5L)).thenReturn(2);
        assertEquals(2, service.finalizeAttendance(5L, 7L));

        when(jdbc.query(contains("FROM class_sessions cs JOIN bookings b"), org.mockito.ArgumentMatchers.<RowMapper<Long>>any(), eq(6L)))
                .thenReturn(List.of(7L));
        allow(8L, "TEACHER", "MANAGE_ATTENDANCE");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.finalizeAttendance(6L, 8L)).getStatusCode());
    }
}
