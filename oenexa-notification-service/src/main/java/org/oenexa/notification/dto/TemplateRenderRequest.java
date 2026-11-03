package org.oenexa.notification.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.notification.template.NotificationTemplate;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplateRenderRequest {
    @NotNull(message = "Template is required")
    private NotificationTemplate template;
    private Map<String, Object> variables;
    private String rawTemplate;
}
