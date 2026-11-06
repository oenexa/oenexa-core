package org.oenexa.asset.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.oenexa.asset.entity.AssetStatus;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetStatusUpdateRequest {
    @NotNull(message = "Status is required")
    private AssetStatus status;
}
