package org.oenexa.admin.service;

import org.oenexa.admin.dto.AdminUserResponse;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.constant.AccountTier;

import java.util.List;

public interface AdminUserService {
    AdminUserResponse registerOrSyncUser(String userId, String email, AccountTier tier);
    AdminUserResponse updateAccountStatus(String userId, AccountStatus status, String reason, String operatorId);
    AdminUserResponse updateAccountTier(String userId, AccountTier tier, String operatorId);
    AdminUserResponse getUser(String userId);
    List<AdminUserResponse> listUsers();
}
