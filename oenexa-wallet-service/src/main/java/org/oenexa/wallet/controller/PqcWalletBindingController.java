package org.oenexa.wallet.controller;

import org.oenexa.security.pqc.PqcWalletBindingChallengeService.WalletBindingChallenge;
import org.oenexa.wallet.security.JwtAuthenticationFilter.WalletAuthenticationDetails;
import org.oenexa.wallet.service.PqcWalletBindingService;
import org.oenexa.wallet.service.PqcWalletBindingService.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for Phase PQC-1 ML-DSA-65 proof-of-possession native ONXC wallet bindings.
 */
@RestController
@RequestMapping("/api/v1/wallets/pqc")
public class PqcWalletBindingController {

    private static final Logger log = LoggerFactory.getLogger(PqcWalletBindingController.class);
    private final PqcWalletBindingService pqcWalletBindingService;

    public PqcWalletBindingController(PqcWalletBindingService pqcWalletBindingService) {
        this.pqcWalletBindingService = pqcWalletBindingService;
    }

    @PostMapping("/challenge")
    public ResponseEntity<Object> issueChallenge(@RequestBody IssueBindingChallengeRequest request,
                                                 Authentication authentication) {
        requireOwner(authentication, request.userId());
        WalletBindingChallenge challenge = pqcWalletBindingService.issueChallenge(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", challenge));
    }

    @PostMapping("/verify")
    public ResponseEntity<Object> verifyBinding(@RequestBody VerifyBindingRequest request,
                                                Authentication authentication) {
        requireOwner(authentication, request.userId());
        PqcBindingResponse response = pqcWalletBindingService.verifyAndPersistBinding(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", response));
    }

    @GetMapping("/bindings")
    public ResponseEntity<Object> listBindings(@RequestParam String userId, Authentication authentication) {
        requireOwner(authentication, userId);
        List<PqcBindingResponse> bindings = pqcWalletBindingService.getUserBindings(userId);
        return ResponseEntity.ok(Map.of("success", true, "data", bindings, "total", bindings.size()));
    }

    private static void requireOwner(Authentication authentication, String requestedUserId) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getDetails() instanceof WalletAuthenticationDetails identity)
                || !identity.subjectUuid().equals(requestedUserId)) {
            throw new SecurityException("Wallet owner authentication required");
        }
    }

    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Map<String, Object> forbidden() {
        log.warn("event=PQC_WALLET_BINDING_REJECTED reason=owner_or_proof_invalid");
        return Map.of("success", false, "message", "Wallet binding access or proof denied");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> invalidRequest() {
        return Map.of("success", false, "message", "Invalid wallet binding request");
    }

    @ExceptionHandler({IllegalStateException.class, org.springframework.dao.DataIntegrityViolationException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, Object> conflict() {
        log.warn("event=PQC_WALLET_BINDING_REJECTED reason=challenge_or_binding_conflict");
        return Map.of("success", false, "message", "Wallet binding or challenge unavailable");
    }
}
