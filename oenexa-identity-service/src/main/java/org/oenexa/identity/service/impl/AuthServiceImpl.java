package org.oenexa.identity.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.util.CryptoUtils;
import org.oenexa.common.util.ValidationUtils;
import org.oenexa.identity.dto.request.LoginRequest;
import org.oenexa.identity.dto.request.RegisterRequest;
import org.oenexa.identity.dto.response.LoginResponse;
import org.oenexa.identity.dto.response.RegisterResponse;
import org.oenexa.identity.entity.LoginAuditEntity;
import org.oenexa.identity.entity.UserEntity;
import org.oenexa.identity.entity.UserSessionEntity;
import org.oenexa.identity.kafka.producer.IdentityEventProducer;
import org.oenexa.identity.repository.LoginAuditRepository;
import org.oenexa.identity.repository.UserRepository;
import org.oenexa.identity.repository.UserSessionRepository;
import org.oenexa.identity.service.AuthService;
import org.oenexa.identity.service.NotificationService;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 30;
    private static final int OTP_EXPIRY_MINUTES = 15;

    private final UserRepository userRepository;
    private final LoginAuditRepository loginAuditRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final IdentityEventProducer identityEventProducer;

    @Override
    public RegisterResponse register(RegisterRequest request) {
        String email = request.email() != null ? request.email().trim().toLowerCase() : "";
        if (!ValidationUtils.isValidEmail(email)) {
            throw new BusinessException("Invalid email format");
        }

        if (!ValidationUtils.isStrongPassword(request.password())) {
            throw new BusinessException("Password must be at least 8 characters long and contain at least one uppercase letter, one lowercase letter, one number, and one special character");
        }

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already exists");
        }

        String phone = (request.phoneNumber() != null && !request.phoneNumber().isBlank())
                ? request.phoneNumber().trim()
                : null;

        if (phone != null) {
            if (!ValidationUtils.isValidPhone(phone)) {
                throw new BusinessException("Invalid phone number format");
            }
            if (userRepository.existsByPhoneNumber(phone)) {
                throw new DuplicateResourceException("Phone number already exists");
            }
        }

        String emailOtp = generateSecureNumericOtp();
        LocalDateTime otpExpiry = LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES);
        String phoneOtp = phone != null ? generateSecureNumericOtp() : null;

        UserEntity user = UserEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .firstName(request.firstName() != null ? request.firstName().trim() : "")
                .lastName(request.lastName() != null ? request.lastName().trim() : "")
                .email(email)
                .phoneNumber(phone)
                .passwordHash(passwordEncoder.encode(request.password()))
                .roles("ROLE_USER")
                .accountStatus("ACTIVE")
                .accountTier("BASIC")
                .kycStatus("NONE")
                .emailVerified(false)
                .phoneVerified(false)
                .mfaEnabled(false)
                .failedLoginCount(0)
                .emailOtp(emailOtp)
                .emailOtpExpiresAt(otpExpiry)
                .phoneOtp(phoneOtp)
                .phoneOtpExpiresAt(phone != null ? otpExpiry : null)
                .build();

        user = userRepository.save(user);

        // Send OTP via notification service
        notificationService.sendEmailOtp(user.getEmail(), emailOtp);
        if (phone != null) {
            notificationService.sendSmsOtp(user.getPhoneNumber(), phoneOtp);
        }

        // Publish domain event
        identityEventProducer.publishUserRegistered(user.getId(), user.getEmail(), user.getPhoneNumber());

        return new RegisterResponse(user.getUuid(), "User registered successfully. Please verify your email.");
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        String email = request.email() != null ? request.email().trim().toLowerCase() : "";
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("Invalid email or password"));

        // Check Account Lockout
        if (user.getLockedUntil() != null) {
            if (LocalDateTime.now().isBefore(user.getLockedUntil())) {
                recordLoginAudit(user.getId(), "LOCKED", request.ipAddress(), request.deviceFingerprint(), "Account locked due to consecutive failed attempts");
                throw new BusinessException("Account is temporarily locked. Please try again later.");
            } else {
                user.setFailedLoginCount(0);
                user.setLockedUntil(null);
            }
        }

        // Verify Password
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int failed = (user.getFailedLoginCount() != null ? user.getFailedLoginCount() : 0) + 1;
            user.setFailedLoginCount(failed);
            if (failed >= MAX_FAILED_LOGIN_ATTEMPTS) {
                user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
                recordLoginAudit(user.getId(), "LOCKED", request.ipAddress(), request.deviceFingerprint(), "Maximum failed login attempts exceeded");
            } else {
                recordLoginAudit(user.getId(), "FAILED", request.ipAddress(), request.deviceFingerprint(), "Invalid credentials");
            }
            userRepository.save(user);
            throw new BusinessException("Invalid email or password");
        }

        // Verify Account Status
        if (!"ACTIVE".equalsIgnoreCase(user.getAccountStatus())) {
            recordLoginAudit(user.getId(), "FAILED", request.ipAddress(), request.deviceFingerprint(), "Account is not active");
            throw new BusinessException("Account is not active");
        }

        // Check MFA
        if (Boolean.TRUE.equals(user.getMfaEnabled())) {
            if (request.mfaCode() == null || request.mfaCode().isBlank()) {
                recordLoginAudit(user.getId(), "MFA_REQUIRED", request.ipAddress(), request.deviceFingerprint(), "MFA verification required");
                return new LoginResponse(
                        null,
                        null,
                        "Bearer",
                        0,
                        true,
                        "mfa-challenge-" + user.getUuid()
                );
            }
            if (!isOtpMatching(user.getMfaSecret(), request.mfaCode())) {
                recordLoginAudit(user.getId(), "FAILED", request.ipAddress(), request.deviceFingerprint(), "Invalid MFA code");
                throw new BusinessException("Invalid MFA code");
            }
        }

        // Reset failed login count and record login metadata
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(LocalDateTime.now());
        if (request.ipAddress() != null) {
            user.setLastLoginIp(request.ipAddress());
        }
        userRepository.save(user);

        UserPrincipal principal = buildUserPrincipal(user, Boolean.TRUE.equals(user.getMfaEnabled()));

        String accessToken = jwtTokenProvider.generateAccessToken(principal);
        String refreshToken = jwtTokenProvider.generateRefreshToken(principal);

        // Record User Session
        UserSessionEntity session = UserSessionEntity.builder()
                .userId(user.getId())
                .sessionToken(refreshToken)
                .ipAddress(request.ipAddress())
                .userAgent(request.deviceFingerprint())
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(7))
                .lastActivity(LocalDateTime.now())
                .build();
        userSessionRepository.save(session);

        // Record Audit & Publish Event
        recordLoginAudit(user.getId(), "SUCCESS", request.ipAddress(), request.deviceFingerprint(), null);
        identityEventProducer.publishUserLogin(user.getId(), request.ipAddress(), request.deviceFingerprint(), BigDecimal.ZERO);

        return new LoginResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiration() / 1000,
                false,
                null
        );
    }

    @Override
    public void verifyEmail(String email, String otp) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        UserEntity user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new BusinessException("Email is already verified");
        }

        if (user.getEmailOtpExpiresAt() != null && LocalDateTime.now().isAfter(user.getEmailOtpExpiresAt())) {
            throw new BusinessException("Invalid or expired OTP");
        }

        if (!isOtpMatching(user.getEmailOtp(), otp)) {
            throw new BusinessException("Invalid or expired OTP");
        }

        user.setEmailVerified(true);
        user.setEmailOtp(null);
        user.setEmailOtpExpiresAt(null);
        if ("PENDING".equalsIgnoreCase(user.getAccountStatus())) {
            user.setAccountStatus("ACTIVE");
        }
        userRepository.save(user);
        log.info("Email verified successfully for user: {}", normalizedEmail);
    }

    @Override
    public void verifyPhone(String phone, String otp) {
        String normalizedPhone = phone != null ? phone.trim() : "";
        UserEntity user = userRepository.findByPhoneNumber(normalizedPhone)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (Boolean.TRUE.equals(user.getPhoneVerified())) {
            throw new BusinessException("Phone is already verified");
        }

        if (user.getPhoneOtpExpiresAt() != null && LocalDateTime.now().isAfter(user.getPhoneOtpExpiresAt())) {
            throw new BusinessException("Invalid or expired OTP");
        }

        if (!isOtpMatching(user.getPhoneOtp(), otp)) {
            throw new BusinessException("Invalid or expired OTP");
        }

        user.setPhoneVerified(true);
        user.setPhoneOtp(null);
        user.setPhoneOtpExpiresAt(null);
        userRepository.save(user);
        log.info("Phone verified successfully for user: {}", normalizedPhone);
    }

    @Override
    public void enableMfa(String userId) {
        UserEntity user = userRepository.findByUuid(userId)
                .orElseThrow(() -> new BusinessException("User not found"));

        String mfaSecret = CryptoUtils.generateRandomToken(16);
        user.setMfaSecret(mfaSecret);
        user.setMfaEnabled(false);
        userRepository.save(user);
        log.info("MFA setup initiated for user: {}", userId);
    }

    @Override
    public void verifyMfa(String userId, String code) {
        UserEntity user = userRepository.findByUuid(userId)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (user.getMfaSecret() == null) {
            throw new BusinessException("MFA is not initiated for this user");
        }

        if (!isOtpMatching(user.getMfaSecret(), code)) {
            throw new BusinessException("Invalid MFA code");
        }

        user.setMfaEnabled(true);
        userRepository.save(user);
        log.info("MFA verified and activated successfully for user: {}", userId);
    }

    @Override
    public LoginResponse refreshToken(String refreshToken) {
        if (!jwtTokenProvider.validateToken(refreshToken)) {
            throw new BusinessException("Invalid refresh token");
        }

        String email = jwtTokenProvider.getUserIdFromToken(refreshToken);
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getAccountStatus())) {
            throw new BusinessException("Account is not active");
        }

        UserPrincipal principal = buildUserPrincipal(user, Boolean.TRUE.equals(user.getMfaEnabled()));

        String newAccessToken = jwtTokenProvider.generateAccessToken(principal);

        return new LoginResponse(
                newAccessToken,
                refreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiration() / 1000,
                false,
                null
        );
    }

    @Override
    public void logout(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        if (token != null) {
            userSessionRepository.findBySessionToken(token).ifPresent(session -> {
                session.setIsActive(false);
                userSessionRepository.save(session);
            });
        }
        log.info("Logout recorded for token reference: {}", token != null ? "active" : "null");
    }

    private boolean isOtpMatching(String storedOtp, String submittedOtp) {
        if (storedOtp == null || submittedOtp == null || storedOtp.isBlank() || submittedOtp.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                storedOtp.trim().getBytes(StandardCharsets.UTF_8),
                submittedOtp.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    private UserPrincipal buildUserPrincipal(UserEntity user, boolean mfaVerified) {
        Collection<SimpleGrantedAuthority> authorities = (user.getRoles() == null || user.getRoles().isBlank())
                ? List.of(new SimpleGrantedAuthority("ROLE_USER"))
                : Arrays.stream(user.getRoles().split(","))
                    .map(String::trim)
                    .filter(r -> !r.isEmpty())
                    .map(SimpleGrantedAuthority::new)
                    .toList();

        List<String> amr = mfaVerified ? List.of("pwd", "mfa") : List.of("pwd");

        return UserPrincipal.builder()
                .id(user.getId())
                .uuid(user.getUuid())
                .email(user.getEmail())
                .authorities(authorities)
                .kycTier(user.getKycStatus() != null ? user.getKycStatus() : "NONE")
                .amr(amr)
                .enabled(true)
                .build();
    }

    private String generateSecureNumericOtp() {
        int code = 100000 + SECURE_RANDOM.nextInt(900000);
        return String.valueOf(code);
    }

    private void recordLoginAudit(Long userId, String status, String ip, String device, String reason) {
        LoginAuditEntity audit = LoginAuditEntity.builder()
                .userId(userId)
                .loginStatus(status)
                .ipAddress(ip)
                .userAgent(device)
                .failureReason(reason)
                .riskScore(BigDecimal.ZERO)
                .createdAt(LocalDateTime.now())
                .build();
        loginAuditRepository.save(audit);
    }
}
