package org.oenexa.admin.controller;

import org.oenexa.admin.service.LaunchRolloutService;
import org.oenexa.admin.service.LaunchRolloutService.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API for Phase 6 Launch governance, Beta cohort access, and iOS/Android compatibility checks.
 */
@RestController
@RequestMapping("/api/v1/admin/launch")
public class AdminLaunchController {

    private final LaunchRolloutService launchRolloutService;

    public AdminLaunchController(LaunchRolloutService launchRolloutService) {
        this.launchRolloutService = launchRolloutService;
    }

    @GetMapping("/status")
    public ResponseEntity<LaunchStatusDto> getStatus() {
        return ResponseEntity.ok(launchRolloutService.getStatus());
    }

    @PutMapping("/stage")
    public ResponseEntity<Object> updateStage(@RequestBody UpdateLaunchStageRequest request) {
        try {
            return ResponseEntity.ok(launchRolloutService.updateStage(request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/beta-access")
    public ResponseEntity<Object> checkBetaAccess(@RequestBody BetaAccessCheckRequest request) {
        try {
            return ResponseEntity.ok(launchRolloutService.evaluateBetaAccess(request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/mobile-compatibility")
    public ResponseEntity<Object> checkMobileCompatibility(
            @RequestParam MobilePlatform platform,
            @RequestParam String version
    ) {
        try {
            return ResponseEntity.ok(launchRolloutService.checkMobileCompatibility(platform, version));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
