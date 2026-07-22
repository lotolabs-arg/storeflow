package com.storeflow.controller;

import com.storeflow.dto.AuthResponse;
import com.storeflow.dto.LoginRequest;
import com.storeflow.dto.LoginSelectRequest;
import com.storeflow.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for the Owner/Employee password login flow. SUPER_ADMIN does
 * not use these — it authenticates via Google OAuth2, handled by
 * {@code OAuth2LoginSuccessHandler}.
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Attempts a login with email/password.
     *
     * @param request the submitted credentials
     * @return {@code 200 OK} with either an issued token or a list of accounts to disambiguate
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        log.info("[INFO] [START] POST /api/auth/login - email={}", request.email());
        AuthResponse response = authService.login(request);
        log.info("[INFO] [END] POST /api/auth/login - email={}, requiresSelection={}", request.email(), response.requiresSelection());
        return ResponseEntity.ok(response);
    }

    /**
     * Confirms which account to use after {@code /login} returned a
     * selection-required response.
     *
     * @param request the credentials plus the chosen account id
     * @return {@code 200 OK} with the issued token for the chosen account
     */
    @PostMapping("/login/select")
    public ResponseEntity<AuthResponse> loginSelect(@Valid @RequestBody LoginSelectRequest request) {
        log.info("[INFO] [START] POST /api/auth/login/select - email={}, accountId={}", request.email(), request.accountId());
        AuthResponse response = authService.loginSelect(request);
        log.info("[INFO] [END] POST /api/auth/login/select - email={}, accountId={}", request.email(), request.accountId());
        return ResponseEntity.ok(response);
    }
}
