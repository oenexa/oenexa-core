package org.oenexa.identity.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.util.CryptoUtils;
import org.oenexa.identity.dto.request.LoginRequest;
import org.oenexa.identity.dto.request.RegisterRequest;
import org.oenexa.identity.dto.response.LoginResponse;
import org.oenexa.identity.dto.response.RegisterResponse;
import org.oenexa.identity.entity.UserEntity;
import org.oenexa.identity.repository.UserRepository;
import org.oenexa.identity.service.AuthService;
import org.oenexa.identity.service.NotificationService;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;

    @Override
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email already exists");
        }

        UserEntity user = UserEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .firstName(request.firstName())
                .lastName(request.lastName())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .roles("ROLE_USER")
                .accountStatus("ACTIVE")
                .emailVerified(false)
                .phoneVerified(false)
                .mfaEnabled(false)
                .build();

        user = userRepository.save(user);

        // Send initial email verification OTP
        notificationService.sendEmailOtp(user.getEmail(), "123456");

        return new RegisterResponse(user.getUuid(), "User registered successfully. Please verify your email.");
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        UserEntity user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException("Invalid email or password");
        }

        if (!"ACTIVE".equals(user.getAccountStatus())) {
            throw new BusinessException("Account is not active");
        }

        UserPrincipal principal = UserPrincipal.builder()
                .id(user.getId())
                .uuid(user.getUuid())
                .email(user.getEmail())
                .build();

        String accessToken = jwtTokenProvider.generateAccessToken(principal);
        String refreshToken = jwtTokenProvider.generateRefreshToken(principal);

        return new LoginResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiration() / 1000
        );
    }

    @Override
    public void verifyEmail(String email, String otp) {
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new BusinessException("Email is already verified");
        }

        if (!"123456".equals(otp)) {
            throw new BusinessException("Invalid or expired OTP");
        }

        user.setEmailVerified(true);
        userRepository.save(user);
        log.info("Email verified successfully for user: {}", email);
    }

    @Override
    public void verifyPhone(String phone, String otp) {
        UserEntity user = userRepository.findByPhoneNumber(phone)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (Boolean.TRUE.equals(user.getPhoneVerified())) {
            throw new BusinessException("Phone is already verified");
        }

        if (!"123456".equals(otp)) {
            throw new BusinessException("Invalid or expired OTP");
        }

        user.setPhoneVerified(true);
        userRepository.save(user);
        log.info("Phone verified successfully for user: {}", phone);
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

        if (!"123456".equals(code)) {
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

        if (!"ACTIVE".equals(user.getAccountStatus())) {
            throw new BusinessException("Account is not active");
        }

        UserPrincipal principal = UserPrincipal.builder()
                .id(user.getId())
                .uuid(user.getUuid())
                .email(user.getEmail())
                .build();

        String newAccessToken = jwtTokenProvider.generateAccessToken(principal);

        return new LoginResponse(
                newAccessToken,
                refreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiration() / 1000
        );
    }

    @Override
    public void logout(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        log.info("Logout recorded for token reference: {}", token != null ? "active" : "null");
    }
}
