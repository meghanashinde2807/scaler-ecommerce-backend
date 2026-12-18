
package com.scaler.ecommerce.service;

import com.scaler.ecommerce.dto.LoginRequest;
import com.scaler.ecommerce.dto.LoginResponse;
import com.scaler.ecommerce.dto.RegisterRequest;
import com.scaler.ecommerce.entity.User;
import com.scaler.ecommerce.repository.UserRepository;
import com.scaler.ecommerce.util.JwtUtil;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    // Register a new customer
    public void register(RegisterRequest request) {

        if (request == null ||
                request.name() == null ||
                request.name().isBlank() ||
                request.email() == null ||
                request.email().isBlank() ||
                request.password() == null ||
                request.password().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Name, email and password are required"
            );
        }

        String email = request.email().trim();

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
            );
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);

        // Never store a plain-text password
        user.setPassword(passwordEncoder.encode(request.password()));

        // New registrations are CUSTOMER by default
        user.setRole("CUSTOMER");

        userRepository.save(user);
    }

    // Existing login functionality
    public LoginResponse login(LoginRequest request) {

        if (request == null ||
                request.email() == null ||
                request.email().isBlank() ||
                request.password() == null ||
                request.password().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email and password are required"
            );
        }

        User user = userRepository.findByEmail(
                request.email().trim()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password"
        ));

        if (user.getPassword() == null ||
                !passwordEncoder.matches(
                        request.password(),
                        user.getPassword()
                )) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        String role = user.getRole();

        if (role == null || role.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User role is missing"
            );
        }

        String token = jwtUtil.generateToken(
                user.getEmail(),
                role
        );

        return new LoginResponse(
                token,
                "Bearer",
                jwtUtil.getExpiration()
        );
    }
}
