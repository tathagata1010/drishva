package com.drishva.engine.auth;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Security for the engine.
 *
 * <p>Public: marketing ping, health, the OAuth endpoints, and {@code /api/auth/me} (so the frontend
 * can check session state). Everything else requires a Google-authenticated session.
 *
 * <p>CSRF is disabled because the engine is a JSON API consumed by a separate-origin BFF; revisit
 * if we move to cookie-based mutating endpoints.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(
            HttpSecurity http,
            GoogleAuthorizationRequestResolver authorizationRequestResolver,
            OAuthLoginSuccessHandler successHandler)
            throws Exception {
        http.cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(
                                                "/",
                                                "/error",
                                                "/api/ping",
                                                "/api/auth/me",
                                                "/api/ingestion/status",
                                                "/api/diagnosis",
                                                "/actuator/**",
                                                "/oauth2/**",
                                                "/login/**")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .oauth2Login(
                        oauth ->
                                oauth.authorizationEndpoint(
                                                a ->
                                                        a.authorizationRequestResolver(
                                                                authorizationRequestResolver))
                                        .successHandler(successHandler));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${drishva.web.frontend-url:http://localhost:3000}") String frontendUrl) {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(List.of(frontendUrl));
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("*"));
        cfg.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }
}
