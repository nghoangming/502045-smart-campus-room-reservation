package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.auth.AccessService;
import com.smartcampus.dto.SeatReservationRequest;
import com.smartcampus.dto.SeatReservationResponse;
import com.smartcampus.service.SeatReservationService;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SeatReservationControllerCoverageTest {
    private final SeatReservationService service = mock(SeatReservationService.class);
    private final AccessService access = mock(AccessService.class);
    private final SeatReservationController controller = new SeatReservationController(service, access);

    @Test
    void creationAndHoldRequireStudentRole() {
        var request = new SeatReservationRequest(2L, 3L);
        controller.create(request, 7L);
        controller.hold(request, 7L);
        controller.confirm(4L, 7L);
        verify(access, times(3)).requireRole(7L, "STUDENT");
        verify(service).create(request, 7L);
        verify(service).hold(request, 7L);
        verify(service).confirm(4L, 7L);
    }

    @Test
    void nonStudentCannotCreateASeatReservation() {
        var request = new SeatReservationRequest(2L, 3L);
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(access).requireRole(7L, "STUDENT");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.create(request, 7L)).getStatusCode());
        verifyNoInteractions(service);
    }

    @Test
    void detailChecksOwnerBeforeReturningReservation() {
        var reservation = new SeatReservationResponse(4L, 2L, 3L, 8L, 1L, "CONFIRMED", OffsetDateTime.now());
        when(service.getById(4L)).thenReturn(reservation);
        assertEquals(reservation, controller.getById(4L, 7L));
        verify(access).requireOwnerOrAdmin(7L, 8L);
    }

    @Test
    void userQueriesAndCancellationUseAuthenticatedIdentity() {
        controller.listSeats(2L);
        controller.mine(7L);
        controller.myHolds(7L);
        controller.cancel(4L, 7L);
        verify(service).listSeats(2L);
        verify(service).forUser(7L);
        verify(service).holdsForUser(7L);
        verify(service).cancel(4L, 7L);
    }
}
