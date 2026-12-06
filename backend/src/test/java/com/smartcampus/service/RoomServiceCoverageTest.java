package com.smartcampus.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.entity.Booking;
import com.smartcampus.entity.Room;
import com.smartcampus.exception.ResourceNotFoundException;
import com.smartcampus.repository.BookingRepository;
import com.smartcampus.repository.RoomRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class RoomServiceCoverageTest {
    private final RoomRepository rooms = mock(RoomRepository.class);
    private final BookingRepository bookings = mock(BookingRepository.class);
    private JdbcTemplate jdbc;
    private RoomService service;

    @BeforeEach
    void setUp() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:rooms-" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE room_capacity (room_id BIGINT PRIMARY KEY, installed_seats INT, usable_seats INT)");
        service = new RoomService(rooms, bookings, jdbc);
    }

    private Room room(long id, String status) {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(id);
        when(room.getCode()).thenReturn("R" + id);
        when(room.getName()).thenReturn("Room " + id);
        when(room.getLocation()).thenReturn("Block A");
        when(room.getStatus()).thenReturn(status);
        when(room.getType()).thenReturn("CLASSROOM");
        return room;
    }

    @Test
    void listsRoomsWithCapacityAndDefaultsMissingCapacityToZero() {
        jdbc.update("INSERT INTO room_capacity VALUES (1, 30, 28)");
        Room first = room(1, "ACTIVE");
        Room second = room(2, "INACTIVE");
        when(rooms.findAll()).thenReturn(List.of(first, second));

        var result = service.getRooms();

        assertEquals(2, result.size());
        assertEquals(30, result.get(0).capacity());
        assertEquals(0, result.get(1).capacity());
    }

    @Test
    void readsSingleRoomAndCapacityAndRejectsUnknownRoom() {
        jdbc.update("INSERT INTO room_capacity VALUES (1, 30, 28)");
        Room found = room(1, "ACTIVE");
        when(rooms.findById(1L)).thenReturn(Optional.of(found));

        assertEquals(30, service.getRoomById(1L).capacity());
        var capacity = service.getCapacity(1L);
        assertEquals(1L, capacity.roomId());
        assertEquals(30, capacity.installedSeats());
        assertEquals(28, capacity.usableSeats());
        assertThrows(ResourceNotFoundException.class, () -> service.getRoomById(99L));
        assertThrows(ResourceNotFoundException.class, () -> service.getCapacity(99L));
    }

    @Test
    void scheduleUsesCampusDayBoundsAndMapsBookings() {
        Room found = room(1, "ACTIVE");
        when(rooms.findById(1L)).thenReturn(Optional.of(found));
        var start = OffsetDateTime.of(2026, 12, 6, 9, 0, 0, 0, ZoneOffset.ofHours(7));
        Booking booking = Booking.createConfirmed(7L, 1L, start, start.plusHours(1));
        when(bookings.findOverlappingBookings(eq(1L), any(), any())).thenReturn(List.of(booking));

        var result = service.getSchedule(1L, LocalDate.of(2026, 12, 6));

        assertEquals(1, result.size());
        assertEquals(start, result.getFirst().startTime());
        assertEquals("CONFIRMED", result.getFirst().status());
        verify(bookings).findOverlappingBookings(1L,
                OffsetDateTime.of(2026, 12, 6, 0, 0, 0, 0, ZoneOffset.ofHours(7)),
                OffsetDateTime.of(2026, 12, 7, 0, 0, 0, 0, ZoneOffset.ofHours(7)));
        assertThrows(ResourceNotFoundException.class, () -> service.getSchedule(99L, LocalDate.of(2026, 12, 6)));
    }

    @Test
    void availableRoomsExcludeBusyAndInactiveRooms() {
        jdbc.update("INSERT INTO room_capacity VALUES (3, 12, 10)");
        Room busy = room(1, "ACTIVE");
        Room inactive = room(2, "inactive");
        Room available = room(3, "active");
        when(rooms.findAll()).thenReturn(List.of(busy, inactive, available));
        var start = OffsetDateTime.of(2026, 12, 6, 9, 0, 0, 0, ZoneOffset.ofHours(7));
        when(bookings.findActiveOverlapping(any(), any()))
                .thenReturn(List.of(Booking.createConfirmed(7L, 1L, start, start.plusHours(1))));

        var result = service.getAvailableRooms(LocalDate.of(2026, 12, 6), LocalTime.of(9, 0), LocalTime.of(10, 0));

        assertEquals(1, result.size());
        assertEquals(3L, result.getFirst().id());
        assertEquals(12, result.getFirst().capacity());
        verify(bookings).findActiveOverlapping(start, start.plusHours(1));
    }
}
