package org.oenexa.admin.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.admin.dto.AdminUserResponse;
import org.oenexa.admin.service.AdminUserService;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.constant.AccountTier;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Administrative user lifecycle, suspension, and tier-governance service.
 */
@Slf4j
@Service
public class AdminUserServiceImpl implements AdminUserService {

    private final Map<String, AdminUserResponse> userDirectory = new ConcurrentHashMap<>();

    @Override
    public AdminUserResponse registerOrSyncUser(String userId, String email, AccountTier tier) {
        if (userId == null || userId.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("userId and email must not be blank");
        }
        AdminUserResponse entry = new AdminUserResponse(
                userId.trim(),
                email.trim(),
                AccountStatus.ACTIVE,
                tier != null ? tier : AccountTier.BASIC,
                "SYNCED",
                "SYSTEM",
                Instant.now()
        );
        userDirectory.put(entry.userId(), entry);
        return entry;
    }

    @Override
    public AdminUserResponse updateAccountStatus(String userId, AccountStatus status, String reason, String operatorId) {
        if (status == null || operatorId == null || operatorId.isBlank()) {
            throw new IllegalArgumentException("status and operatorId are required");
        }
        AdminUserResponse current = getUser(userId);
        AdminUserResponse updated = new AdminUserResponse(
                current.userId(),
                current.email(),
                status,
                current.tier(),
                (reason != null && !reason.isBlank()) ? reason.trim() : "ADMIN_ACTION",
                operatorId.trim(),
                Instant.now()
        );
        userDirectory.put(current.userId(), updated);
        log.info("Admin updated user status: userId={}, status={}, by={}", current.userId(), status, operatorId);
        return updated;
    }

    @Override
    public AdminUserResponse updateAccountTier(String userId, AccountTier tier, String operatorId) {
        if (tier == null || operatorId == null || operatorId.isBlank()) {
            throw new IllegalArgumentException("tier and operatorId are required");
        }
        AdminUserResponse current = getUser(userId);
        AdminUserResponse updated = new AdminUserResponse(
                current.userId(),
                current.email(),
                current.status(),
                tier,
                "TIER_UPDATED",
                operatorId.trim(),
                Instant.now()
        );
        userDirectory.put(current.userId(), updated);
        return updated;
    }

    @Override
    public AdminUserResponse getUser(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        AdminUserResponse user = userDirectory.get(userId.trim());
        if (user == null) {
            throw new ResourceNotFoundException("User", "userId", userId);
        }
        return user;
    }

    @Override
    public List<AdminUserResponse> listUsers() {
        return List.copyOf(userDirectory.values());
    }
}
