package org.oenexa.identity.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.util.CryptoUtils;
import org.oenexa.common.util.ValidationUtils;
import org.oenexa.identity.dto.request.LoginRequest;
import org.oenexa.identity.dto.request.RegisterRequest;
import org.oenexa.identity.dto.response.LoginResponse;
import org.oenexa.identity.dto.response.RegisterResponse;
import org.oenexa.identity.entity.UserEntity;
import org.oenexa.identity.kafka.producer.IdentityEventProducer;
import org.oenexa.identity.repository.LoginAuditRepository;
import org.oenexa.identity.repository.UserRepository;
import org.oenexa.identity.repository.UserSessionRepository;
import org.oenexa.identity.service.AuthService;
import org.oenexa.identity.service.NotificationService;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Value("${oenexa.identity.max-failed-login-attempts:5}")
    private int maxFailedLoginAttempts = 5;

    @Value("${oenexa.identity.lockout-minutes:15}")
    private int lockoutMinutes = 15;

    @Value("${oenexa.identity.otp-expiry-minutes:15}")
    private int otpExpiryMinutes = 15;

    @Value("${oenexa.identity.fallback-ip:UNKNOWN}")
    private String fallbackIp = "UNKNOWN";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final IdentityEventProducer identityEventProducer;
    private final IdentityMfaAndSessionService sessionMfaService;

    public AuthServiceImpl(
            UserRepository userRepository,
            LoginAuditRepository loginAuditRepository,
            UserSessionRepository userSessionRepository,
            PasswordEncoder passwordEncoder,
            NotificationService notificationService,
            JwtTokenProvider jwtTokenProvider,
            JwtProperties jwtProperties,
            IdentityEventProducer identityEventProducer
    ) {
        this(userRepository, passwordEncoder, notificationService, jwtTokenProvider, jwtProperties,
                identityEventProducer,
                new IdentityMfaAndSessionService(userRepository, loginAuditRepository, userSessionRepository, jwtProperties));
    }

    @Autowired
    public AuthServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            NotificationService notificationService,
            JwtTokenProvider jwtTokenProvider,
            JwtProperties jwtProperties,
            IdentityEventProducer identityEventProducer,
            IdentityMfaAndSessionService sessionMfaService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtProperties = jwtProperties;
        this.identityEventProducer = identityEventProducer;
        this.sessionMfaService = sessionMfaService;
    }

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (!ValidationUtils.isValidEmail(request.email())) {
            throw new BusinessException("Invalid email format");
        }
        if (!ValidationUtils.isStrongPassword(request.password())) {
            throw new BusinessException("Password must be at least 8 characters long and contain at least one uppercase letter, one lowercase letter, one number, and one special character");
        }
        if (userRepository.existsByEmail(request.email())) {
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
        String phoneOtp = phone != null ? generateSecureNumericOtp() : null;
        LocalDateTime now = LocalDateTime.now();

        UserEntity user = UserEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .firstName(request.firstName() != null ? request.firstName().trim() : "")
                .lastName(request.lastName() != null ? request.lastName().trim() : "")
                .email(request.email().trim().toLowerCase())
                .phoneNumber(phone)
                .passwordHash(passwordEncoder.encode(request.password()))
                .roles("ROLE_USER")
                .emailVerified(false)
                .phoneVerified(false)
                .mfaEnabled(false)
                .emailOtp(emailOtp)
                .emailOtpExpiresAt(now.plusMinutes(otpExpiryMinutes))
                .phoneOtp(phoneOtp)
                .phoneOtpExpiresAt(phone != null ? now.plusMinutes(otpExpiryMinutes) : null)
                .kycStatus("NONE")
                .accountStatus("ACTIVE")
                .accountTier("BASIC")
                .failedLoginCount(0)
                .build();

        UserEntity saved = userRepository.save(user);
        notificationService.sendEmailOtp(saved.getEmail(), emailOtp);
        if (phone != null) {
            notificationService.sendSmsOtp(saved.getPhoneNumber(), phoneOtp);
        }
        identityEventProducer.publishUserRegistered(saved.getId(), saved.getEmail(), saved.getPhoneNumber());
        log.info("Registered new user: {}", saved.getUuid());
        return new RegisterResponse(saved.getUuid(), "User registered successfully");
    }

    @Override
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResponse login(LoginRequest request) {
        UserEntity user = userRepository.findByEmail(request.email() != null ? request.email().trim().toLowerCase() : null)
                .orElseThrow(() -> new BusinessException("Invalid email or password"));

        if (user.getLockedUntil() != null) {
            if (user.getLockedUntil().isAfter(LocalDateTime.now())) {
                sessionMfaService.recordLoginAudit(user.getId(), "LOCKED", request.ipAddress(),
                        request.deviceFingerprint(), "Account locked due to consecutive failed attempts");
                throw new BusinessException("Account is temporarily locked. Please try again later.");
            }
            user.setLockedUntil(null);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int fails = (user.getFailedLoginCount() == null ? 0 : user.getFailedLoginCount()) + 1;
            user.setFailedLoginCount(fails);
            if (fails >= maxFailedLoginAttempts) {
                user.setLockedUntil(LocalDateTime.now().plusMinutes(lockoutMinutes));
                sessionMfaService.recordLoginAudit(user.getId(), "LOCKED", request.ipAddress(),
                        request.deviceFingerprint(), "Max failed login attempts reached");
            } else {
                sessionMfaService.recordLoginAudit(user.getId(), "FAILED_PASSWORD", request.ipAddress(),
                        request.deviceFingerprint(), "Invalid password");
            }
            userRepository.save(user);
            throw new BusinessException("Invalid email or password");
        }

        if (!"ACTIVE".equalsIgnoreCase(user.getAccountStatus())) {
            sessionMfaService.recordLoginAudit(user.getId(), "DENIED", request.ipAddress(),
                    request.deviceFingerprint(), "Account is not active");
            throw new BusinessException("Account is not active");
        }

        boolean mfaVerified = false;
        if (Boolean.TRUE.equals(user.getMfaEnabled())) {
            if (request.mfaCode() == null || request.mfaCode().isBlank()) {
                sessionMfaService.recordLoginAudit(user.getId(), "MFA_REQUIRED", request.ipAddress(),
                        request.deviceFingerprint(), null);
                return new LoginResponse(null, null, "Bearer", 0, true, "mfa-challenge-" + UUID.randomUUID());
            }
            if (!sessionMfaService.verifyTotpCode(user.getMfaSecret(), request.mfaCode())) {
                sessionMfaService.recordLoginAudit(user.getId(), "FAILED_MFA", request.ipAddress(),
                        request.deviceFingerprint(), "Invalid MFA code");
                throw new BusinessException("Invalid MFA code");
            }
            mfaVerified = true;
        }

        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(LocalDateTime.now());
        user.setLastLoginIp(request.ipAddress() != null && !request.ipAddress().isBlank() ? request.ipAddress() : fallbackIp);
        userRepository.save(user);

        UserPrincipal principal = sessionMfaService.buildUserPrincipal(user, mfaVerified);
        String accessToken = jwtTokenProvider.generateAccessToken(principal);
        String refreshToken = jwtTokenProvider.generateRefreshToken(principal);

        sessionMfaService.createSession(user, request, refreshToken);
        sessionMfaService.recordLoginAudit(user.getId(), "SUCCESS", request.ipAddress(),
                request.deviceFingerprint(), null);
        identityEventProducer.publishUserLogin(user.getId(), request.ipAddress(),
                request.deviceFingerprint(), BigDecimal.ZERO);

        return new LoginResponse(accessToken, refreshToken, "Bearer", jwtProperties.getAccessTokenExpiration() / 1000);
    }

    @Override
    @Transactional
    public void verifyEmail(String email, String otp) {
        UserEntity user = userRepository.findByEmail(email != null ? email.trim().toLowerCase() : null)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new BusinessException("Email is already verified");
        }
        if (user.getEmailOtpExpiresAt() != null && LocalDateTime.now().isAfter(user.getEmailOtpExpiresAt())) {
            throw new BusinessException("Verification OTP has expired");
        }
        if (!CryptoUtils.constantTimeEquals(user.getEmailOtp(), otp)) {
            throw new BusinessException("Invalid verification OTP");
        }

        user.setEmailVerified(true);
        user.setEmailOtp(null);
        user.setEmailOtpExpiresAt(null);
        if ("PENDING".equalsIgnoreCase(user.getAccountStatus())) {
            user.setAccountStatus("ACTIVE");
        }
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void verifyPhone(String phone, String otp) {
        UserEntity user = userRepository.findByPhoneNumber(phone)
                .orElseThrow(() -> new BusinessException("Phone number not registered"));

        if (Boolean.TRUE.equals(user.getPhoneVerified())) {
            throw new BusinessException("Phone is already verified");
        }
        if (user.getPhoneOtpExpiresAt() != null && LocalDateTime.now().isAfter(user.getPhoneOtpExpiresAt())) {
            throw new BusinessException("Verification OTP has expired");
        }
        if (!CryptoUtils.constantTimeEquals(user.getPhoneOtp(), otp)) {
            throw new BusinessException("Invalid verification OTP");
        }

        user.setPhoneVerified(true);
        user.setPhoneOtp(null);
        user.setPhoneOtpExpiresAt(null);
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void enableMfa(String userId) {
        sessionMfaService.enableMfa(userId);
    }

    @Override
    @Transactional
    public void verifyMfa(String userId, String code) {
        sessionMfaService.verifyMfa(userId, code);
    }

    @Override
    public LoginResponse refreshToken(String refreshToken) {
        if (!jwtTokenProvider.validateToken(refreshToken) || !sessionMfaService.isSessionActive(refreshToken)) {
            throw new BusinessException("Invalid refresh token");
        }
        String email = jwtTokenProvider.getUserIdFromToken(refreshToken);
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (!"ACTIVE".equalsIgnoreCase(user.getAccountStatus())) {
            throw new BusinessException("Account is not active");
        }

        UserPrincipal principal = sessionMfaService.buildUserPrincipal(user, Boolean.TRUE.equals(user.getMfaEnabled()));
        String newAccessToken = jwtTokenProvider.generateAccessToken(principal);
        return new LoginResponse(newAccessToken, refreshToken, "Bearer", jwtProperties.getAccessTokenExpiration() / 1000);
    }

    @Override
    @Transactional
    public void logout(String token) {
        sessionMfaService.deactivateSession(token);
        log.info("Session logged out: {}", token != null ? "active" : "null");
    }

    private String generateSecureNumericOtp() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }
}
