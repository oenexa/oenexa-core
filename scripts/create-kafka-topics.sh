#!/usr/bin/env bash
set -euo pipefail

# Provision all canonical OENEXA ecosystem Kafka topics + .dlq dead-letter topics.
# Usage:
#   KAFKA_BOOTSTRAP=localhost:9092 ./scripts/create-kafka-topics.sh
# Or inside a broker container:
#   KAFKA_CONTAINER=oenexa-kafka ./scripts/create-kafka-topics.sh

KAFKA_BOOTSTRAP="${KAFKA_BOOTSTRAP:-localhost:9092}"
KAFKA_PARTITIONS="${KAFKA_PARTITIONS:-6}"
KAFKA_REPLICATION="${KAFKA_REPLICATION:-1}"
KAFKA_CONTAINER="${KAFKA_CONTAINER:-}"

CANONICAL_TOPICS=(
  "identity.user.registered"
  "identity.user.suspended"
  "identity.mfa.changed"
  "security.session.revoked"
  "kyc.started"
  "kyc.submitted"
  "kyc.approved"
  "kyc.rejected"
  "kyc.tier.changed"
  "aml.alert.created"
  "compliance.sar.filed"
  "asset.created"
  "asset.updated"
  "asset.network.configured"
  "asset.fees.configured"
  "asset.status.changed"
  "wallet.address.generated"
  "chain.deposit.confirmed"
  "chain.withdrawal.broadcast"
  "chain.block.finalized"
  "payment.authorized"
  "payment.captured"
  "payment.failed"
  "ledger.entry.posted"
  "oengo.order.placed"
  "oengo.order.dispatched"
  "oengo.order.delivered"
  "oengo.merchant.settled"
  "ai.scan.completed"
  "ai.security.finding.detected"
  "ai.usage.metered"
  "notification.dispatch"
  "audit.events"
)

run_kafka_topics() {
  if [[ -n "$KAFKA_CONTAINER" ]]; then
    docker exec "$KAFKA_CONTAINER" kafka-topics "$@"
  else
    kafka-topics "$@"
  fi
}

create_topic() {
  local topic="$1"
  echo "Provisioning topic: ${topic} (partitions=${KAFKA_PARTITIONS}, replication=${KAFKA_REPLICATION})"
  run_kafka_topics \
    --bootstrap-server "$KAFKA_BOOTSTRAP" \
    --create \
    --if-not-exists \
    --topic "$topic" \
    --partitions "$KAFKA_PARTITIONS" \
    --replication-factor "$KAFKA_REPLICATION"
}

for topic in "${CANONICAL_TOPICS[@]}"; do
  create_topic "$topic"
  create_topic "${topic}.dlq"
done

echo "All canonical OENEXA Kafka topics and DLQs provisioned."
