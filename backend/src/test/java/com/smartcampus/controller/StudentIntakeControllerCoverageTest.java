package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.auth.AccessService;
import com.smartcampus.service.StudentIntakeCsvService;
import com.smartcampus.service.StudentIntakeService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class StudentIntakeControllerCoverageTest {
    private final StudentIntakeService service = mock(StudentIntakeService.class);
    private final StudentIntakeCsvService csv = mock(StudentIntakeCsvService.class);
    private final AccessService access = mock(AccessService.class);
    private final StudentIntakeController controller = new StudentIntakeController(service, csv, access);

    @Test
    void listAndRetryRequireAdminBeforeAccessingStudentData() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(access).requireRole(7L, "ADMIN");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.list(7L)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.retry(1L, 7L)).getStatusCode());
        verifyNoInteractions(service);

        when(service.list()).thenReturn(List.of());
        assertEquals(List.of(), controller.list(9L));
        controller.retry(1L, 9L);
        verify(access, times(2)).requireRole(9L, "ADMIN");
        verify(service).retry(1L, 9L);
    }
}
