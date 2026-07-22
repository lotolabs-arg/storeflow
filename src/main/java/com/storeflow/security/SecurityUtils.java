package com.storeflow.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Access to the currently authenticated {@link AuthenticatedUser}, for the
 * fine-grained ownership checks that method-level {@code @PreAuthorize}
 * expressions cannot express on their own (e.g. "the Employee being fetched
 * belongs to the calling Owner's Branch"), which instead run inside the
 * service layer against the already-loaded entity.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * Reads the authenticated identity from the current security context.
     *
     * @return the current {@link AuthenticatedUser}
     * @throws AccessDeniedException if there is no authenticated identity in context
     */
    public static AuthenticatedUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("No authenticated user in the security context");
        }
        return user;
    }
}
