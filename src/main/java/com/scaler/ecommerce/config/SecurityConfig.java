
package com.scaler.ecommerce.config;

import com.scaler.ecommerce.security.JwtAuthenticationFilter;

import jakarta.servlet.DispatcherType;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .exceptionHandling(exception ->
                        exception.authenticationEntryPoint(
                                (request, response, authException) ->
                                        response.sendError(
                                                401,
                                                "Unauthorized: Please provide a valid JWT token"
                                        )
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // Error handling
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()

                        // Actuator health check
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/health/**"
                        ).permitAll()

                        // Prometheus metrics
                        .requestMatchers("/actuator/prometheus").permitAll()

                        // Authentication APIs
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/users/register"
                        ).permitAll()

                        // Stripe webhooks
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/webhooks/stripe",
                                "/api/payments/webhook"
                        ).permitAll()

                        // Stripe Checkout redirect pages
                        .requestMatchers(
                                HttpMethod.GET,
                                "/payment/success",
                                "/payment/cancel"
                        ).permitAll()

                        // Swagger / OpenAPI
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // User Profile APIs
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/users/me"
                        ).hasAnyRole("CUSTOMER", "ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/users/me"
                        ).hasAnyRole("CUSTOMER", "ADMIN")

                        // Product APIs
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/products"
                        ).hasRole("ADMIN")

                        // Order APIs
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/orders"
                        ).hasRole("CUSTOMER")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/orders/my-orders"
                        ).hasRole("CUSTOMER")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/orders"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/orders/*/status"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/orders/*"
                        ).hasAnyRole("CUSTOMER", "ADMIN")

                        // Shopping Cart APIs
                        .requestMatchers("/api/cart/**")
                        .hasAnyRole("CUSTOMER", "ADMIN")

                        // Payment APIs

                        // Customer creates simulated payment
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/payments"
                        ).hasRole("CUSTOMER")

                        // Customer creates Stripe Checkout session
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/payments/checkout"
                        ).hasRole("CUSTOMER")

                        // Customer views own payment history
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/payments/my-payments"
                        ).hasRole("CUSTOMER")

                        // Admin creates Stripe refunds
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/payments/refunds"
                        ).hasRole("ADMIN")

                        // Admin views all payments
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/payments"
                        ).hasRole("ADMIN")

                        // Admin updates payment status
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/payments/*/status"
                        ).hasRole("ADMIN")

                        // Reviews and Ratings APIs
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/reviews"
                        ).hasRole("CUSTOMER")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/reviews/product/*"
                        ).hasAnyRole("CUSTOMER", "ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/reviews/*"
                        ).hasRole("CUSTOMER")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/reviews/*"
                        ).hasRole("CUSTOMER")

                        // All remaining endpoints
                        .anyRequest().authenticated()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    // Disable duplicate servlet filter registration
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter>
    jwtFilterRegistration(JwtAuthenticationFilter filter) {

        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>();

        registration.setFilter(filter);
        registration.setEnabled(false);

        return registration;
    }

    // BCrypt password encoder
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
