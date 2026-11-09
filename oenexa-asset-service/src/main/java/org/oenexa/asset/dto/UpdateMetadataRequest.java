package org.oenexa.asset.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateMetadataRequest {
    private String name;
    private String slug;
    private String category;
    private String description;
    private String iconUrl;
    private String websiteUrl;
    private String whitepaperUrl;
    private String explorerUrl;
    private String projectStatus;
    private String coingeckoId;
    private String coinmarketcapId;
}
