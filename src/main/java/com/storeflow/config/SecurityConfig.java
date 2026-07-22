package com.storeflow.config;

import com.storeflow.security.JwtAuthenticationFilter;
import com.storeflow.security.OAuth2LoginSuccessHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Security configuration.
 * <p>
 * A single JWT — issued either from {@code POST /api/auth/login} (Owner/Employee)
 * or from the Google OAuth2 callback via {@link OAuth2LoginSuccessHandler}
 * (SUPER_ADMIN) — authenticates every role uniformly. The session is stateless;
 * every authenticated request must carry {@code Authorization: Bearer <token>}.
 * <p>
 * {@code @EnableMethodSecurity} activates the {@code @PreAuthorize} annotations
 * placed on controller methods, which enforce the roles matrix in
 * {@code README.md} (e.g. only SUPER_ADMIN may create a Branch). Ownership
 * checks that a URL alone cannot express (e.g. "this Employee belongs to the
 * calling Owner's Branch") are enforced inside the service layer instead, via
 * {@code SecurityUtils} and the same {@link org.springframework.security.access.AccessDeniedException}.
 */
@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;

    /**
     * The React dev/prod origin allowed to call this API cross-origin, from
     * {@code storeflow.frontend.url} (defaults to the Vite dev server).
     */
    @Value("${storeflow.frontend.url}")
    private String frontendUrl;

    /**
     * Builds the HTTP security filter chain: stateless sessions, CSRF disabled
     * (not needed for a token-based API), CORS scoped to the configured
     * frontend origin, public auth/docs endpoints, JWT validation ahead of
     * Spring's default authentication filter, Google OAuth2 login wired to
     * {@link OAuth2LoginSuccessHandler}, and JSON (rather than the default
     * HTML/redirect) responses for authentication and authorization failures
     * raised at the URL-security level.
     *
     * @param http the security configuration builder provided by Spring Security
     * @return the constructed filter chain
     * @throws Exception if the underlying builder fails to construct the chain
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/**",
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/oauth2/**",
                                "/login/**"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2Login(oauth2 -> oauth2.successHandler(oAuth2LoginSuccessHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.setStatus(401);
                            response.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Missing or invalid token\"}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.setStatus(403);
                            response.getWriter().write("{\"status\":403,\"error\":\"Forbidden\",\"message\":\"You are not authorized to perform this action\"}");
                        })
                );
        return http.build();
    }

    /**
     * Allows cross-origin requests from the React frontend only (not a
     * wildcard), with credentials enabled since the JWT travels in the
     * {@code Authorization} header rather than a cookie — browsers still
     * require an explicit origin (never {@code *}) whenever the request
     * carries credentials-adjacent headers like this one.
     *
     * @return the CORS configuration applied to every {@code /api/**} request
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(frontendUrl));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /**
     * Password encoder shared by every password-hashing and verification path:
     * Owner/Employee creation, login, self-service change, and admin reset.
     *
     * @return a {@link BCryptPasswordEncoder}
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
