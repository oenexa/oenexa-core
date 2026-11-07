package org.oenexa.monitoring.scanner;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class BlockchainScannerRegistry {

    private final List<BlockchainNodeScanner> scanners;

    public Optional<BlockchainNodeScanner> getScanner(String blockchain) {
        if (blockchain == null) return Optional.empty();
        return scanners.stream()
                .filter(s -> s.supports(blockchain))
                .findFirst();
    }

    public List<BlockchainNodeScanner> getAllScanners() {
        return scanners;
    }
}
