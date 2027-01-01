package catraca.accounts.infrastructure;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import catraca.accounts.application.AuthenticatePartner;
import catraca.platform.ErrorBody;
import tools.jackson.databind.json.JsonMapper;

/**
 * Everything under /api/partner needs the key, even an address that does not exist, and nothing there knows about
 * session or CSRF. It comes before the chain of SecurityConfig, which takes any address.
 */
@Configuration
@ConditionalOnWebApplication
public class PartnerSecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(PartnerSecurityConfig.class);

    @Bean
    @Order(1)
    SecurityFilterChain partnerSecurityFilterChain(HttpSecurity http, AuthenticatePartner authenticatePartner,
            JsonMapper json) throws Exception {
        return http
                .securityMatcher("/api/partner/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                .addFilterBefore(new PartnerKeyFilter(authenticatePartner, json), AuthorizationFilter.class)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    /** Not a bean on purpose: Spring Boot would also register it for every other address, closing the interface. */
    private static final class PartnerKeyFilter extends OncePerRequestFilter {

        private final AuthenticatePartner authenticatePartner;
        private final JsonMapper json;

        PartnerKeyFilter(AuthenticatePartner authenticatePartner, JsonMapper json) {
            this.authenticatePartner = authenticatePartner;
            this.json = json;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            boolean accepted;
            try {
                accepted = authenticatePartner.accepts(request.getHeader("X-Api-Key"));
            } catch (RuntimeException cause) {
                // Not being able to check is not a refusal, and ApiErrorHandler does not reach this far.
                log.error("Partner key could not be checked", cause);
                write(response, HttpStatus.INTERNAL_SERVER_ERROR, "internal_error");
                return;
            }
            if (!accepted) {
                log.info("Partner key refused");
                write(response, HttpStatus.UNAUTHORIZED, "unauthorized");
                return;
            }
            chain.doFilter(request, response);
        }

        private void write(HttpServletResponse response, HttpStatus status, String error) throws IOException {
            response.setStatus(status.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            json.writeValue(response.getOutputStream(), ErrorBody.of(error));
        }
    }
}
