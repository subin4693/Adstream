package com.adstream.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    static final String ISSUER = "adstream";
    static final String AUDIENCE = "adstream-management";

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/token").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").hasAuthority("SCOPE_catalog:read")
                        .requestMatchers("/api/v1/**").hasAuthority("SCOPE_catalog:write")
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) -> unauthorized(response))
                        .accessDeniedHandler((request, response, failure) -> forbidden(response)))
                .oauth2ResourceServer(resource -> resource
                        .authenticationEntryPoint((request, response, failure) -> unauthorized(response))
                        .accessDeniedHandler((request, response, failure) -> forbidden(response))
                        .jwt(jwt -> {}))
                .build();
    }

    private static void unauthorized(HttpServletResponse response) throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        writeProblem(response, 401, "Unauthorized", "A valid access token is required.");
    }

    private static void forbidden(HttpServletResponse response) throws IOException {
        writeProblem(response, 403, "Forbidden", "Your access token does not grant this permission.");
    }

    private static void writeProblem(HttpServletResponse response, int status,
                                     String title, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.getWriter().write("""
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s"}
                """.formatted(title, status, detail));
    }

    @Bean
    AuthenticationManager authenticationManager(
            @Value("${adstream.security.admin-password}") String adminPassword,
            @Value("${adstream.security.viewer-password}") String viewerPassword) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        List<UserDetails> accounts = new ArrayList<>();
        accounts.add(account("admin", adminPassword, encoder, "catalog:read", "catalog:write"));
        if (!viewerPassword.isEmpty()) {
            accounts.add(account("viewer", viewerPassword, encoder, "catalog:read"));
        }
        var provider = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(accounts));
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }

    private static UserDetails account(String name, String password, BCryptPasswordEncoder encoder,
                                       String... permissions) {
        if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(name + " password must be at least 12 characters and at most 72 UTF-8 bytes.");
        }
        return User.withUsername(name).password(encoder.encode(password)).authorities(permissions).build();
    }

    @Bean
    SecretKey signingKey(@Value("${adstream.security.jwt-secret}") String secret) {
        byte[] key = Base64.getDecoder().decode(secret);
        if (key.length < 32) {
            throw new IllegalArgumentException("JWT secret must contain at least 32 Base64-encoded random bytes.");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> claims = token -> {
            if (token.getExpiresAt() != null && token.getAudience() != null
                    && token.getAudience().contains(AUDIENCE)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Missing expiration or invalid audience.", null));
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER), claims));
        return decoder;
    }
}
