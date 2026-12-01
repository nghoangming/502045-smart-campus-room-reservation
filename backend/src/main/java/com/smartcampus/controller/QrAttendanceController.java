package com.smartcampus.controller;

import com.smartcampus.service.QrAttendanceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class QrAttendanceController {
    private final QrAttendanceService service;
    public QrAttendanceController(QrAttendanceService service) { this.service = service; }

    public record QrResponse(Long classSessionId, String token, String manualCode, OffsetDateTime expiresAt) { }
    public record CheckInRequest(@NotBlank String code, @NotBlank String method, Long classSessionId) { }
    public record CorrectionRequest(@NotBlank String status, @NotBlank String reason) { }
    public record FinalizeResponse(Long classSessionId, int markedAbsent) { }
    public record AttendanceResponse(Long id, Long classSessionId, Long userId, Long seatId,
                                     Integer seatNumber, String status, OffsetDateTime checkedInAt, String studentName) { }

    @PostMapping("/class-sessions/{id}/qr")
    public QrResponse generate(@PathVariable Long id,
            @RequestAttribute("authenticatedUserId") Long userId) {
        return service.generate(id, userId);
    }

    @PostMapping("/attendance/check-in")
    @ResponseStatus(HttpStatus.CREATED)
    public AttendanceResponse checkIn(@Valid @RequestBody CheckInRequest request,
            @RequestAttribute("authenticatedUserId") Long userId) {
        return service.checkIn(request, userId);
    }

    @GetMapping("/attendance")
    public List<AttendanceResponse> list(@RequestParam Long classSessionId,
            @RequestAttribute("authenticatedUserId") Long userId) {
        return service.list(classSessionId, userId);
    }

    @GetMapping("/attendance/mine")
    public List<Long> checkedInSessions(
            @RequestAttribute("authenticatedUserId") Long userId) {
        return service.checkedInSessions(userId);
    }

    @GetMapping("/attendance/mine/details")
    public List<AttendanceResponse> myAttendance(
            @RequestAttribute("authenticatedUserId") Long userId) {
        return service.myAttendance(userId);
    }

    @PatchMapping("/attendance/{id}/status")
    public AttendanceResponse correct(@PathVariable Long id,
            @Valid @RequestBody CorrectionRequest request,
            @RequestAttribute("authenticatedUserId") Long userId) {
        return service.correct(id, request, userId);
    }

    @PostMapping("/class-sessions/{id}/attendance/finalize")
    public FinalizeResponse finalizeAttendance(@PathVariable Long id,
            @RequestAttribute("authenticatedUserId") Long userId) {
        return new FinalizeResponse(id, service.finalizeAttendance(id, userId));
    }

    @DeleteMapping("/attendance/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long id,
            @RequestAttribute("authenticatedUserId") Long userId) {
        service.cancel(id, userId);
    }
}
