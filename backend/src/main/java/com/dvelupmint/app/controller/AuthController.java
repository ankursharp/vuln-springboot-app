package com.dvelupmint.app.controller;

import com.dvelupmint.app.model.User;
import com.dvelupmint.app.payload.RegisterRequest;
import com.dvelupmint.app.repository.UserRepository;
import com.dvelupmint.app.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    // Constructor-based injection of dependencies (repository, encoder, and JWT)
    @Autowired
    public AuthController(UserRepository userRepo, PasswordEncoder encoder, JwtUtil jwtUtil) {
        this.userRepo = userRepo;
        this.passwordEncoder = encoder;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        if (userRepo.findByEmail(request.getEmail()).isPresent()) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "EMAIL_IN_USE", "message", "Email already in use"));
        }

        if (userRepo.findByUsername(request.getUsername()).isPresent()) {
            return ResponseEntity.badRequest().body("Username already in use");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        // Assign default role for self-registration to prevent privilege escalation
        user.setRole("USER");

        userRepo.save(user);
        return ResponseEntity.ok("User registered");

    }

    @Autowired
    private AuthenticationManager authenticationManager;

    // Basic in-memory tracking of failed login attempts for simple rate limiting
    private final Map<String, Integer> loginAttempts = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int MAX_ATTEMPTS = 5;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credentials) {
        String identifier = credentials.get("identifier");
        String password = credentials.get("password");

        String key = identifier != null ? identifier.toLowerCase() : "";
        if (key.isEmpty()) {
            return ResponseEntity.status(400).body("Identifier is required");
        }

        Integer attempts = loginAttempts.getOrDefault(key, 0);
        if (attempts >= MAX_ATTEMPTS) {
            return ResponseEntity.status(429).body("Too many failed attempts. Please try again later.");
        }

        // Check if identifier is an email (crude check)
        boolean isEmail = identifier.contains("@");

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            isEmail ? identifier
                                    : userRepo.findByUsername(identifier)
                                            .orElseThrow(() -> new RuntimeException("User not found"))
                                            .getEmail(), // Convert username to email for auth
                            password));

            // Successful authentication - reset failed attempts
            loginAttempts.remove(key);

            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            User dbUser = userRepo.findByEmail(userDetails.getUsername()).orElseThrow();

            Map<String, Object> claims = new HashMap<>();
            claims.put("role", dbUser.getRole());
            claims.put("username", dbUser.getUsername());
            String token = jwtUtil.generateTokenWithClaims(claims, dbUser.getEmail());

            return ResponseEntity.ok(Map.of("token", token));
        } catch (Exception e) {
            // Increment failed attempts on any authentication error
            loginAttempts.merge(key, 1, Integer::sum);
            return ResponseEntity.status(401).body("Invalid credentials");
        }
    }

}