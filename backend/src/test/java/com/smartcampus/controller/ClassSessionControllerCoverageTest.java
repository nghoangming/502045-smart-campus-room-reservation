package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.auth.AccessService;
import com.smartcampus.dto.ClassSessionRequest;
import com.smartcampus.dto.ClassSessionResponse;
import com.smartcampus.dto.ReservationResponse;
import com.smartcampus.service.ClassSessionService;
import com.smartcampus.service.ReservationService;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ClassSessionControllerCoverageTest {
    private final ClassSessionService sessions = mock(ClassSessionService.class);
    private final ReservationService reservations = mock(ReservationService.class);
    private final AccessService access = mock(AccessService.class);
    private final ClassSessionController controller = new ClassSessionController(sessions, reservations, access);

    private ClassSessionResponse session(long id, long bookingId) {
        return new ClassSessionResponse(id, bookingId, "CS101", "Lecture", 3L, null, null, null);
    }

    private ReservationResponse booking(long id, long owner) {
        return new ReservationResponse(id, owner, 3L, null, null, "CONFIRMED", OffsetDateTime.now());
    }

    @Test
    void studentCannotReadSessionOutsideFacultySchedule() {
        when(sessions.getById(1L)).thenReturn(session(1, 10));
        when(access.hasRole(7L, "STUDENT")).thenReturn(true);
        var error = assertThrows(ResponseStatusException.class, () -> controller.getById(1L, 7L));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        when(sessions.visibleToStudent(1L, 7L)).thenReturn(true);
        assertEquals(1L, controller.getById(1L, 7L).id());
    }

    @Test
    void teacherReadsAndCreatesOnlyOwnClassroomSessions() {
        var current = session(1, 10);
        var request = new ClassSessionRequest(10L, "CS101", "Lecture");
        when(sessions.getById(1L)).thenReturn(current);
        when(access.hasRole(7L, "TEACHER")).thenReturn(true);
        when(reservations.getById(10L, "CLASSROOM")).thenReturn(booking(10, 7));
        when(sessions.create(request)).thenReturn(current);

        assertEquals(current, controller.getById(1L, 7L));
        assertEquals(current, controller.create(request, 7L));
        verify(access).requireRole(7L, "TEACHER");
        verify(access, times(2)).requireOwnerOrAdmin(7L, 7L);
    }

    @Test
    void dateRangeRequiresBothBoundsAndExcludesSingleDate() {
        var date = LocalDate.of(2026, 12, 6);
        assertThrows(IllegalArgumentException.class, () -> controller.list(null, date, null, 7L));
        assertThrows(IllegalArgumentException.class, () -> controller.list(date, date, date, 7L));
        verifyNoInteractions(sessions);
    }

    @Test
    void studentListsUseScopedServiceQueries() {
        var date = LocalDate.of(2026, 12, 6);
        when(access.hasRole(7L, "STUDENT")).thenReturn(true);
        when(sessions.listForStudent(7L, date, date)).thenReturn(List.of(session(1, 10)));
        assertEquals(1, controller.list(date, null, null, 7L).size());
        assertEquals(List.of(), controller.list(null, date, date.plusDays(7), 7L));
        verify(sessions).listForStudent(7L, date, date.plusDays(7));
    }

    @Test
    void teacherListsContainOnlyOwnBookings() {
        var mine = session(1, 10);
        var other = session(2, 20);
        when(access.hasRole(7L, "TEACHER")).thenReturn(true);
        when(sessions.list()).thenReturn(List.of(mine, other));
        when(reservations.list(null, "CLASSROOM")).thenReturn(List.of(booking(10, 7), booking(20, 8)));
        assertEquals(List.of(mine), controller.list(null, null, null, 7L));
        when(access.hasRole(7L, "ADMIN")).thenReturn(true);
        assertEquals(List.of(mine, other), controller.list(null, null, null, 7L));
    }

    @Test
    void adminCanListByDateOrRangeWithoutTeacherFiltering() {
        var date = LocalDate.of(2026, 12, 6);
        var current = session(1, 10);
        when(access.hasRole(9L, "ADMIN")).thenReturn(true);
        when(sessions.listByDate(date)).thenReturn(List.of(current));
        when(sessions.listBetween(date, date.plusDays(7))).thenReturn(List.of(current));

        assertEquals(List.of(current), controller.list(date, null, null, 9L));
        assertEquals(List.of(current), controller.list(null, date, date.plusDays(7), 9L));
        verifyNoInteractions(reservations);
    }

    @Test
    void absenceWorkflowChecksOwnerAndAdminDecisionRole() {
        var current = session(1, 10);
        when(sessions.getById(1L)).thenReturn(current);
        when(reservations.getById(10L, "CLASSROOM")).thenReturn(booking(10, 7));
        when(sessions.reportAbsence(1L, 7L, "Sick")).thenReturn(current);
        assertEquals(current, controller.reportAbsence(1L, "Sick", 7L));
        verify(access).requireOwnerOrAdmin(7L, 7L);

        controller.approveAbsence(1L, 9L);
        controller.rejectAbsence(1L, 9L);
        verify(access, times(2)).requireRole(9L, "ADMIN");
        verify(sessions).decideAbsence(1L, 9L, true);
        verify(sessions).decideAbsence(1L, 9L, false);
    }
}
