package org.oenexa.wallet.service;

import org.oenexa.security.pqc.NodeRpcPqcSignatureVerifier;
import org.oenexa.security.pqc.PqcWalletAddressVerifier;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.PqcSignatureVerifier;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.VerifiedWalletBinding;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.WalletBindingChallenge;
import org.oenexa.wallet.entity.PqcWalletBindingEntity;
import org.oenexa.wallet.repository.PqcWalletBindingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Orchestrates Phase PQC-1 ML-DSA-65 proof-of-possession wallet binding challenges
 * and persists verified canonical ONXC native addresses in {@code pqc_wallet_bindings}.
 */
@Service
public class PqcWalletBindingService {

    private static final Logger log = LoggerFactory.getLogger(PqcWalletBindingService.class);
    private static final Duration CHALLENGE_TTL = Duration.ofMinutes(5);
    private static final String VERIFIED = "VERIFIED";
    private final PqcWalletBindingRepository bindingRepository;
    private final PqcWalletBindingChallengeService challengeService;
    private final PqcSignatureVerifier signatureVerifier;
    private final PqcBindingApproval approval;

    @Autowired
    public PqcWalletBindingService(
            PqcWalletBindingRepository bindingRepository,
            PqcWalletBindingChallengeService.ChallengeStore store,
            PqcBindingApproval approval,
            @Value("${oenexa.node.rpc.url:http://127.0.0.1:8545}") String nodeRpcUrl
    ) {
        this(bindingRepository, new PqcWalletBindingChallengeService(Clock.systemUTC(), CHALLENGE_TTL, store),
                new NodeRpcPqcSignatureVerifier(nodeRpcUrl), approval);
    }

    PqcWalletBindingService(
            PqcWalletBindingRepository bindingRepository,
            PqcWalletBindingChallengeService challengeService,
            PqcSignatureVerifier signatureVerifier,
            PqcBindingApproval approval
    ) {
        this.bindingRepository = Objects.requireNonNull(bindingRepository, "bindingRepository is required");
        this.challengeService = Objects.requireNonNull(challengeService, "challengeService is required");
        this.signatureVerifier = Objects.requireNonNull(signatureVerifier, "signatureVerifier is required");
        this.approval = Objects.requireNonNull(approval, "approval is required");
    }

    public record IssueBindingChallengeRequest(
            String userId,
            String publicKeyHex,
            String canonicalAddress,
            String algorithm,
            String bindingVersion
    ) {}

    public record VerifyBindingRequest(
            String challengeId,
            String userId,
            String publicKeyHex,
            String signatureHex
    ) {}

    public record PqcBindingResponse(
            Long id,
            String userId,
            String canonicalAddress,
            String publicKeyFingerprint,
            String algorithm,
            String bindingVersion,
            String status,
            Instant verifiedAt
    ) {}

    public WalletBindingChallenge issueChallenge(IssueBindingChallengeRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("IssueBindingChallengeRequest is required");
        }
        String alg = (request.algorithm() == null || request.algorithm().isBlank())
                ? PqcWalletAddressVerifier.ML_DSA_65 : request.algorithm().trim();
        String ver = (request.bindingVersion() == null || request.bindingVersion().isBlank())
                ? PqcWalletAddressVerifier.BINDING_VERSION_V1 : request.bindingVersion().trim();

        PqcWalletAddressVerifier.verifyAddressBinding(request.publicKeyHex(), request.canonicalAddress(), alg, ver);
        String evaluation = approval.requireApproval(request.userId(), request.canonicalAddress());
        if (bindingRepository.existsByCanonicalAddress(request.canonicalAddress())) {
            throw new IllegalStateException("ONXC canonical address is already bound");
        }
        WalletBindingChallenge challenge = challengeService.issueChallenge(
                request.userId(), request.publicKeyHex(), request.canonicalAddress(), alg, ver);
        log.info("event=PQC_CHALLENGE_ISSUED challengeId={} expiresAt={} evaluationId={}",
                challenge.challengeId(), challenge.expiresAt(), evaluation);
        return challenge;
    }

    // The challenge claim must commit before contacting the node. Save the verified result in
    // a separate repository transaction so a proof failure or unique-key race cannot undo it.
    public PqcBindingResponse verifyAndPersistBinding(VerifyBindingRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("VerifyBindingRequest is required");
        }
        VerifiedWalletBinding verified = challengeService.verifyAndConsumeChallenge(
                request.challengeId(),
                request.userId(),
                request.signatureHex(),
                signatureVerifier
        );

        if (request.publicKeyHex() != null && !PqcWalletAddressVerifier.hasMatchingAddressBinding(
                request.publicKeyHex(), verified.canonicalAddress(), verified.algorithm(), verified.bindingVersion())) {
            throw new SecurityException("Public key does not match the verified challenge");
        }
        if (bindingRepository.existsByCanonicalAddress(verified.canonicalAddress())) {
            throw new IllegalStateException("ONXC canonical address is already bound");
        }

        String evaluation = approval.requireApproval(verified.ownerUserId(), verified.canonicalAddress());
        challengeService.requireFresh(verified);
        Instant now = Instant.now();
        PqcWalletBindingEntity entity = PqcWalletBindingEntity.builder()
                .userId(verified.ownerUserId())
                .canonicalAddress(verified.canonicalAddress())
                .publicKeyHex(verified.publicKeyHex())
                .publicKeyFingerprint(verified.publicKeyFingerprint())
                .algorithm(verified.algorithm())
                .bindingVersion(verified.bindingVersion())
                .challengeId(verified.challengeId())
                .status(VERIFIED)
                .verifiedAt(verified.verifiedAt())
                .createdAt(now)
                .build();

        PqcWalletBindingEntity saved = bindingRepository.saveAndFlush(entity);
        log.info("event=PQC_BINDING_VERIFIED challengeId={} bindingId={} evaluationId={}",
                verified.challengeId(), saved.getId(), evaluation);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PqcBindingResponse> getUserBindings(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId is required");
        }
        return bindingRepository.findByUserIdOrderByVerifiedAtDesc(userId.trim()).stream()
                .map(PqcWalletBindingService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isVerifiedNativeBinding(String canonicalAddress) {
        if (!PqcWalletAddressVerifier.isCanonicalAddress(canonicalAddress)) {
            return false;
        }
        return bindingRepository.findByCanonicalAddressAndStatus(canonicalAddress, VERIFIED).isPresent();
    }

    private static PqcBindingResponse toResponse(PqcWalletBindingEntity e) {
        return new PqcBindingResponse(
                e.getId(),
                e.getUserId(),
                e.getCanonicalAddress(),
                e.getPublicKeyFingerprint(),
                e.getAlgorithm(),
                e.getBindingVersion(),
                e.getStatus(),
                e.getVerifiedAt()
        );
    }
}
