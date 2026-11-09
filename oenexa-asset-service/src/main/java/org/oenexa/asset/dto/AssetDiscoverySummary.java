package org.oenexa.asset.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetDiscoverySummary {
    private int discoveredCount;
    private int importedCount;
    private int updatedCount;
    private int contractCount;
    private int listingCount;
    private List<String> sourcesProcessed;
    private Instant completedAt;
    private String status;
}
