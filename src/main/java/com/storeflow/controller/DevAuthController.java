package com.storeflow.controller;

import com.storeflow.dto.AuthResponse;
import com.storeflow.security.JwtService;
import com.storeflow.security.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

/**
 * Dev/test-only shortcut to obtain a SUPER_ADMIN session without going
 * through the real Google OAuth2 flow, which cannot be automated from a
 * Postman/Newman integration test run.
 * <p>
 * <strong>Security note:</strong> this endpoint issues a fully-privileged
 * SUPER_ADMIN token with no credential check beyond "the {@code dev} Spring
 * profile is active". It exists solely to make the Postman integration
 * suite runnable end to end. It is gated by {@code @Profile("dev")}, and
 * {@code application.yml} defaults {@code spring.profiles.active} to
 * {@code dev} when {@code SPRING_PROFILES_ACTIVE} is unset — so any real
 * deployment MUST explicitly set {@code SPRING_PROFILES_ACTIVE=prod} (or
 * remove this class before shipping) or this becomes an open SUPER_ADMIN
 * backdoor. See the "Testing" section of {@code README.md}.
 */
@Slf4j
@RestController
@RequestMapping("/api/auth/dev")
@Profile("dev")
public class DevAuthController {

    private final JwtService jwtService;
    private final List<String> superAdminEmails;

    /**
     * Builds the controller.
     *
     * @param jwtService          issues the JWT for the resolved SUPER_ADMIN email
     * @param superAdminEmailsCsv comma-separated allow-list, from {@code SUPER_ADMIN_EMAILS};
     *                            the first entry is the identity this endpoint always issues as
     */
    public DevAuthController(JwtService jwtService, @Value("${storeflow.super-admin.allowed-emails}") String superAdminEmailsCsv) {
        this.jwtService = jwtService;
        this.superAdminEmails = Arrays.stream(superAdminEmailsCsv.split(","))
                .map(String::trim)
                .filter(email -> !email.isBlank())
                .toList();
    }

    /**
     * Issues a SUPER_ADMIN JWT for the first email configured in
     * {@code SUPER_ADMIN_EMAILS}, bypassing Google OAuth2 entirely. Only
     * reachable when the {@code dev} profile is active.
     *
     * @return {@code 200 OK} with the issued token, in the same shape as {@code /api/auth/login}
     * @throws IllegalStateException if {@code SUPER_ADMIN_EMAILS} is empty
     */
    @PostMapping("/super-admin-token")
    public ResponseEntity<AuthResponse> issueSuperAdminToken() {
        if (superAdminEmails.isEmpty()) {
            log.error("[ERROR] [FAIL] issueSuperAdminToken - SUPER_ADMIN_EMAILS is not configured");
            throw new IllegalStateException("SUPER_ADMIN_EMAILS must be configured to use the dev token endpoint");
        }
        String email = superAdminEmails.get(0);
        log.warn("[WARN] [DEV_BACKDOOR] issueSuperAdminToken - issuing SUPER_ADMIN token for email={} with no credential check", email);

        JwtService.IssuedToken issued = jwtService.issue(Role.SUPER_ADMIN, null, null, null, email);
        AuthResponse body = AuthResponse.issued(issued.token(), Role.SUPER_ADMIN.name(), null, null, null, null, issued.expiresAt());

        log.info("[INFO] [END] issueSuperAdminToken - email={}, expiresAt={}", email, issued.expiresAt());
        return ResponseEntity.ok(body);
    }
}
