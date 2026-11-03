package org.oenexa.notification.template;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class TemplateEngine {

    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{(\\w+)}}");

    /**
     * Renders a predefined template with variables map.
     */
    public String render(NotificationTemplate template, Map<String, Object> variables) {
        if (template == null) {
            throw new IllegalArgumentException("Template cannot be null");
        }
        return renderRaw(template.getTemplateBody(), variables);
    }

    /**
     * Renders a raw template string with variables map.
     */
    public String renderRaw(String templateContent, Map<String, Object> variables) {
        if (templateContent == null) {
            return "";
        }
        if (variables == null || variables.isEmpty()) {
            return templateContent;
        }

        Matcher matcher = VARIABLE_PATTERN.matcher(templateContent);
        StringBuilder sb = new StringBuilder();

        while (matcher.find()) {
            String variableName = matcher.group(1);
            Object value = variables.get(variableName);
            String replacement = value != null ? Matcher.quoteReplacement(value.toString()) : "{{" + variableName + "}}";
            matcher.appendReplacement(sb, replacement);
        }
        matcher.appendTail(sb);

        return sb.toString();
    }
}
