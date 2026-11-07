package org.oenexa.withdrawal.service;

import org.oenexa.withdrawal.dto.*;

import java.util.List;

public interface WithdrawalService {
    WithdrawalResponseDto requestWithdrawal(RequestWithdrawalDto request);
    WithdrawalResponseDto adminReview(String withdrawalId, AdminReviewWithdrawalRequest request);
    WithdrawalResponseDto getWithdrawal(String withdrawalId);
    List<WithdrawalResponseDto> getUserWithdrawals(String userId);
    List<WithdrawalResponseDto> getPendingApprovals();

    WhitelistResponseDto addWhitelist(AddWhitelistRequest request);
    List<WhitelistResponseDto> getUserWhitelists(String userId);
    void deleteWhitelist(String whitelistId);
}
