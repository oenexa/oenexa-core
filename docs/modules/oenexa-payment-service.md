# oenexa-payment-service — Payment records

**Module type** Java service

## Responsibility

Tracks payment initiation, capture, refunds and fee calculations.

## How it works

1. initiatePayment checks an optional reference for an existing payment, builds a payment entity and saves it.
2. The service publishes lifecycle events through its Kafka collaborator when available. Capture and refund methods update the payment workflow.
3. calculateFeeDetails returns the amount, calculated fee, effective rate and total charged. Card fees use a configurable rate.

## Dependencies and behavior

Uses PaymentRepository and an optional KafkaTemplate. A stored lifecycle state is not evidence that an external provider completed a payment.

## Code references

- [PaymentServiceImpl.java](../../oenexa-payment-service/src/main/java/org/oenexa/payment/service/impl/PaymentServiceImpl.java)
- [PaymentController.java](../../oenexa-payment-service/src/main/java/org/oenexa/payment/controller/PaymentController.java)

[Module index](README.md)

