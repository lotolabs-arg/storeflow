package com.storeflow.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

/**
 * Issues and validates the JWT used to authenticate every role in the system
 * (OWNER, EMPLOYEE and SUPER_ADMIN alike) once a login flow — password-based or
 * Google OAuth2 — succeeds.
 */
@Slf4j
@Service
public class JwtService {

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_ACCOUNT_ID = "accountId";
    private static final String CLAIM_BRANCH_ID = "branchId";
    private static final String CLAIM_BRANCH_NAME = "branchName";
    private static final String CLAIM_EMAIL = "email";

    private final SecretKey signingKey;
    private final long expirationMinutes;

    /**
     * Builds the service, deriving the signing key from the configured secret.
     *
     * @param secret            base64-encoded signing secret, from {@code storeflow.jwt.secret}
     * @param expirationMinutes token lifetime in minutes, from {@code storeflow.jwt.expiration-minutes}
     */
    public JwtService(
            @Value("${storeflow.jwt.secret}") String secret,
            @Value("${storeflow.jwt.expiration-minutes}") long expirationMinutes
    ) {
        this.signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        this.expirationMinutes = expirationMinutes;
    }

    /**
     * Issues a signed JWT for the given authenticated identity.
     *
     * @param role       the authenticated role
     * @param accountId  the Owner/Employee id, or {@code null} for SUPER_ADMIN
     * @param branchId   the scoped branch id, or {@code null} for SUPER_ADMIN
     * @param branchName the scoped branch name, or {@code null} for SUPER_ADMIN
     * @param email      the account's email, re-checked against the SUPER_ADMIN
     *                   allow-list on every request for that role
     * @return the issued token together with its expiration instant
     */
    public IssuedToken issue(Role role, UUID accountId, UUID branchId, String branchName, String email) {
        log.info("[INFO] [START] issue - role={}, accountId={}, branchId={}", role, accountId, branchId);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(expirationMinutes, ChronoUnit.MINUTES);

        var builder = Jwts.builder()
                .subject(email)
                .claim(CLAIM_ROLE, role.name())
                .claim(CLAIM_EMAIL, email)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey);

        if (accountId != null) {
            builder.claim(CLAIM_ACCOUNT_ID, accountId.toString());
        }
        if (branchId != null) {
            builder.claim(CLAIM_BRANCH_ID, branchId.toString());
        }
        if (branchName != null) {
            builder.claim(CLAIM_BRANCH_NAME, branchName);
        }

        String token = builder.compact();
        log.info("[INFO] [END] issue - role={}, accountId={}, expiresAt={}", role, accountId, expiresAt);
        return new IssuedToken(token, expiresAt);
    }

    /**
     * Validates and decodes a JWT, extracting the identity claims embedded at
     * issuance time.
     *
     * @param token the raw JWT, without the {@code Bearer } prefix
     * @return the decoded {@link AuthenticatedUser}
     * @throws io.jsonwebtoken.JwtException if the token is malformed, expired, or has an invalid signature
     */
    public AuthenticatedUser parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        Role role = Role.valueOf(claims.get(CLAIM_ROLE, String.class));
        String email = claims.get(CLAIM_EMAIL, String.class);
        UUID accountId = parseUuid(claims.get(CLAIM_ACCOUNT_ID, String.class));
        UUID branchId = parseUuid(claims.get(CLAIM_BRANCH_ID, String.class));
        String branchName = claims.get(CLAIM_BRANCH_NAME, String.class);

        return new AuthenticatedUser(role, accountId, branchId, branchName, email);
    }

    /**
     * Parses a nullable UUID claim, since SUPER_ADMIN tokens carry no account or
     * branch id.
     *
     * @param value the claim's string value, or {@code null}
     * @return the parsed {@link UUID}, or {@code null} if {@code value} was {@code null}
     */
    private UUID parseUuid(String value) {
        return value == null ? null : UUID.fromString(value);
    }

    /**
     * A freshly issued token together with the instant it stops being valid.
     *
     * @param token     the compact JWT string
     * @param expiresAt when the token expires
     */
    public record IssuedToken(String token, Instant expiresAt) {
    }
}
