package org.oenexa.asset.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockchainNetworkResponse {
    private Long id;
    private String networkId;
    private String networkName;
    private String blockchainType;
    private String nativeAsset;
    private String rpcEndpoint;
    private String explorerUrl;
    private Long chainId;
    private Integer confirmationCount;
    private Boolean isActive;
}
