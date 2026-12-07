package com.indoornav.backend.config;

import com.indoornav.backend.service.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;

    @Value("${app.cors.allowed-origins:http://localhost:8080,http://127.0.0.1:8080}")
    private String allowedOriginsRaw;

    public SecurityConfig(CustomUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
            .userDetailsService(userDetailsService)
            .authorizeHttpRequests(auth -> auth
                // Static web dashboard & H2 console
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/css/**", "/webfonts/**", "/js/**", "/favicon.ico").permitAll()
                .requestMatchers("/h2-console/**").permitAll()

                // Public read-only endpoints for navigation & positioning
                .requestMatchers(HttpMethod.GET,
                    "/api/buildings/**",
                    "/api/floors/**",
                    "/api/rooms/**",
                    "/api/reference-points/**",
                    "/api/navigation/graph/**",
                    "/api/ml/status",
                    "/api/ml/metrics"
                ).permitAll()

                // Public positioning, routing, and user feedback submission
                .requestMatchers(HttpMethod.POST,
                    "/api/position/predict",
                    "/api/position/feedback",
                    "/api/navigation/route"
                ).permitAll()

                // Surveyor & Admin: upload fingerprints and view survey stats/sessions
                .requestMatchers(HttpMethod.POST, "/api/fingerprints").hasAnyRole("SURVEYOR", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/fingerprints/sessions", "/api/fingerprints/stats").hasAnyRole("SURVEYOR", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/fingerprints/reference-points/**").permitAll()

                .requestMatchers(HttpMethod.GET, "/api/ml/export").hasAnyRole("ADMIN", "SURVEYOR", "USER")

                // Admin-only management, training, exports, verification, and feedback review
                .requestMatchers(HttpMethod.POST, "/api/buildings/**", "/api/floors/**", "/api/rooms/**", "/api/reference-points/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/buildings/**", "/api/floors/**", "/api/rooms/**", "/api/reference-points/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/reference-points/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/buildings/**", "/api/floors/**", "/api/rooms/**", "/api/reference-points/**").hasRole("ADMIN")
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/ml/train", "/api/ml/active/**", "/api/ml/versions").hasRole("ADMIN")
                .requestMatchers("/api/fingerprints/export", "/api/fingerprints/sessions/*/verify", "/api/fingerprints/sessions/*/reject").hasRole("ADMIN")
                .requestMatchers("/api/position/feedback/pending", "/api/position/feedback/*/approve", "/api/position/feedback/*/reject").hasRole("ADMIN")

                // Auth check requires valid credentials
                .requestMatchers("/api/auth/**").authenticated()

                // All other endpoints require authentication
                .anyRequest().authenticated()
            )
            .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = Arrays.stream(allowedOriginsRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("Authorization", "Content-Type", "X-Requested-With"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
