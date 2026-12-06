package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.auth.AccessService;
import com.smartcampus.dto.ReservationRequest;
import com.smartcampus.dto.ReservationResponse;
import com.smartcampus.service.ReservationService;
import com.smartcampus.service.TeacherScheduleService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReservationControllerCoverageTest {
    private final ReservationService reservations = mock(ReservationService.class);
    private final AccessService access = mock(AccessService.class);
    private final TeacherScheduleService schedules = mock(TeacherScheduleService.class);
    private final StudyRoomReservationController study = new StudyRoomReservationController(reservations, access);
    private final ClassroomReservationController classroom = new ClassroomReservationController(reservations, access, schedules);

    private ReservationResponse booking(long id, long owner) {
        var start = OffsetDateTime.now().plusDays(1);
        return new ReservationResponse(id, owner, 3L, start, start.plusHours(1), "PENDING", OffsetDateTime.now());
    }

    @Test
    void studyListLimitsNonAdminsToTheirOwnBookings() {
        var mine = booking(1, 7);
        var other = booking(2, 8);
        when(reservations.list("PENDING", "STUDY")).thenReturn(List.of(mine, other));

        assertEquals(List.of(mine), study.list("PENDING", 7L));
        when(access.hasRole(7L, "ADMIN")).thenReturn(true);
        assertEquals(List.of(mine, other), study.list("PENDING", 7L));
    }

    @Test
    void classroomListLimitsNonAdminsToTheirOwnBookings() {
        var mine = booking(1, 7);
        var other = booking(2, 8);
        when(reservations.list(null, "CLASSROOM")).thenReturn(List.of(mine, other));

        assertEquals(List.of(mine), classroom.list(null, 7L));
        when(access.hasRole(7L, "ADMIN")).thenReturn(true);
        assertEquals(List.of(mine, other), classroom.list(null, 7L));
    }

    @Test
    void studyWritesCheckRolesAndOwnership() {
        var request = new ReservationRequest(3L, null, OffsetDateTime.now().plusDays(1),
                OffsetDateTime.now().plusDays(1).plusHours(1), null);
        var reservation = booking(1, 7);
        when(reservations.create(request, "STUDY", 7L)).thenReturn(reservation);
        when(reservations.getById(1L, "STUDY")).thenReturn(reservation);
        when(reservations.cancel(1L, "STUDY", 7L)).thenReturn(reservation);

        assertEquals(reservation, study.create(request, 7L));
        verify(access).requireRole(7L, "STUDENT");
        assertEquals(reservation, study.getById(1L, 7L));
        assertEquals(reservation, study.cancel(1L, 7L));
        verify(access, times(2)).requireOwnerOrAdmin(7L, 7L);

        study.approve(1L, 9L);
        study.reject(1L, 9L);
        verify(access, times(2)).requireRole(9L, "ADMIN");
        verify(reservations).decide(1L, "STUDY", true, 9L);
        verify(reservations).decide(1L, "STUDY", false, 9L);
    }

    @Test
    void classroomWritesCheckTeacherAndAdminRoles() {
        var request = new ReservationRequest(3L, null, OffsetDateTime.now().plusDays(1),
                OffsetDateTime.now().plusDays(1).plusHours(1), null);
        var reservation = booking(1, 7);
        when(reservations.create(request, "CLASSROOM", 7L)).thenReturn(reservation);
        when(reservations.getById(1L, "CLASSROOM")).thenReturn(reservation);
        when(reservations.cancel(1L, "CLASSROOM", 7L)).thenReturn(reservation);

        assertEquals(reservation, classroom.create(request, 7L));
        assertEquals(reservation, classroom.getById(1L, 7L));
        assertEquals(reservation, classroom.cancel(1L, 7L));
        verify(access).requireRole(7L, "TEACHER");
        verify(access, times(2)).requireOwnerOrAdmin(7L, 7L);

        classroom.approve(1L, 9L);
        classroom.reject(1L, 9L);
        verify(access, times(2)).requireRole(9L, "ADMIN");
        verify(reservations).decide(1L, "CLASSROOM", true, 9L);
        verify(reservations).decide(1L, "CLASSROOM", false, 9L);
    }
}
