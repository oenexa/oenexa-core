package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.repository.BlockchainScreeningRepository;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BlockchainComplianceServiceImpl implements BlockchainComplianceService {

    private static final Set<String> SANCTIONED_WALLETS = Set.of(
            "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", // Tornado Cash Router
            "0xd90e2f925da726b50c4ed8d0fb90ad053324f31b", // Tornado Cash 0.1 ETH
            "0xd4b488a753f200e62688497c67271001f2780182", // Ronin Exploiter
            "bc1qa5wkgaew2dkv56kfvj49j0av5nml45x9ek9hz6"  // OFAC BTC Specially Designated
    );

    private final BlockchainScreeningRepository blockchainScreeningRepository;

    @Override
    @Transactional
    public BlockchainScreeningResponse screenWallet(BlockchainScreeningRequest request) {
        String addr = request.walletAddress().toLowerCase().trim();
        int score = 15;
        boolean isSanction = request.checkSanctionExposure() || SANCTIONED_WALLETS.contains(addr);
        boolean isMixer = request.checkMixerExposure();
        boolean isDarknet = request.checkDarknetExposure();
        boolean blocked = false;
        String clusterLabel = "CLEAN_RETAIL";

        if (isSanction) {
            score = 99;
            blocked = true;
            clusterLabel = "OFAC_SPECIALLY_DESIGNATED_CLUSTER";
        } else if (isMixer) {
            score = 95;
            blocked = true;
            clusterLabel = "DECENTRALIZED_ANONYMIZING_MIXER";
        } else if (isDarknet) {
            score = 88;
            blocked = true;
            clusterLabel = "ILLICIT_DARKNET_MARKET";
        }

        BlockchainRiskCategory category = BlockchainRiskCategory.fromScore(score);

        BlockchainScreeningEntity entity = blockchainScreeningRepository
                .findByWalletAddressAndNetwork(request.walletAddress(), request.network())
                .orElseGet(() -> {
                    BlockchainScreeningEntity newEntity = new BlockchainScreeningEntity();
                    newEntity.setScreeningId("CHAIN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
                    newEntity.setWalletAddress(request.walletAddress());
                    newEntity.setNetwork(request.network());
                    return newEntity;
                });

        entity.setRiskScore(score);
        entity.setRiskCategory(category);
        entity.setHasSanctionExposure(isSanction);
        entity.setHasMixerExposure(isMixer);
        entity.setHasDarknetExposure(isDarknet);
        entity.setBlocked(blocked);
        entity.setClusterLabel(clusterLabel);

        BlockchainScreeningEntity saved = blockchainScreeningRepository.save(entity);
        return mapToResponse(saved);
    }

    private BlockchainScreeningResponse mapToResponse(BlockchainScreeningEntity entity) {
        return new BlockchainScreeningResponse(
                entity.getScreeningId(),
                entity.getWalletAddress(),
                entity.getNetwork(),
                entity.getRiskScore(),
                entity.getRiskCategory(),
                entity.isHasMixerExposure(),
                entity.isHasDarknetExposure(),
                entity.isHasSanctionExposure(),
                entity.isHasRansomwareExposure(),
                entity.isBlocked(),
                entity.getClusterLabel(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
