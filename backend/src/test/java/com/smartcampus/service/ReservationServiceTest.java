package com.smartcampus.service;

import com.smartcampus.dto.ReservationRequest;
import com.smartcampus.entity.Booking;
import com.smartcampus.entity.ClassSession;
import com.smartcampus.entity.Room;
import com.smartcampus.exception.ReservationConflictException;
import com.smartcampus.exception.ResourceNotFoundException;
import com.smartcampus.repository.BookingRepository;
import com.smartcampus.repository.ClassSessionRepository;
import com.smartcampus.repository.RoomRepository;
import com.smartcampus.repository.SeatReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private ClassSessionRepository classSessionRepository;

    @Mock
    private SeatReservationRepository seatReservationRepository;
    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private Room room;

    private ReservationService reservationService;
    private ReservationRequest request;

    @BeforeEach
    void setUp() {
        reservationService = new ReservationService(bookingRepository, roomRepository,
                classSessionRepository, seatReservationRepository, jdbc);
        request = new ReservationRequest(
                10L,
                null,
                OffsetDateTime.now().plusDays(2),
                OffsetDateTime.now().plusDays(2).plusHours(2),
                null);

    }

    private void roomWithoutConflicts() {
        when(roomRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(room));
        when(room.getStatus()).thenReturn("ACTIVE");
        when(room.getType()).thenReturn("LAB");
        when(bookingRepository.findOverlappingBookings(any(), any(), any()))
                .thenReturn(List.of());
    }

    @Test
    void createTranslatesPostgresExclusionViolationToReservationConflict() {
        roomWithoutConflicts();
        SQLException databaseError = new SQLException(
                "conflicts with existing key", "23P01");
        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("insert failed", databaseError));

        assertThrows(ReservationConflictException.class,
                () -> reservationService.create(request, "CLASSROOM", 1L));
    }

    @Test
    void createDoesNotMislabelOtherIntegrityViolationsAsReservationConflicts() {
        roomWithoutConflicts();
        DataIntegrityViolationException integrityError = new DataIntegrityViolationException(
                "foreign key failed", new SQLException("missing user", "23503"));
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenThrow(integrityError);

        DataIntegrityViolationException thrown = assertThrows(
                DataIntegrityViolationException.class,
                () -> reservationService.create(request, "CLASSROOM", 1L));

        assertSame(integrityError, thrown);
    }

    @Test
    void rejectsInactiveRoom() {
        when(roomRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(room));
        when(room.getStatus()).thenReturn("MAINTENANCE");
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.create(request, "CLASSROOM", 1L));
    }

    @Test
    void rejectsWrongRoomType() {
        when(roomRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(room));
        when(room.getStatus()).thenReturn("ACTIVE");
        when(room.getType()).thenReturn("SELF_STUDY");
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.create(request, "CLASSROOM", 1L));
    }

    @Test
    void cancellationUsesDatabaseLifecycleFunction() {
        Booking booking = org.mockito.Mockito.mock(Booking.class);
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        when(booking.getRoomId()).thenReturn(10L);
        when(roomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(room.getType()).thenReturn("LAB");
        when(booking.getStatus()).thenReturn("CONFIRMED");
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            reservationService.cancel(10L, "CLASSROOM", 7L);
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
        verify(jdbc).queryForObject("SELECT set_config('app.user_id', ?, true)", String.class, "7");
        verify(jdbc).queryForObject("SELECT set_config('app.role', ?, true)", String.class, "TEACHER");
        verify(jdbc).queryForObject(org.mockito.ArgumentMatchers.contains("cancel_booking"),
                org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.RowMapper<com.smartcampus.dto.ReservationResponse>>any(),
                org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.isNull());
    }

    @Test
    void cannotApproveBookingAfterStartTime() {
        Booking booking = org.mockito.Mockito.mock(Booking.class);
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        when(booking.getRoomId()).thenReturn(10L);
        when(roomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(room.getType()).thenReturn("LAB");
        when(booking.getStatus()).thenReturn("PENDING");
        when(booking.getStartTime()).thenReturn(OffsetDateTime.now().minusMinutes(1));

        assertThrows(IllegalArgumentException.class,
                () -> reservationService.decide(10L, "CLASSROOM", true, 1L));
        org.mockito.Mockito.verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsInvalidOrPastReservationTimesBeforeLookingUpRoom() {
        var sameTime = new ReservationRequest(10L, null, request.startTime(), request.startTime(), null);
        var past = new ReservationRequest(10L, null, OffsetDateTime.now().minusHours(2),
                OffsetDateTime.now().minusHours(1), null);
        assertThrows(IllegalArgumentException.class, () -> reservationService.create(sameTime, "STUDY", 1L));
        assertThrows(IllegalArgumentException.class, () -> reservationService.create(past, "STUDY", 1L));
        org.mockito.Mockito.verifyNoInteractions(roomRepository);
    }

    @Test
    void rejectsMissingRoomAndOverlappingBooking() {
        assertThrows(ResourceNotFoundException.class, () -> reservationService.create(request, "CLASSROOM", 1L));
        when(roomRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(room));
        when(room.getStatus()).thenReturn("ACTIVE");
        when(room.getType()).thenReturn("LAB");
        when(bookingRepository.findOverlappingBookings(any(), any(), any()))
                .thenReturn(List.of(org.mockito.Mockito.mock(Booking.class)));
        assertThrows(ReservationConflictException.class,
                () -> reservationService.create(request, "CLASSROOM", 1L));
        org.mockito.Mockito.verify(bookingRepository, org.mockito.Mockito.never()).saveAndFlush(any());
    }

    @Test
    void listFiltersByRoomCategoryAndCaseInsensitiveStatus() {
        when(roomRepository.findAll()).thenReturn(List.of(room));
        when(room.getType()).thenReturn("SELF_STUDY");
        when(room.getId()).thenReturn(10L);
        Booking pending = org.mockito.Mockito.mock(Booking.class);
        Booking confirmed = org.mockito.Mockito.mock(Booking.class);
        when(pending.getStatus()).thenReturn("PENDING");
        when(confirmed.getStatus()).thenReturn("CONFIRMED");
        when(bookingRepository.findByRoomIdInOrderByCreatedAtDesc(List.of(10L)))
                .thenReturn(List.of(pending, confirmed));

        var result = reservationService.list("confirmed", "STUDY");

        assertEquals(1, result.size());
        assertEquals("CONFIRMED", result.getFirst().status());
    }

    @Test
    void cannotCancelOrReviewInactiveReservation() {
        Booking booking = org.mockito.Mockito.mock(Booking.class);
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        when(booking.getRoomId()).thenReturn(10L);
        when(roomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(room.getType()).thenReturn("LAB");
        when(booking.getStatus()).thenReturn("REJECTED");
        assertThrows(IllegalArgumentException.class, () -> reservationService.cancel(10L, "CLASSROOM", 1L));
        assertThrows(IllegalArgumentException.class, () -> reservationService.decide(10L, "CLASSROOM", false, 1L));
        org.mockito.Mockito.verifyNoInteractions(jdbc);
    }

    @Test
    void studyReservationIsConfirmedImmediately() {
        when(roomRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(room));
        when(room.getStatus()).thenReturn("ACTIVE");
        when(room.getType()).thenReturn("SELF_STUDY");
        when(bookingRepository.findOverlappingBookings(any(), any(), any())).thenReturn(List.of());
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(call -> call.getArgument(0));

        var created = reservationService.create(request, "STUDY", 1L);

        assertEquals("CONFIRMED", created.status());
        assertEquals(1L, created.userId());
        assertEquals(10L, created.roomId());
    }

    @Test
    void detailHidesReservationWhenRoomCategoryDoesNotMatch() {
        Booking booking = org.mockito.Mockito.mock(Booking.class);
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        when(booking.getRoomId()).thenReturn(10L);
        when(roomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(room.getType()).thenReturn("SELF_STUDY");

        assertThrows(ResourceNotFoundException.class, () -> reservationService.getById(10L, "CLASSROOM"));
    }

    @Test
    void listReturnsEmptyWhenNoRoomsMatchCategory() {
        when(roomRepository.findAll()).thenReturn(List.of(room));
        when(room.getType()).thenReturn("SELF_STUDY");
        assertEquals(List.of(), reservationService.list(null, "CLASSROOM"));
        org.mockito.Mockito.verifyNoInteractions(bookingRepository);
    }

    @Test
    void pendingReservationCanBeRejectedWithoutFutureStartCheck() {
        Booking booking = org.mockito.Mockito.mock(Booking.class);
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        when(booking.getRoomId()).thenReturn(10L);
        when(roomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(room.getType()).thenReturn("LAB");
        when(booking.getStatus()).thenReturn("PENDING");

        reservationService.decide(10L, "CLASSROOM", false, 9L);

        verify(jdbc).queryForObject(org.mockito.ArgumentMatchers.contains("review_booking"),
                org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.RowMapper<com.smartcampus.dto.ReservationResponse>>any(),
                org.mockito.ArgumentMatchers.eq(10L), org.mockito.ArgumentMatchers.eq(9L),
                org.mockito.ArgumentMatchers.eq(false), org.mockito.ArgumentMatchers.isNull());
        org.mockito.Mockito.verify(booking, org.mockito.Mockito.never()).getStartTime();
    }
}
