package com.smartcampus.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.smartcampus.dto.ClassSessionRequest;
import com.smartcampus.dto.ClassSessionResponse;
import com.smartcampus.dto.ReservationRequest;
import com.smartcampus.dto.ReservationResponse;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class TeacherScheduleServiceTest {
    @Test
    void createsClassroomBookingThenSessionWithItsBookingId() {
        var reservations = mock(ReservationService.class);
        var sessions = mock(ClassSessionService.class);
        var service = new TeacherScheduleService(reservations, sessions);
        var start = OffsetDateTime.now().plusDays(1);
        var request = new TeacherScheduleService.Request(3L, start, start.plusHours(2), "CS101", "Lecture", true);
        var booking = new ReservationResponse(10L, 7L, 3L, start, start.plusHours(2), "PENDING", OffsetDateTime.now());
        var session = new ClassSessionResponse(20L, 10L, "CS101", "Lecture", 3L, start, start.plusHours(2), OffsetDateTime.now());
        when(reservations.create(any(ReservationRequest.class), eq("CLASSROOM"), eq(7L))).thenReturn(booking);
        when(sessions.create(new ClassSessionRequest(10L, "CS101", "Lecture", true))).thenReturn(session);

        var result = service.create(request, 7L);

        assertEquals(booking, result.reservation());
        assertEquals(session, result.session());
        verify(reservations).create(new ReservationRequest(3L, null, start, start.plusHours(2), null), "CLASSROOM", 7L);
        verify(sessions).create(new ClassSessionRequest(10L, "CS101", "Lecture", true));
    }
}
