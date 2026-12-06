package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.service.QrAttendanceService;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class QrAttendanceControllerCoverageTest {
    private final QrAttendanceService service = mock(QrAttendanceService.class);
    private final QrAttendanceController controller = new QrAttendanceController(service);

    @Test
    void generateAndCheckInUseAuthenticatedUser() {
        var qr = new QrAttendanceController.QrResponse(2L, "token", "123456", OffsetDateTime.now().plusMinutes(5));
        var request = new QrAttendanceController.CheckInRequest("123456", "MANUAL", 2L);
        var attendance = new QrAttendanceController.AttendanceResponse(3L, 2L, 9L, null, null,
                "PRESENT", OffsetDateTime.now(), "Student");
        when(service.generate(2L, 7L)).thenReturn(qr);
        when(service.checkIn(request, 9L)).thenReturn(attendance);

        assertEquals(qr, controller.generate(2L, 7L));
        assertEquals(attendance, controller.checkIn(request, 9L));
    }

    @Test
    void readAndCorrectionEndpointsForwardIdsAndUser() {
        var attendance = new QrAttendanceController.AttendanceResponse(3L, 2L, 9L, null, null,
                "PRESENT", OffsetDateTime.now(), "Student");
        var correction = new QrAttendanceController.CorrectionRequest("ABSENT", "Correction");
        when(service.list(2L, 7L)).thenReturn(List.of(attendance));
        when(service.checkedInSessions(9L)).thenReturn(List.of(2L));
        when(service.myAttendance(9L)).thenReturn(List.of(attendance));
        when(service.correct(3L, correction, 7L)).thenReturn(attendance);

        assertEquals(List.of(attendance), controller.list(2L, 7L));
        assertEquals(List.of(2L), controller.checkedInSessions(9L));
        assertEquals(List.of(attendance), controller.myAttendance(9L));
        assertEquals(attendance, controller.correct(3L, correction, 7L));
    }

    @Test
    void finalizeReturnsCountAndCancelUsesAuthenticatedUser() {
        when(service.finalizeAttendance(2L, 7L)).thenReturn(4);
        var result = controller.finalizeAttendance(2L, 7L);
        assertEquals(2L, result.classSessionId());
        assertEquals(4, result.markedAbsent());
        controller.cancel(3L, 9L);
        verify(service).cancel(3L, 9L);
    }
}
