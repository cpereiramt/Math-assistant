package com.claySoftware.MathExpAssistant.config;

import com.claySoftware.MathExpAssistant.services.JwtTokenProvider;
import com.claySoftware.MathExpAssistant.utils.AdminBypass;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.config.Customizer;
import org.springframework.http.HttpMethod;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

        private final JwtTokenProvider jwtTokenProvider;
        private final String allowedCorsOrigins;

        public SecurityConfig(
                        JwtTokenProvider jwtTokenProvider,
                        @Value("${app.cors.allowed-origins}") String allowedCorsOrigins) {
                this.jwtTokenProvider = jwtTokenProvider;
                this.allowedCorsOrigins = allowedCorsOrigins;
        }

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http,
                        ApiAuthenticationEntryPoint apiEntryPoint,
                        OAuth2LoginSuccessHandler successHandler, AdminBypass adminBypass,
                        ClientRegistrationRepository clients) throws Exception {
                var resolver = new DefaultOAuth2AuthorizationRequestResolver(clients, "/oauth2/authorization");
                resolver.setAuthorizationRequestCustomizer(request -> request.additionalParameters(
                                params -> params.put("prompt", "select_account")));

                http
                                .csrf(csrf -> csrf.disable())
                                .cors(Customizer.withDefaults())
                                .authorizeHttpRequests(auth -> auth
                                         .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                                                // Swagger + OpenAPI
                                                .requestMatchers(
                                                                "/docs/**",
                                                                "/v3/api-docs/**",
                                                                "/swagger-ui/**",
                                                                "/swagger-ui.html")
                                                .permitAll()

                                                // Actuator
                                                .requestMatchers("/actuator/**").permitAll()

                                                // OAuth2 endpoints internos do Spring
                                                .requestMatchers(
                                                                "/oauth2/**",
                                                                "/login/oauth2/**",
                                                                "/error")
                                                .permitAll()

                                                // Emissão de JWT (exige login Google)
                                                .requestMatchers("/auth/token").authenticated()

                                                .requestMatchers("/api/formulas/admin/**", "/api/formulas/delete/**")
                                                .access((authentication, context) -> {
                                                    var principal = authentication.get();
                                                    return new AuthorizationDecision(principal != null
                                                            && principal.isAuthenticated()
                                                            && !(principal instanceof AnonymousAuthenticationToken)
                                                            && adminBypass.isAdminEmail(principal.getName()));
                                                })

                                                .requestMatchers(HttpMethod.GET, "/api/authors/me").authenticated()
                                                .requestMatchers(HttpMethod.GET, "/api/authors/*",
                                                        "/api/authors/*/formulas", "/api/authors/by-formula/*").permitAll()

                                                // API protegida por JWT
                                                .requestMatchers("/api/**").authenticated()

                                                .anyRequest().denyAll())

                                .exceptionHandling(ex -> ex
                                                .defaultAuthenticationEntryPointFor(
                                                                apiEntryPoint,
                                                                new AntPathRequestMatcher("/auth/token"))
                                                        
                                                  .defaultAuthenticationEntryPointFor(
                                                        apiEntryPoint,                                                        
                                                        new AntPathRequestMatcher("/api/**")))
                                .oauth2Login(oauth2 -> oauth2
                                                .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                                                .successHandler(successHandler));

                http.addFilterBefore(
                                new JwtAuthenticationFilter(jwtTokenProvider),
                                UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(Arrays.stream(allowedCorsOrigins.split(","))
        .map(String::trim)
        .filter(origin -> !origin.isBlank())
        .toList());
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Origin"));
    config.setAllowCredentials(true);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
