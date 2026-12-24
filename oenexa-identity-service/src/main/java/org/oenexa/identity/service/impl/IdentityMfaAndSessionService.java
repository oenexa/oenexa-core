package org.oenexa.identity.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.util.TotpUtils;
import org.oenexa.identity.dto.request.LoginRequest;
import org.oenexa.identity.entity.LoginAuditEntity;
import org.oenexa.identity.entity.UserEntity;
import org.oenexa.identity.entity.UserSessionEntity;
import org.oenexa.identity.repository.LoginAuditRepository;
import org.oenexa.identity.repository.UserRepository;
import org.oenexa.identity.repository.UserSessionRepository;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Manages RFC 6238 TOTP MFA enrollment/verification, UserPrincipal assembly, login audits, and session lifecycle.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityMfaAndSessionService {

    private final UserRepository userRepository;
    private final LoginAuditRepository loginAuditRepository;
    private final UserSessionRepository userSessionRepository;
    private final JwtProperties jwtProperties;

    @Value("${oenexa.identity.fallback-ip:UNKNOWN}")
    private String fallbackIp = "UNKNOWN";

    public void enableMfa(String userId) {
        UserEntity user = userRepository.findByUuid(userId)
                .orElseThrow(() -> new BusinessException("User not found"));

        String secret = TotpUtils.generateBase32Secret();
        user.setMfaSecret(secret);
        userRepository.save(user);
        log.info("MFA TOTP setup initiated for user: {}", userId);
    }

    public void verifyMfa(String userId, String code) {
        UserEntity user = userRepository.findByUuid(userId)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (user.getMfaSecret() == null || user.getMfaSecret().isBlank()) {
            throw new BusinessException("MFA is not initiated for this user");
        }
        if (!verifyTotpCode(user.getMfaSecret(), code)) {
            throw new BusinessException("Invalid MFA code");
        }

        user.setMfaEnabled(true);
        userRepository.save(user);
        log.info("MFA verified and enabled for user: {}", userId);
    }

    public boolean verifyTotpCode(String base32Secret, String code) {
        return TotpUtils.verifyTotp(base32Secret, code, Instant.now().getEpochSecond());
    }

    public UserPrincipal buildUserPrincipal(UserEntity user, boolean mfaVerified) {
        List<SimpleGrantedAuthority> authorities = parseAuthorities(user.getRoles());
        List<String> amr = mfaVerified ? List.of("pwd", "mfa") : List.of("pwd");
        AccountStatus status = parseAccountStatus(user.getAccountStatus());

        return UserPrincipal.builder()
                .id(user.getId())
                .uuid(user.getUuid())
                .email(user.getEmail())
                .authorities(authorities)
                .kycTier(user.getAccountTier() != null ? user.getAccountTier() : "TIER0")
                .amr(amr)
                .enabled(true)
                .status(status)
                .build();
    }

    public void createSession(UserEntity user, LoginRequest request, String refreshToken) {
        UserSessionEntity session = UserSessionEntity.builder()
                .userId(user.getId())
                .sessionToken(refreshToken)
                .ipAddress(request.ipAddress() != null && !request.ipAddress().isBlank() ? request.ipAddress() : fallbackIp)
                .deviceId(1L)
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusSeconds(jwtProperties.getRefreshTokenExpiration() / 1000))
                .lastActivity(LocalDateTime.now())
                .build();
        userSessionRepository.save(session);
    }

    public boolean isSessionActive(String refreshToken) {
        Optional<UserSessionEntity> sessionOpt = userSessionRepository.findBySessionToken(refreshToken);
        return sessionOpt.map(s -> Boolean.TRUE.equals(s.getIsActive())).orElse(true);
    }

    public void deactivateSession(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String rawToken = token.startsWith("Bearer ") ? token.substring(7) : token;
        userSessionRepository.findBySessionToken(rawToken).ifPresent(session -> {
            session.setIsActive(false);
            userSessionRepository.save(session);
        });
    }

    public void recordLoginAudit(Long userId, String status, String ipAddress, String deviceFingerprint, String failureReason) {
        loginAuditRepository.save(LoginAuditEntity.builder()
                .userId(userId)
                .loginStatus(status)
                .ipAddress(ipAddress != null ? ipAddress : "unknown")
                .userAgent(deviceFingerprint != null ? deviceFingerprint : "unknown")
                .failureReason(failureReason)
                .createdAt(LocalDateTime.now())
                .build());
    }

    private static List<SimpleGrantedAuthority> parseAuthorities(String rolesCsv) {
        if (rolesCsv == null || rolesCsv.isBlank()) {
            return List.of(new SimpleGrantedAuthority("ROLE_USER"));
        }
        List<SimpleGrantedAuthority> parsed = Arrays.stream(rolesCsv.split(","))
                .map(String::trim)
                .filter(r -> !r.isBlank())
                .map(SimpleGrantedAuthority::new)
                .toList();
        return parsed.isEmpty() ? List.of(new SimpleGrantedAuthority("ROLE_USER")) : parsed;
    }

    private static AccountStatus parseAccountStatus(String accountStatus) {
        if ("LOCKED".equalsIgnoreCase(accountStatus)) {
            return AccountStatus.LOCKED;
        }
        if ("SUSPENDED".equalsIgnoreCase(accountStatus)) {
            return AccountStatus.SUSPENDED;
        }
        if ("CLOSED".equalsIgnoreCase(accountStatus)) {
            return AccountStatus.CLOSED;
        }
        return AccountStatus.ACTIVE;
    }
}
