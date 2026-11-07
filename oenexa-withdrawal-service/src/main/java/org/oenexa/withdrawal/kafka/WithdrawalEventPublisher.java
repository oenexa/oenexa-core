package org.oenexa.withdrawal.kafka;

import org.oenexa.withdrawal.dto.WithdrawalResponseDto;

public interface WithdrawalEventPublisher {
    void publishWithdrawalRequested(WithdrawalResponseDto withdrawal);
    void publishWithdrawalApproved(WithdrawalResponseDto withdrawal);
    void publishWithdrawalBroadcasted(WithdrawalResponseDto withdrawal);
    void publishWithdrawalCompleted(WithdrawalResponseDto withdrawal);
    void publishWithdrawalRejected(WithdrawalResponseDto withdrawal);
}
