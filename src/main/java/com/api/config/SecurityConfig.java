package com.api.config;

import com.api.exception.SecurityApiError;
import com.api.logging.HttpRequestLoggingFilter;
import com.api.repository.UtilisateurRepository;
import com.api.security.JwtAuthenticationFilter;
import com.api.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.time.LocalDateTime;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper,
                                                   JwtService jwtService, UtilisateurRepository utilisateurRepository)
            throws Exception {
        JwtAuthenticationFilter jwtAuthenticationFilter =
                new JwtAuthenticationFilter(jwtService, utilisateurRepository);
        return http
                // This API uses Bearer tokens, not browser sessions, Basic Auth, or form login.
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        // Keep security errors in the same JSON format as the rest of the API.
                        .authenticationEntryPoint((request, response, exception) ->
                                writeSecurityError(response, objectMapper, HttpStatus.UNAUTHORIZED,
                                        "Authentification requise.", request.getRequestURI()))
                        .accessDeniedHandler((request, response, exception) ->
                                writeSecurityError(response, objectMapper, HttpStatus.FORBIDDEN,
                                        "Accès interdit.", request.getRequestURI()))
                )
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Anyone can start or end the token flow; the other routes need a role.
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .requestMatchers("/api/vehicules/**").hasRole("CONDUCTEUR")
                        .requestMatchers(HttpMethod.GET, "/api/trajets/**").hasAnyRole("CONDUCTEUR", "PASSAGER")
                        .requestMatchers(HttpMethod.HEAD, "/api/trajets/**").hasAnyRole("CONDUCTEUR", "PASSAGER")
                        .requestMatchers("/api/trajets/**").hasRole("CONDUCTEUR")
                        .requestMatchers(HttpMethod.GET, "/api/reservations/**").hasAnyRole("CONDUCTEUR", "PASSAGER")
                        .requestMatchers(HttpMethod.HEAD, "/api/reservations/**").hasAnyRole("CONDUCTEUR", "PASSAGER")
                        .requestMatchers(HttpMethod.POST, "/api/reservations").hasRole("PASSAGER")
                        .requestMatchers(HttpMethod.PATCH, "/api/reservations/*/annuler").hasRole("PASSAGER")
                        .requestMatchers("/api/reservations/**").denyAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // Add request logging after JWT authentication so it can include the current user.
                .addFilterAfter(new HttpRequestLoggingFilter(),
                        JwtAuthenticationFilter.class)
                .build();
    }

    private void writeSecurityError(HttpServletResponse response, ObjectMapper objectMapper, HttpStatus status,
                                    String message, String path) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
                new SecurityApiError(LocalDateTime.now(), status.value(), status.name(), message, path));
    }
}
