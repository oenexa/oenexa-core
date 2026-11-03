package org.oenexa.notification.template;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("TemplateEngine Test Suite - Zero Mockito")
class TemplateEngineTest {

    private TemplateEngine templateEngine;

    @BeforeEach
    void setUp() {
        templateEngine = new TemplateEngine();
    }

    @Test
    @DisplayName("Given OTP_VERIFICATION template and variables, When rendered, Then produce expected security text")
    void testRenderOtpVerification() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("code", "849201");
        vars.put("ttlMinutes", 5);

        String result = templateEngine.render(NotificationTemplate.OTP_VERIFICATION, vars);

        assertTrue(result.contains("849201"));
        assertTrue(result.contains("5 minutes"));
        assertEquals("OENEXA Security Verification", NotificationTemplate.OTP_VERIFICATION.getDefaultSubject());
    }

    @Test
    @DisplayName("Given ORDER_FILLED template and variables, When rendered, Then verify trade parameters")
    void testRenderOrderFilled() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("orderId", "ORD-991");
        vars.put("amount", "2.5");
        vars.put("asset", "BTC");
        vars.put("price", "98500.00");

        String result = templateEngine.render(NotificationTemplate.ORDER_FILLED, vars);

        assertTrue(result.contains("ORD-991"));
        assertTrue(result.contains("2.5 BTC"));
        assertTrue(result.contains("98500.00 USDT"));
        assertEquals("OENEXA Order Execution Filled", NotificationTemplate.ORDER_FILLED.getDefaultSubject());
    }

    @Test
    @DisplayName("Given DEPOSIT_CONFIRMED template and variables, When rendered, Then verify blockchain details")
    void testRenderDepositConfirmed() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("amount", "1000.00");
        vars.put("currency", "USDC");
        vars.put("txHash", "0xabc123def456");

        String result = templateEngine.render(NotificationTemplate.DEPOSIT_CONFIRMED, vars);

        assertTrue(result.contains("1000.00 USDC"));
        assertTrue(result.contains("0xabc123def456"));
        assertEquals("Deposit Confirmed", NotificationTemplate.DEPOSIT_CONFIRMED.getDefaultSubject());
    }

    @Test
    @DisplayName("Given WITHDRAWAL_CONFIRMED template and variables, When rendered, Then verify destination")
    void testRenderWithdrawalConfirmed() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("amount", "500.00");
        vars.put("currency", "USDT");
        vars.put("destination", "0xWalletDestination");

        String result = templateEngine.render(NotificationTemplate.WITHDRAWAL_CONFIRMED, vars);

        assertTrue(result.contains("500.00 USDT"));
        assertTrue(result.contains("0xWalletDestination"));
        assertEquals("Withdrawal Processed", NotificationTemplate.WITHDRAWAL_CONFIRMED.getDefaultSubject());
    }

    @Test
    @DisplayName("Given KYC_STATUS_UPDATE template and variables, When rendered, Then verify tier level")
    void testRenderKycStatusUpdate() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("status", "VERIFIED");
        vars.put("tier", "TIER_2_VERIFIED");

        String result = templateEngine.render(NotificationTemplate.KYC_STATUS_UPDATE, vars);

        assertTrue(result.contains("VERIFIED"));
        assertTrue(result.contains("TIER_2_VERIFIED"));
        assertEquals("KYC Compliance Status Update", NotificationTemplate.KYC_STATUS_UPDATE.getDefaultSubject());
    }

    @Test
    @DisplayName("Given SECURITY_ALERT template and variables, When rendered, Then verify anomaly context")
    void testRenderSecurityAlert() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("eventDescription", "Unrecognized IP 192.168.1.100 login");
        vars.put("timestamp", "2026-11-04 00:00:00 UTC");

        String result = templateEngine.render(NotificationTemplate.SECURITY_ALERT, vars);

        assertTrue(result.contains("Unrecognized IP 192.168.1.100 login"));
        assertTrue(result.contains("2026-11-04 00:00:00 UTC"));
        assertEquals("OENEXA Security Warning", NotificationTemplate.SECURITY_ALERT.getDefaultSubject());
    }

    @Test
    @DisplayName("Given null template, When rendered, Then throw IllegalArgumentException")
    void testRenderNullTemplate() {
        assertThrows(IllegalArgumentException.class, () -> templateEngine.render(null, Collections.emptyMap()));
    }

    @Test
    @DisplayName("Given null variables, When rendered, Then return template body unchanged")
    void testRenderNullVariables() {
        String result = templateEngine.render(NotificationTemplate.OTP_VERIFICATION, null);
        assertEquals(NotificationTemplate.OTP_VERIFICATION.getTemplateBody(), result);
    }

    @Test
    @DisplayName("Given empty variables, When rendered, Then return template body unchanged")
    void testRenderEmptyVariables() {
        String result = templateEngine.render(NotificationTemplate.OTP_VERIFICATION, Collections.emptyMap());
        assertEquals(NotificationTemplate.OTP_VERIFICATION.getTemplateBody(), result);
    }

    @Test
    @DisplayName("Given missing variable token, When rendered, Then keep unreplaced placeholder")
    void testRenderMissingToken() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("code", "123456"); // ttlMinutes omitted

        String result = templateEngine.render(NotificationTemplate.OTP_VERIFICATION, vars);

        assertTrue(result.contains("123456"));
        assertTrue(result.contains("{{ttlMinutes}}"));
    }

    @Test
    @DisplayName("Given raw template string with variables, When rendered, Then substitute successfully")
    void testRenderRaw() {
        Map<String, Object> vars = Map.of("name", "Alice", "balance", "$10,000");
        String raw = "Hello {{name}}, your account balance is {{balance}}.";

        String result = templateEngine.renderRaw(raw, vars);

        assertEquals("Hello Alice, your account balance is $10,000.", result);
    }

    @Test
    @DisplayName("Given null raw template, When rendered, Then return empty string")
    void testRenderRawNull() {
        String result = templateEngine.renderRaw(null, Collections.emptyMap());
        assertEquals("", result);
    }
}
