package com.smartcampus.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.smartcampus.dto.ClassSessionRequest;
import com.smartcampus.entity.Booking;
import com.smartcampus.entity.ClassSession;
import com.smartcampus.entity.Room;
import com.smartcampus.exception.ReservationConflictException;
import com.smartcampus.exception.ResourceNotFoundException;
import com.smartcampus.repository.*;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ClassSessionServiceCoverageTest {
    @Mock BookingRepository bookings;
    @Mock ClassSessionRepository sessions;
    @Mock RoomRepository rooms;
    @Mock SeatReservationRepository seats;
    @Mock JdbcTemplate jdbc;
    ClassSessionService service;
    ClassSessionRequest request = new ClassSessionRequest(8L, "IT001", "Algorithms");

    @BeforeEach void setUp() { service = new ClassSessionService(bookings, sessions, rooms, seats, jdbc); }

    private ClassSession session(long id) {
        ClassSession value = mock(ClassSession.class);
        when(value.getId()).thenReturn(id);
        return value;
    }

    private record SessionRow(long sessionId, long teacherId, String bookingStatus, String calendarStatus) { }

    private void stubResponseRows(SessionRow... rows) {
        doAnswer(invocation -> {
            RowCallbackHandler handler = invocation.getArgument(1);
            for (SessionRow row : rows) {
                ResultSet rs = mock(ResultSet.class);
                when(rs.getLong(1)).thenReturn(row.sessionId());
                when(rs.getLong(2)).thenReturn(row.teacherId());
                when(rs.getString(3)).thenReturn(row.bookingStatus());
                when(rs.getString(4)).thenReturn(row.calendarStatus());
                handler.processRow(rs);
            }
            return null;
        }).when(jdbc).query(contains("JOIN class_session_calendar"), any(RowCallbackHandler.class), any(Object[].class));
    }

    @Test void rejectsMissingOrCancelledBooking() {
        assertThrows(ResourceNotFoundException.class, () -> service.create(request));
        Booking cancelled = mock(Booking.class);
        when(cancelled.getStatus()).thenReturn("CANCELLED");
        when(bookings.findByIdForUpdate(8L)).thenReturn(Optional.of(cancelled));
        assertThrows(IllegalArgumentException.class, () -> service.create(request));
    }

    @Test void rejectsMissingOrNonClassroomRoom() {
        Booking booking = mock(Booking.class);
        when(booking.getStatus()).thenReturn("PENDING");
        when(booking.getRoomId()).thenReturn(2L);
        when(bookings.findByIdForUpdate(8L)).thenReturn(Optional.of(booking));
        assertThrows(ResourceNotFoundException.class, () -> service.create(request));
        Room study = mock(Room.class);
        when(study.getType()).thenReturn("SELF_STUDY");
        when(rooms.findById(2L)).thenReturn(Optional.of(study));
        assertThrows(IllegalArgumentException.class, () -> service.create(request));
    }

    @Test void rejectsDuplicateAndOversizedSession() {
        Booking booking = mock(Booking.class);
        when(booking.getStatus()).thenReturn("CONFIRMED");
        when(booking.getRoomId()).thenReturn(2L);
        when(booking.getId()).thenReturn(8L);
        when(bookings.findByIdForUpdate(8L)).thenReturn(Optional.of(booking));
        Room room = mock(Room.class);
        when(room.getType()).thenReturn("LAB");
        when(rooms.findById(2L)).thenReturn(Optional.of(room));
        when(sessions.findByBookingId(8L)).thenReturn(Optional.of(mock(com.smartcampus.entity.ClassSession.class)));
        assertThrows(ReservationConflictException.class, () -> service.create(request));
        when(sessions.findByBookingId(8L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.create(new ClassSessionRequest(8L, "X".repeat(31), "Title")));
    }

    @Test void rejectsInvalidDateRanges() {
        LocalDate today = LocalDate.now();
        assertThrows(IllegalArgumentException.class, () -> service.listBetween(today, today.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> service.listForStudent(3L, today, today.plusDays(32)));
        assertThrows(IllegalArgumentException.class, () -> service.listForStudent(3L, null, today));
        assertThrows(IllegalArgumentException.class, () -> service.listForStudent(3L, today, null));
    }

    @Test void listsEmptyRangesAndChecksVisibility() {
        when(sessions.findActiveOnDate(any(), any())).thenReturn(List.of());
        assertEquals(List.of(), service.listByDate(LocalDate.now()));
        when(sessions.findForStudent(3L)).thenReturn(List.of());
        assertEquals(List.of(), service.listForStudent(3L, null, null));
        when(sessions.countVisibleToStudent(5L, 3L)).thenReturn(1L);
        assertTrue(service.visibleToStudent(5L, 3L));
        assertFalse(service.visibleToStudent(6L, 3L));
        when(sessions.findForStudentBetween(eq(3L), any(), any())).thenReturn(List.of());
        assertEquals(List.of(), service.listForStudent(3L, LocalDate.now(), LocalDate.now().plusDays(1)));
    }

    @Test void absenceDecisionRequiresPendingRequest() {
        when(sessions.findById(5L)).thenReturn(Optional.of(mock(com.smartcampus.entity.ClassSession.class)));
        when(jdbc.query(contains("FROM absence_requests"), org.mockito.ArgumentMatchers.<RowMapper<Long>>any(), eq(5L))).thenReturn(List.of());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.decideAbsence(5L, 1L, true)).getStatusCode());
    }

    @Test void createsSessionAndBuildsResponse() {
        Booking booking = mock(Booking.class);
        when(booking.getId()).thenReturn(8L);
        when(booking.getRoomId()).thenReturn(2L);
        when(booking.getUserId()).thenReturn(12L);
        when(booking.getStatus()).thenReturn("CONFIRMED");
        when(bookings.findByIdForUpdate(8L)).thenReturn(Optional.of(booking));
        when(bookings.findById(8L)).thenReturn(Optional.of(booking));
        Room classroom = mock(Room.class);
        when(classroom.getType()).thenReturn("THEORY");
        when(rooms.findById(2L)).thenReturn(Optional.of(classroom));
        when(sessions.findByBookingId(8L)).thenReturn(Optional.empty());
        when(sessions.saveAndFlush(any(ClassSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jdbc.queryForObject(contains("FROM class_session_calendar c"), eq(String.class), isNull()))
                .thenReturn("SCHEDULED");

        var response = service.create(new ClassSessionRequest(8L, " IT001 ", " Algorithms ", true));

        assertEquals("IT001", response.courseCode());
        assertEquals("Algorithms", response.title());
        assertEquals("SCHEDULED", response.calendarStatus());
        assertEquals(12L, response.teacherId());
    }

    @Test void mapsRowsToResponsesAndFiltersInactiveBookings() {
        ClassSession pending = session(1L);
        ClassSession cancelledAbsent = session(2L);
        ClassSession cancelledScheduled = session(3L);
        ClassSession withoutCalendarRow = session(4L);
        when(pending.getBookingId()).thenReturn(8L);
        when(pending.getCourseCode()).thenReturn("IT001");
        when(pending.getTitle()).thenReturn("Algorithms");
        when(pending.getRoomId()).thenReturn(2L);
        when(cancelledAbsent.getBookingId()).thenReturn(8L);
        when(cancelledAbsent.getCourseCode()).thenReturn("IT001");
        when(cancelledAbsent.getTitle()).thenReturn("Algorithms");
        when(cancelledAbsent.getRoomId()).thenReturn(2L);
        when(sessions.findAllByOrderByStartTimeAsc())
                .thenReturn(List.of(pending, cancelledAbsent, cancelledScheduled, withoutCalendarRow));
        stubResponseRows(
                new SessionRow(1L, 11L, "PENDING", "SCHEDULED"),
                new SessionRow(2L, 12L, "CANCELLED", "ABSENT"),
                new SessionRow(3L, 13L, "CANCELLED", "SCHEDULED"));

        var active = service.list();
        assertEquals(List.of(1L, 2L), active.stream().map(response -> response.id()).toList());
        assertEquals(11L, active.getFirst().teacherId());

        when(sessions.findForStudent(9L)).thenReturn(List.of(cancelledScheduled));
        assertEquals("SCHEDULED", service.listForStudent(9L, null, null).getFirst().calendarStatus());
    }

    @Test void readsAndDecidesAbsenceForExistingSession() {
        ClassSession existing = session(5L);
        when(existing.getBookingId()).thenReturn(8L);
        when(sessions.findById(5L)).thenReturn(Optional.of(existing));
        when(jdbc.queryForObject(contains("FROM class_session_calendar c"), eq(String.class), eq(5L)))
                .thenReturn("ABSENCE_PENDING");
        when(bookings.findById(8L)).thenReturn(Optional.empty());
        assertEquals("ABSENCE_PENDING", service.getById(5L).calendarStatus());

        when(jdbc.query(contains("FROM absence_requests"), org.mockito.ArgumentMatchers.<RowMapper<Long>>any(), eq(5L)))
                .thenReturn(List.of(90L));
        when(jdbc.queryForObject(contains("review_teacher_absence"), eq(Long.class), eq(90L), eq(2L), eq(false)))
                .thenReturn(90L);
        assertEquals("ABSENCE_PENDING", service.decideAbsence(5L, 2L, false).calendarStatus());
    }
}
