package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.UUID;
import java.util.List;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;

class NotificationControllerCoverageTest {
    @Test
    void listReturnsOnlyCurrentUsersNotificationsWithWorkflowTargets() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:notifications-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE notifications (notification_id BIGINT, user_id BIGINT, title VARCHAR(100), message VARCHAR(200), notification_type VARCHAR(30), related_booking_id BIGINT, related_incident_id BIGINT, is_read BOOLEAN, created_at TIMESTAMP WITH TIME ZONE)");
        jdbc.update("INSERT INTO notifications VALUES (1, 7, 'Absence', 'Review request', 'ABSENCE', 10, NULL, FALSE, CURRENT_TIMESTAMP)");
        jdbc.update("INSERT INTO notifications VALUES (2, 7, 'Incident', 'New report', 'INCIDENT', NULL, 20, TRUE, CURRENT_TIMESTAMP)");
        jdbc.update("INSERT INTO notifications VALUES (3, 8, 'Private', 'Other user', 'BOOKING', NULL, NULL, FALSE, CURRENT_TIMESTAMP)");

        var controller = new NotificationController(jdbc);
        var notifications = controller.list(7L);

        assertEquals(2, notifications.size());
        assertTrue(notifications.stream().allMatch(n -> n.id() != 3L));
        assertEquals("absences", notifications.stream().filter(n -> n.id() == 1L).findFirst().orElseThrow().targetTab());
        assertEquals("incidents", notifications.stream().filter(n -> n.id() == 2L).findFirst().orElseThrow().targetTab());
        assertEquals(1, controller.markAllRead(7L).updatedCount());
        assertEquals(0, controller.markAllRead(7L).updatedCount());
    }

    @Test
    void markingAnotherUsersNotificationReturnsNotFound() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var controller = new NotificationController(jdbc);
        var error = assertThrows(ResponseStatusException.class, () -> controller.markRead(3L, 7L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(jdbc).query(contains("notification_id=? AND user_id=?"), any(org.springframework.jdbc.core.RowMapper.class), eq(3L), eq(7L));
    }

    @Test
    void markingOwnedNotificationReturnsUpdatedRecord() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var updated = new NotificationController.Notification(1L, "Absence", "Review request", "ABSENCE",
                10L, null, true, OffsetDateTime.now(), "absences");
        doReturn(List.of(updated)).when(jdbc).query(contains("notification_id=? AND user_id=?"),
                any(org.springframework.jdbc.core.RowMapper.class), eq(1L), eq(7L));

        assertEquals(updated, new NotificationController(jdbc).markRead(1L, 7L));
    }
}
