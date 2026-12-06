package com.smartcampus.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.service.AccountRecoveryService;
import com.smartcampus.service.AccountRecoveryService.EmailChange;
import com.smartcampus.service.AccountRecoveryService.RecoveryRequest;
import com.smartcampus.service.AccountRecoveryService.ResetRequest;
import com.smartcampus.service.AccountRecoveryService.TokenRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class AccountRecoveryControllerCoverageTest {
    private final AccountRecoveryService service = mock(AccountRecoveryService.class);
    private final AccountRecoveryController controller = new AccountRecoveryController(service);

    @Test
    void personalEmailChangeUsesAuthenticatedIdentity() {
        var request = new EmailChange("new@example.com", "current-password");
        controller.requestEmailChange(7L, request);
        verify(service).requestEmailChange(7L, request);
    }

    @Test
    void recoveryEndpointsForwardTokensAndResetRequest() {
        var verification = new TokenRequest("verify-token");
        var recovery = new RecoveryRequest("personal@example.com");
        var reset = new ResetRequest("reset-token", "new-password");
        controller.verifyEmail(verification);
        controller.forgotPassword(recovery);
        controller.resetPassword(reset);
        verify(service).verifyEmailChange(verification);
        verify(service).requestReset(recovery);
        verify(service).resetPassword(reset);
    }

    @Test
    void serviceValidationErrorReachesCaller() {
        var request = new ResetRequest("expired-token", "new-password");
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST)).when(service).resetPassword(request);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.resetPassword(request)).getStatusCode());
    }
}
