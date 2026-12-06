package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.auth.AccessService;
import com.smartcampus.dto.RoomResponse;
import com.smartcampus.dto.RoomWriteRequest;
import com.smartcampus.service.RoomService;
import com.smartcampus.service.RoomWriteService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class RoomControllerCoverageTest {
    private final RoomService rooms = mock(RoomService.class);
    private final RoomWriteService writes = mock(RoomWriteService.class);
    private final AccessService access = mock(AccessService.class);
    private final RoomController controller = new RoomController(rooms, writes, access);
    private final RoomResponse room = new RoomResponse(1L, "A1", "Room A1", "A", "ACTIVE", "CLASSROOM", 20);

    @Test
    void viewRequiresOneOfTheRoomPermissions() {
        var forbidden = assertThrows(ResponseStatusException.class, () -> controller.getRooms(5L));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verifyNoInteractions(rooms);

        when(access.hasPermission(5L, "TEACHER", "VIEW_ROOMS")).thenReturn(true);
        when(rooms.getRooms()).thenReturn(List.of(room));
        assertEquals(List.of(room), controller.getRooms(5L));
        verify(rooms).getRooms();
    }

    @Test
    void readEndpointsPassArgumentsToService() {
        when(access.hasPermission(5L, "STUDENT", "VIEW_ROOMS")).thenReturn(true);
        when(rooms.getRoomById(1L)).thenReturn(room);
        when(rooms.getCapacity(1L)).thenReturn(new RoomService.CapacityResponse(1L, 20, 18));
        var date = LocalDate.of(2026, 12, 6);
        when(rooms.getSchedule(1L, date)).thenReturn(List.of());

        assertEquals(room, controller.getRoomById(1L, 5L));
        assertEquals(18, controller.getCapacity(1L, 5L).usableSeats());
        assertEquals(List.of(), controller.getSchedule(1L, date, 5L));
    }

    @Test
    void availabilityRejectsZeroOrNegativeDuration() {
        var date = LocalDate.of(2026, 12, 6);
        assertThrows(IllegalArgumentException.class,
                () -> controller.getAvailableRooms(date, LocalTime.NOON, LocalTime.NOON));
        assertThrows(IllegalArgumentException.class,
                () -> controller.getAvailableRooms(date, LocalTime.NOON, LocalTime.of(11, 0)));
        verifyNoInteractions(rooms);

        when(rooms.getAvailableRooms(date, LocalTime.of(9, 0), LocalTime.of(10, 0)))
                .thenReturn(List.of(room));
        assertEquals(List.of(room), controller.getAvailableRooms(date, LocalTime.of(9, 0), LocalTime.of(10, 0)));
    }

    @Test
    void writeEndpointsForwardAuthenticatedUser() {
        RoomWriteRequest request = mock(RoomWriteRequest.class);
        when(writes.create(request, 5L)).thenReturn(room);
        when(writes.update(1L, request, 5L)).thenReturn(room);

        assertEquals(room, controller.create(request, 5L));
        assertEquals(room, controller.update(1L, request, 5L));
        controller.delete(1L, 5L);
        verify(writes).delete(1L, 5L);
    }
}
