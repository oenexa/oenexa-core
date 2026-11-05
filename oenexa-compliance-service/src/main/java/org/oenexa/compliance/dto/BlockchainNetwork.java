package org.oenexa.compliance.dto;

public enum BlockchainNetwork {
    BTC("Bitcoin"),
    ETH("Ethereum"),
    POLYGON("Polygon"),
    ARBITRUM("Arbitrum One"),
    OPTIMISM("Optimism"),
    BSC("BNB Smart Chain"),
    SOL("Solana"),
    TRON("TRON"),
    AVAX("Avalanche");

    private final String displayName;

    BlockchainNetwork(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static BlockchainNetwork fromString(String network) {
        if (network == null || network.isBlank()) {
            return ETH;
        }
        String normalized = network.trim().toUpperCase();
        for (BlockchainNetwork bn : values()) {
            if (bn.name().equals(normalized) || bn.getDisplayName().equalsIgnoreCase(normalized)) {
                return bn;
            }
        }
        return ETH;
    }
}
