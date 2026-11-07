package org.oenexa.withdrawal.kafka;

import org.oenexa.withdrawal.dto.WithdrawalResponseDto;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("test")
@Primary
public class FakeWithdrawalEventPublisher implements WithdrawalEventPublisher {

    private final List<String> publishedEvents = new ArrayList<>();

    @Override
    public void publishWithdrawalRequested(WithdrawalResponseDto withdrawal) {
        publishedEvents.add("withdrawal.requested:" + withdrawal.id() + ":" + withdrawal.status());
    }

    @Override
    public void publishWithdrawalApproved(WithdrawalResponseDto withdrawal) {
        publishedEvents.add("withdrawal.approved:" + withdrawal.id());
    }

    @Override
    public void publishWithdrawalBroadcasted(WithdrawalResponseDto withdrawal) {
        publishedEvents.add("withdrawal.broadcasted:" + withdrawal.id() + ":" + withdrawal.txHash());
    }

    @Override
    public void publishWithdrawalCompleted(WithdrawalResponseDto withdrawal) {
        publishedEvents.add("withdrawal.confirmed:" + withdrawal.id());
    }

    @Override
    public void publishWithdrawalRejected(WithdrawalResponseDto withdrawal) {
        publishedEvents.add("withdrawal.rejected:" + withdrawal.id() + ":" + withdrawal.rejectionReason());
    }

    public List<String> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
