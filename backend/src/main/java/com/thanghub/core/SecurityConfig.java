package com.thanghub.core;

import com.thanghub.core.auth.JwtService;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import com.thanghub.core.auth.SessionService;
import com.thanghub.core.web.ProblemDetails;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** The JSON API: bearer JWT only, no HTTP session. */
    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable) // refresh cookie is SameSite=Lax; other calls use bearer
                // a Drive PDF is shown in a frame of our own page
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll()
                        // Google sends the browser back here; a one-time state proves the owner started it
                        .requestMatchers(HttpMethod.GET, "/api/v1/calendar/google/callback").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/course/drive/callback").permitAll()
                        // a <video> cannot send the token: the link carries its own signature and expiry
                        .requestMatchers(HttpMethod.GET, "/api/v1/course/drive/stream/*", "/api/v1/course/drive/pdf/*").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .bearerTokenResolver(bearerTokenResolver())
                        .authenticationEntryPoint((req, res, ex) ->
                                ProblemDetails.write(res, HttpStatus.UNAUTHORIZED, "Cần đăng nhập"))
                        .accessDeniedHandler((req, res, ex) ->
                                ProblemDetails.write(res, HttpStatus.FORBIDDEN, "Không có quyền")))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) ->
                                ProblemDetails.write(res, HttpStatus.UNAUTHORIZED, "Cần đăng nhập")));
        return http.build();
    }

    /** Refresh and logout use the cookie; a stale Authorization header must not make them fail. */
    private static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return req -> {
            String uri = req.getRequestURI();
            return "/api/v1/auth/refresh".equals(uri) || "/api/v1/auth/logout".equals(uri)
                    ? null : delegate.resolve(req);
        };
    }

    /** Google login flow and health only; everything else is closed. */
    @Bean
    @Order(2)
    SecurityFilterChain web(HttpSecurity http, OidcLoginSuccessHandler success) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/oauth2/**", "/login/**", "/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().denyAll())
                .oauth2Login(o -> o
                        .successHandler(success)
                        .failureHandler((req, res, ex) -> res.sendRedirect("/?error=login_failed")));
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(AppProperties props, SessionService sessions) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(JwtService.secretKey(props.jwt().secret()))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        OAuth2TokenValidator<Jwt> sessionActive = jwt -> {
            try {
                if (sessions.isActive(UUID.fromString(jwt.getClaimAsString("sid")))) {
                    return OAuth2TokenValidatorResult.success();
                }
            } catch (RuntimeException ignored) {
                // malformed or missing sid falls through to failure
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Session ended", null));
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), sessionActive));
        return decoder;
    }
}
