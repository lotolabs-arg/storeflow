package com.storeflow.security;

import com.storeflow.model.Employee;
import com.storeflow.model.Owner;
import com.storeflow.repository.EmployeeRepository;
import com.storeflow.repository.OwnerRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads the {@code Authorization: Bearer <token>} header, validates the JWT, and
 * re-checks that the underlying account is still active before establishing the
 * Spring Security context — so a disabled Owner/Employee, or a SUPER_ADMIN
 * removed from {@code SUPER_ADMIN_EMAILS}, loses access on the very next
 * request rather than only once their token eventually expires.
 */
@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final OwnerRepository ownerRepository;
    private final EmployeeRepository employeeRepository;
    private final Set<String> superAdminEmails;

    /**
     * Builds the filter.
     *
     * @param jwtService          validates and decodes incoming tokens
     * @param ownerRepository     used to re-check an Owner's {@code active} flag live
     * @param employeeRepository  used to re-check an Employee's {@code active} flag live
     * @param superAdminEmailsCsv comma-separated allow-list, from {@code SUPER_ADMIN_EMAILS}
     */
    public JwtAuthenticationFilter(
            JwtService jwtService,
            OwnerRepository ownerRepository,
            EmployeeRepository employeeRepository,
            @Value("${storeflow.super-admin.allowed-emails}") String superAdminEmailsCsv
    ) {
        this.jwtService = jwtService;
        this.ownerRepository = ownerRepository;
        this.employeeRepository = employeeRepository;
        this.superAdminEmails = Arrays.stream(superAdminEmailsCsv.split(","))
                .map(String::trim)
                .filter(email -> !email.isBlank())
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Validates the bearer token, if present, and populates the Spring Security
     * context for the remainder of the filter chain. Any failure (missing
     * header, malformed/expired token, or a revoked account) simply leaves the
     * request unauthenticated instead of rejecting it outright — downstream
     * authorization rules decide whether that endpoint requires a session.
     *
     * @param request     the incoming HTTP request
     * @param response    the HTTP response
     * @param filterChain the remaining filter chain
     * @throws ServletException if a downstream filter fails
     * @throws IOException      if a downstream filter fails
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(AUTH_HEADER);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER_PREFIX.length());
        try {
            AuthenticatedUser user = jwtService.parse(token);
            if (isStillValid(user)) {
                setAuthentication(user);
                log.info("[INFO] [START] authenticate - role={}, accountId={}, path={}", user.role(), user.accountId(), request.getRequestURI());
            } else {
                log.warn("[WARN] [REVOKED] token rejected - role={}, accountId={}, email={}", user.role(), user.accountId(), user.email());
            }
        } catch (Exception ex) {
            log.warn("[WARN] [INVALID_TOKEN] path={}, reason={}", request.getRequestURI(), ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Re-checks, against current data, that the identity a token claims is
     * still allowed to authenticate.
     *
     * @param user the decoded token identity
     * @return {@code true} if the account (or SUPER_ADMIN email) is still active
     */
    private boolean isStillValid(AuthenticatedUser user) {
        return switch (user.role()) {
            case SUPER_ADMIN -> superAdminEmails.contains(user.email());
            case OWNER -> ownerRepository.findById(user.accountId()).map(Owner::getActive).orElse(false);
            case EMPLOYEE -> employeeRepository.findById(user.accountId()).map(Employee::getActive).orElse(false);
        };
    }

    /**
     * Populates the Spring Security context with the decoded identity, granting
     * a single {@code ROLE_*} authority matching the token's role.
     *
     * @param user the decoded token identity
     */
    private void setAuthentication(AuthenticatedUser user) {
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()));
        var authentication = new UsernamePasswordAuthenticationToken(user, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
