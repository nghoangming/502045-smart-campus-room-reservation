package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.service.UserInvitationService;
import com.smartcampus.service.UserInvitationService.ActivateRequest;
import com.smartcampus.service.UserInvitationService.InviteRequest;
import com.smartcampus.service.UserInvitationService.InviteResponse;
import org.junit.jupiter.api.Test;

class UserInvitationControllerCoverageTest {
    private final UserInvitationService service = mock(UserInvitationService.class);
    private final UserInvitationController controller = new UserInvitationController(service);

    @Test
    void invitationPassesAuthenticatedAdminAndReturnsCreatedAccount() {
        var request = new InviteRequest("SA1234567", "Student", "student@example.com", "STUDENT", "IT");
        var response = new InviteResponse(10L, "student@example.com", "STUDENT", "IT");
        when(service.invite(request, 9L)).thenReturn(response);
        assertEquals(response, controller.invite(request, 9L));
        verify(service).invite(request, 9L);
    }

    @Test
    void activationPassesTokenAndChosenPassword() {
        var request = new ActivateRequest("activation-token", "new-password");
        controller.activate(request);
        verify(service).activate(request);
    }
}
