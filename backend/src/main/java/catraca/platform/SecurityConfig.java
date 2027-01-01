package catraca.platform;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import tools.jackson.databind.json.JsonMapper;

@Configuration
@ConditionalOnWebApplication
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final String SESSION_PATH = "/api/internal/session";

    private final JsonMapper json;
    private final CookieCsrfTokenRepository csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();

    SecurityConfig(JsonMapper json) {
        this.json = json;
    }

    /**
     * Everything outside the restricted prefixes is public, because an unknown address must answer 404 and not 401.
     * A new restricted route therefore needs its rule here.
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/internal/organizer/**").hasRole("ORGANIZER")
                        .requestMatchers("/api/internal/events/*/purchases", "/api/internal/tickets")
                        .hasRole("PARTICIPANT")
                        .anyRequest().permitAll())
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens))
                .requestCache(cache -> cache.disable())
                .formLogin(login -> login
                        .loginPage("/login")
                        .loginProcessingUrl(SESSION_PATH)
                        .usernameParameter("email")
                        .successHandler(this::loggedIn)
                        .failureHandler(this::loginFailed))
                .logout(logout -> logout
                        .logoutRequestMatcher(PathPatternRequestMatcher.pathPattern(HttpMethod.DELETE, SESSION_PATH))
                        .logoutSuccessHandler(this::loggedOut))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, cause) ->
                                write(response, HttpStatus.UNAUTHORIZED, ErrorBody.of("unauthenticated")))
                        .accessDeniedHandler((request, response, cause) ->
                                write(response, HttpStatus.FORBIDDEN, ErrorBody.of("forbidden"))))
                .build();
    }

    private void loggedIn(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        write(response, HttpStatus.OK, SessionResponse.of((AccountPrincipal) authentication.getPrincipal()));
    }

    private void loginFailed(HttpServletRequest request, HttpServletResponse response, AuthenticationException cause)
            throws IOException {
        // Spring Security has already logged the cause.
        if (cause instanceof AuthenticationServiceException) {
            write(response, HttpStatus.INTERNAL_SERVER_ERROR, ErrorBody.of("internal_error"));
            return;
        }
        log.info("Login refused");
        write(response, HttpStatus.UNAUTHORIZED, ErrorBody.of("invalid_credentials"));
    }

    /** Logout drops the CSRF cookie; a new one goes out at once so that the next login does not need a page load. */
    private void loggedOut(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
        response.setStatus(HttpStatus.NO_CONTENT.value());
    }

    private void write(HttpServletResponse response, HttpStatus status, Object body) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        json.writeValue(response.getOutputStream(), body);
    }
}
