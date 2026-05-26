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

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(5);

    private final Map<String, AtomicInteger> loginAttempts = new ConcurrentHashMap<>();
    private final Map<String, Instant> loginWindowStart = new ConcurrentHashMap<>();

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
        user.setRole("USER");

        userRepo.save(user);
        return ResponseEntity.ok("User registered");

    }

    @Autowired
    private AuthenticationManager authenticationManager;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credentials, @RequestHeader(value = "X-Forwarded-For", required = false) String forwardedFor, @RequestHeader(value = "X-Real-IP", required = false) String realIp, @RequestHeader(value = "Host", required = false) String hostHeader) {
        String identifier = credentials.get("identifier");
        String password = credentials.get("password");

        String clientKey = resolveClientKey(forwardedFor, realIp, hostHeader);

        if (isLoginRateLimited(clientKey)) {
            return ResponseEntity.status(429).body("Too many login attempts. Please try again later.");
        }

        boolean isEmail = identifier != null && identifier.contains("@");

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            isEmail ? identifier
                                    : userRepo.findByUsername(identifier)
                                            .orElseThrow(() -> new RuntimeException("User not found"))
                                            .getEmail(),
                            password));

            resetLoginAttempts(clientKey);

            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            User dbUser = userRepo.findByEmail(userDetails.getUsername()).orElseThrow();

            Map<String, Object> claims = new HashMap<>();
            claims.put("role", dbUser.getRole());
            claims.put("username", dbUser.getUsername());
            String token = jwtUtil.generateTokenWithClaims(claims, dbUser.getEmail());

            return ResponseEntity.ok(Map.of("token", token));
        } catch (Exception e) {
            recordFailedLoginAttempt(clientKey);
            return ResponseEntity.status(401).body("Invalid credentials");
        }
    }

}