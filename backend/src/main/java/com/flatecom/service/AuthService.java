package com.flatecom.service;

import com.flatecom.dto.Dtos.*;
import com.flatecom.model.OtpVerification;
import com.flatecom.model.User;
import com.flatecom.repository.OtpVerificationRepository;
import com.flatecom.repository.UserRepository;
import com.flatecom.security.JwtService;
import com.flatecom.util.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Set;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> VALID_ROLES = Set.of("STUDENT", "BROKER", "OWNER", "ADMIN");

    private final UserRepository userRepository;
    private final OtpVerificationRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RateLimiter rateLimiter;

    @Value("${app.otp.expose-dev-code:true}")
    private boolean exposeDevCode;

    public AuthService(UserRepository userRepository, OtpVerificationRepository otpRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, RateLimiter rateLimiter) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
    }

    /** Pluggable SMS gateway - wire MSG91 / Twilio / AWS SNS here in production. */
    private void dispatchSms(String phone, String otp) {
        if (exposeDevCode) {
            log.info("[DEV OTP] phone={} code={}", phone, otp);
        } else {
            log.info("Dispatching OTP to {} via SMS gateway", phone);
            // TODO: smsClient.send(phone, "Your FlatEcom code is " + otp + ". Valid 5 min.");
        }
    }

    @Transactional
    public SendOtpResponse sendOtp(String phone) {
        // Abuse protection: max 5 OTPs per 10 minutes, and 20 per hour per number.
        if (!rateLimiter.allow("otp:10m:" + phone, 5, 10 * 60_000L)
                || !rateLimiter.allow("otp:1h:" + phone, 20, 60 * 60_000L)) {
            throw new com.flatecom.util.GlobalExceptionHandler.ApiException(
                    "Too many OTP requests. Please wait a few minutes before retrying.",
                    HttpStatus.TOO_MANY_REQUESTS);
        }

        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        otpRepository.deleteByPhone(phone);
        otpRepository.save(OtpVerification.builder()
                .phone(phone)
                .otpHash(passwordEncoder.encode(otp))
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .build());

        dispatchSms(phone, otp);
        return new SendOtpResponse("OTP sent to +91 " + phone + ". It expires in 5 minutes.",
                exposeDevCode ? otp : null);
    }

    @Transactional
    public AuthResponse verifyOtp(VerifyOtpRequest req) {
        if (!rateLimiter.allow("verify:" + req.phone(), 10, 10 * 60_000L)) {
            throw new com.flatecom.util.GlobalExceptionHandler.ApiException(
                    "Too many verification attempts. Try again later.", HttpStatus.TOO_MANY_REQUESTS);
        }

        OtpVerification record = otpRepository
                .findTopByPhoneAndVerifiedFalseOrderByCreatedAtDesc(req.phone())
                .orElseThrow(() -> new com.flatecom.util.GlobalExceptionHandler.ApiException(
                        "No active OTP. Please request a new one.", HttpStatus.BAD_REQUEST));

        if (record.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new com.flatecom.util.GlobalExceptionHandler.ApiException(
                    "OTP expired. Please request a new one.", HttpStatus.BAD_REQUEST);
        }
        if (record.getAttempts() >= 5) {
            throw new com.flatecom.util.GlobalExceptionHandler.ApiException(
                    "Too many wrong attempts. Request a fresh OTP.", HttpStatus.TOO_MANY_REQUESTS);
        }
        if (!passwordEncoder.matches(req.otp(), record.getOtpHash())) {
            record.setAttempts(record.getAttempts() + 1);
            otpRepository.save(record);
            throw new com.flatecom.util.GlobalExceptionHandler.ApiException(
                    "Incorrect OTP. " + (5 - record.getAttempts()) + " attempts left.", HttpStatus.BAD_REQUEST);
        }

        record.setVerified(true);
        otpRepository.save(record);

        String role = req.role() == null ? "STUDENT" : req.role().toUpperCase();
        if (!VALID_ROLES.contains(role)) role = "STUDENT";

        User user = userRepository.findByPhone(req.phone()).orElse(null);
        if (user == null) {
            user = User.builder()
                    .phone(req.phone())
                    .name(req.name() == null || req.name().isBlank() ? "Student " + req.phone().substring(6) : req.name().trim())
                    .role(role)
                    .verified(true)
                    .build();
        } else {
            user.setVerified(true);
            if (req.name() != null && !req.name().isBlank()) user.setName(req.name().trim());
            if (req.role() != null && VALID_ROLES.contains(role) && !"ADMIN".equals(user.getRole())) {
                user.setRole(role);
            }
        }
        if (req.aadhaar() != null && !req.aadhaar().isBlank()) {
            String digits = req.aadhaar().replaceAll("\\D", "");
            if (digits.length() != 12) {
                throw new com.flatecom.util.GlobalExceptionHandler.ApiException(
                        "Aadhaar number must be 12 digits.", HttpStatus.BAD_REQUEST);
            }
            user.setAadhaarMasked("XXXX-XXXX-" + digits.substring(8));
        }
        user = userRepository.save(user);

        String token = jwtService.generateToken(user.getId(), user.getPhone(), user.getRole(), user.getName());
        return new AuthResponse(token, toDto(user));
    }

    public User getById(Long id) {
        return userRepository.findById(id).orElseThrow(() ->
                new com.flatecom.util.GlobalExceptionHandler.ApiException("User not found", HttpStatus.NOT_FOUND));
    }

    public UserResponse toDto(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getPhone(), u.getRole(),
                Boolean.TRUE.equals(u.getVerified()), Boolean.TRUE.equals(u.getContactUnlocked()),
                u.getAadhaarMasked(), u.getCreatedAt());
    }
}
