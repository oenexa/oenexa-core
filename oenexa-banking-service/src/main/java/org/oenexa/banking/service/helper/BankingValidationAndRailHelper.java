package org.oenexa.banking.service.helper;

import org.oenexa.banking.dto.response.BankDepositInstructionsDto;
import org.oenexa.banking.entity.BankingRail;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ISO 13616 MOD-97 IBAN validator and institutional rail fee/instruction calculator.
 */
@Component
public class BankingValidationAndRailHelper {

    public record RailQuote(BigDecimal fee, String settlementTime) {
    }

    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);

    private static final Map<BankingRail, RailQuote> RAIL_QUOTES = Map.of(
            BankingRail.SEPA_INSTANT, new RailQuote(new BigDecimal("1.50"), "Instant (~10 seconds)"),
            BankingRail.SEPA, new RailQuote(new BigDecimal("1.00"), "1 Business Day"),
            BankingRail.FEDWIRE, new RailQuote(new BigDecimal("15.00"), "Same-Day (Cutoff 16:00 EST)"),
            BankingRail.ACH, new RailQuote(new BigDecimal("1.00"), "1-2 Business Days"),
            BankingRail.FASTER_PAYMENTS, new RailQuote(new BigDecimal("1.00"), "Instant (~15 seconds)"),
            BankingRail.SWIFT, new RailQuote(new BigDecimal("25.00"), "1-3 International Business Days")
    );

    /**
     * Validates an IBAN against length bounds, alphanumeric format, and ISO 13616 MOD-97 checksum.
     */
    public boolean validateIban(String iban) {
        if (iban == null) {
            return false;
        }
        String cleanIban = normalizeIban(iban);
        if (cleanIban.length() < 15 || cleanIban.length() > 34) {
            return false;
        }
        if (!cleanIban.matches("^[A-Z]{2}[0-9]{2}[0-9A-Z]+$")) {
            return false;
        }
        String rearranged = cleanIban.substring(4) + cleanIban.substring(0, 4);
        StringBuilder numeric = new StringBuilder(rearranged.length() * 2);
        for (int i = 0; i < rearranged.length(); i++) {
            char ch = rearranged.charAt(i);
            if (ch >= '0' && ch <= '9') {
                numeric.append(ch);
            } else {
                numeric.append(ch - 'A' + 10);
            }
        }
        return new BigInteger(numeric.toString()).mod(NINETY_SEVEN).intValue() == 1;
    }

    public String normalizeIban(String iban) {
        return iban.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    public BankingRail resolveDefaultRail(String curr, BankingRail rail) {
        if (rail != null) {
            return rail;
        }
        return switch (curr) {
            case "USD" -> BankingRail.FEDWIRE;
            case "GBP" -> BankingRail.FASTER_PAYMENTS;
            case "EUR" -> BankingRail.SEPA_INSTANT;
            default -> BankingRail.SWIFT;
        };
    }

    public RailQuote resolveWithdrawalQuote(BankingRail rail) {
        if (rail == null) {
            return new RailQuote(new BigDecimal("25.00"), "1-3 International Business Days");
        }
        return RAIL_QUOTES.getOrDefault(
                rail,
                new RailQuote(new BigDecimal("25.00"), "1-3 International Business Days")
        );
    }

    public String buildBankTransactionReference(BankingRail rail, String fallbackUuid) {
        if (rail == BankingRail.SEPA || rail == BankingRail.SEPA_INSTANT) {
            return "SEPA-E2E-" + System.currentTimeMillis();
        }
        if (rail == BankingRail.FEDWIRE || rail == BankingRail.ACH) {
            return "FED-IMAD-" + System.currentTimeMillis();
        }
        return "SWIFT-UETR-" + fallbackUuid;
    }

    public BankDepositInstructionsDto buildDepositInstructions(long uid, String curr, BankingRail selectedRail) {
        if ("EUR".equalsIgnoreCase(curr) || selectedRail == BankingRail.SEPA || selectedRail == BankingRail.SEPA_INSTANT) {
            String virtualIban = String.format("FR763000600001%011d89", uid);
            return BankDepositInstructionsDto.builder()
                    .currency("EUR")
                    .bankingRail(selectedRail)
                    .bankName("BNP Paribas / OENEXA European Treasury")
                    .bankAddress("16 Boulevard des Italiens, 75009 Paris, France")
                    .beneficiaryName("OENEXA DIGITAL ASSET EXCHANGE LTD")
                    .iban(virtualIban)
                    .bicSwift("BNPAFR21XXX")
                    .paymentReference("ONXC-EUR-" + uid)
                    .settlementTime(selectedRail == BankingRail.SEPA_INSTANT
                            ? "Instant (~10 seconds via SEPA Instant)"
                            : "Standard SEPA (1-2 business days)")
                    .minDeposit(new BigDecimal("10.00"))
                    .depositFee(BigDecimal.ZERO)
                    .instructions(List.of(
                            "Send funds only from a bank account registered in your verified legal name.",
                            "MANDATORY: You MUST include your payment reference 'ONXC-EUR-" + uid + "' in the transfer remittance/reference field.",
                            "Third-party deposits and transfers without reference will be returned automatically."
                    ))
                    .build();
        }

        if ("USD".equalsIgnoreCase(curr) || selectedRail == BankingRail.FEDWIRE || selectedRail == BankingRail.ACH) {
            String accNum = String.format("89210048%04d", uid % 10000);
            return BankDepositInstructionsDto.builder()
                    .currency("USD")
                    .bankingRail(selectedRail)
                    .bankName("JPMorgan Chase Bank, N.A.")
                    .bankAddress("270 Park Avenue, New York, NY 10017, United States")
                    .beneficiaryName("OENEXA AMERICAS LLC")
                    .routingNumber("021000021")
                    .accountNumber(accNum)
                    .bicSwift("CHASUS33XXX")
                    .paymentReference("ONXC-USD-" + uid)
                    .settlementTime(selectedRail == BankingRail.FEDWIRE
                            ? "Same-Day Fedwire (~30-60 mins)"
                            : "Standard ACH (1-2 business days)")
                    .minDeposit(new BigDecimal("25.00"))
                    .depositFee(BigDecimal.ZERO)
                    .instructions(List.of(
                            "Wire deposits accepted from all US domestic checking/savings accounts.",
                            "MANDATORY: Include your payment reference 'ONXC-USD-" + uid + "' in wire field 70 (Remittance Info).",
                            "Deposits under non-matching legal names will be rejected pursuant to FinCEN regulations."
                    ))
                    .build();
        }

        if ("GBP".equalsIgnoreCase(curr) || selectedRail == BankingRail.FASTER_PAYMENTS) {
            String accNum = String.format("8291%04d", uid % 10000);
            return BankDepositInstructionsDto.builder()
                    .currency("GBP")
                    .bankingRail(BankingRail.FASTER_PAYMENTS)
                    .bankName("ClearBank Ltd / OENEXA UK")
                    .bankAddress("133 Houndsditch, London EC3A 7BX, United Kingdom")
                    .beneficiaryName("OENEXA GLOBAL (UK) LTD")
                    .sortCode("04-00-04")
                    .accountNumber(accNum)
                    .bicSwift("CLBKGB22XXX")
                    .paymentReference("ONXC-GBP-" + uid)
                    .settlementTime("Instant (~15 seconds via Faster Payments Scheme)")
                    .minDeposit(new BigDecimal("10.00"))
                    .depositFee(BigDecimal.ZERO)
                    .instructions(List.of(
                            "Instant bank transfer via UK Faster Payments Service (FPS).",
                            "MANDATORY: Enter 'ONXC-GBP-" + uid + "' as the payment reference.",
                            "Funds are automatically credited 24/7."
                    ))
                    .build();
        }

        return BankDepositInstructionsDto.builder()
                .currency(curr)
                .bankingRail(BankingRail.SWIFT)
                .bankName("JPMorgan Chase Bank, N.A. London Branch")
                .bankAddress("25 Bank Street, Canary Wharf, London E14 5JP, UK")
                .beneficiaryName("OENEXA TREASURY SERVICES")
                .iban("GB82CHAS60161331926819")
                .bicSwift("CHASGB2LXXX")
                .paymentReference("ONXC-SWIFT-" + uid)
                .settlementTime("1-3 International Business Days")
                .minDeposit(new BigDecimal("100.00"))
                .depositFee(BigDecimal.ZERO)
                .instructions(List.of(
                        "International SWIFT wire transfer in " + curr + ".",
                        "Enter 'ONXC-SWIFT-" + uid + "' in Field 70 (Remittance Information).",
                        "Intermediary banking fees may apply depending on your originating bank."
                ))
                .build();
    }
}
