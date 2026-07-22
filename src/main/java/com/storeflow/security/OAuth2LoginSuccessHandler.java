package com.storeflow.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Completes the SUPER_ADMIN login flow. Once Google OAuth2 authentication
 * succeeds, this handler verifies the authenticated email is on the configured
 * allow-list, issues StoreFlow's own JWT — the same token format used by
 * Owner and Employee — and redirects the browser back into the React
 * frontend with the token in the URL <strong>fragment</strong> (after the
 * {@code #}), never a query parameter: fragments are never sent to the
 * server on subsequent requests and are not recorded in server access logs,
 * unlike query strings.
 * <p>
 * The frontend's {@code /auth/callback} route is expected to read
 * {@code window.location.hash}, persist the token, and immediately strip it
 * from the URL via {@code history.replaceState} so it never lingers in
 * browser history either.
 */
@Slf4j
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final JwtService jwtService;
    private final Set<String> superAdminEmails;
    private final String frontendUrl;

    /**
     * Builds the handler.
     *
     * @param jwtService          issues the JWT once the Google email is verified
     * @param superAdminEmailsCsv comma-separated allow-list, from {@code SUPER_ADMIN_EMAILS}
     * @param frontendUrl         base URL of the React app, from {@code storeflow.frontend.url}
     */
    public OAuth2LoginSuccessHandler(
            JwtService jwtService,
            @Value("${storeflow.super-admin.allowed-emails}") String superAdminEmailsCsv,
            @Value("${storeflow.frontend.url}") String frontendUrl
    ) {
        this.jwtService = jwtService;
        this.superAdminEmails = Arrays.stream(superAdminEmailsCsv.split(","))
                .map(String::trim)
                .filter(email -> !email.isBlank())
                .collect(Collectors.toUnmodifiableSet());
        this.frontendUrl = frontendUrl;
    }

    /**
     * Redirects to {@code /auth/callback#error=not_authorized} if the Google
     * account's email is not on the allow-list; otherwise issues a JWT and
     * redirects to {@code /auth/callback#token=...&expiresAt=...} so the SPA
     * can pick it up client-side.
     *
     * @param request        the original HTTP request
     * @param response       the HTTP response to redirect
     * @param authentication the completed OAuth2 authentication, carrying the Google profile
     * @throws IOException      if the redirect cannot be sent
     * @throws ServletException if the response cannot be committed
     */
    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        OidcUser oidcUser = (OidcUser) authentication.getPrincipal();
        String email = oidcUser.getEmail();

        log.info("[INFO] [START] onAuthenticationSuccess - email={}", email);

        String callbackBase = UriComponentsBuilder.fromUriString(frontendUrl)
                .path("/auth/callback")
                .toUriString();

        if (!superAdminEmails.contains(email)) {
            log.error("[ERROR] [FAIL] onAuthenticationSuccess - email={} is not an authorized SUPER_ADMIN", email);
            response.sendRedirect(callbackBase + "#error=not_authorized");
            return;
        }

        JwtService.IssuedToken issued = jwtService.issue(Role.SUPER_ADMIN, null, null, null, email);
        String encodedToken = URLEncoder.encode(issued.token(), StandardCharsets.UTF_8);
        String redirectUrl = callbackBase + "#token=" + encodedToken + "&expiresAt=" + issued.expiresAt();

        response.sendRedirect(redirectUrl);
        log.info("[INFO] [END] onAuthenticationSuccess - email={}, expiresAt={}", email, issued.expiresAt());
    }
}
