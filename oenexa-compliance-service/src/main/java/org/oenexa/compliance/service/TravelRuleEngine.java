package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleStatus;
import org.oenexa.compliance.dto.VaspLicensingStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

@Component
public class TravelRuleEngine {

    public static final double FATF_TRAVEL_RULE_THRESHOLD_USD = 1000.0;

    private static final Set<String> SANCTIONED_JURISDICTIONS = Set.of(
            "KP", // North Korea
            "IR", // Iran
            "SY", // Syria
            "CU"  // Cuba
    );

    public record TravelRuleDecision(
            boolean requiresTravelRule,
            boolean isApproved,
            TravelRuleStatus status,
            String rejectionReason,
            String ivms101Payload,
            String auditSignature
    ) {}

    public boolean requiresTravelRule(Double usdValue) {
        return usdValue != null && usdValue >= FATF_TRAVEL_RULE_THRESHOLD_USD;
    }

    public TravelRuleDecision evaluateTransfer(
            TravelRuleInitiateRequest request,
            CounterpartyVaspDto originatorVasp,
            CounterpartyVaspDto beneficiaryVasp
    ) {
        if (!requiresTravelRule(request.usdValue())) {
            String signature = computeSignature("EXEMPT-" + request.transactionHash());
            return new TravelRuleDecision(
                    false,
                    true,
                    TravelRuleStatus.ACCEPTED,
                    null,
                    "{}",
                    signature
            );
        }

        // Validate mandatory IVMS 101 fields
        if (isBlank(request.originatorLegalName())
                || isBlank(request.originatorAccountOrWallet())
                || isBlank(request.beneficiaryLegalName())
                || isBlank(request.beneficiaryAccountOrWallet())) {
            String signature = computeSignature("REJECTED-MISSING-FIELDS-" + request.transactionHash());
            return new TravelRuleDecision(
                    true,
                    false,
                    TravelRuleStatus.REJECTED,
                    "MISSING_MANDATORY_IVMS101_FIELDS: Legal names and wallet addresses cannot be blank",
                    "{}",
                    signature
            );
        }

        // Counterparty VASP Due Diligence
        if (beneficiaryVasp == null) {
            String signature = computeSignature("REJECTED-UNKNOWN-VASP-" + request.transactionHash());
            return new TravelRuleDecision(
                    true,
                    false,
                    TravelRuleStatus.REJECTED,
                    "UNKNOWN_BENEFICIARY_VASP: Beneficiary VASP is not registered in the directory",
                    "{}",
                    signature
            );
        }

        if (beneficiaryVasp.isSanctioned() || isSanctionedCountry(beneficiaryVasp.jurisdictionCountry())) {
            String signature = computeSignature("REJECTED-SANCTIONED-" + request.transactionHash());
            return new TravelRuleDecision(
                    true,
                    false,
                    TravelRuleStatus.REJECTED,
                    "SANCTIONED_COUNTERPARTY_VASP: Beneficiary VASP or jurisdiction is under international sanctions",
                    "{}",
                    signature
            );
        }

        if (beneficiaryVasp.licensingStatus() == VaspLicensingStatus.UNLICENSED || beneficiaryVasp.complianceScore() < 50) {
            String signature = computeSignature("REJECTED-UNLICENSED-" + request.transactionHash());
            return new TravelRuleDecision(
                    true,
                    false,
                    TravelRuleStatus.REJECTED,
                    "NON_COMPLIANT_UNLICENSED_VASP: Counterparty VASP fails minimum compliance standards",
                    "{}",
                    signature
            );
        }

        // Generate IVMS 101 Payload
        String ivms101Payload = buildIvms101Payload(request, originatorVasp, beneficiaryVasp);
        String signature = computeSignature(ivms101Payload);

        return new TravelRuleDecision(
                true,
                true,
                TravelRuleStatus.VASP_VERIFIED,
                null,
                ivms101Payload,
                signature
        );
    }

    public String buildIvms101Payload(
            TravelRuleInitiateRequest req,
            CounterpartyVaspDto originatorVasp,
            CounterpartyVaspDto beneficiaryVasp
    ) {
        String origVaspName = originatorVasp != null ? originatorVasp.legalName() : "OENEXA TRUSTED VASP";
        String origVaspLei = (originatorVasp != null && originatorVasp.lei() != null) ? originatorVasp.lei() : "N/A";
        String beneVaspName = beneficiaryVasp.legalName();
        String beneVaspLei = beneficiaryVasp.lei() != null ? beneficiaryVasp.lei() : "N/A";

        return String.format(Locale.ROOT,
                """
                {
                  "ivms101": {
                    "originator": {
                      "originatorPersons": [{
                        "naturalPerson": {
                          "name": { "nameIdentifier": [{ "primaryIdentifier": "%s" }] },
                          "geographicAddress": [{ "addressLine": ["%s"], "country": "%s" }],
                          "nationalIdentification": { "nationalIdentifier": "%s", "nationalIdentifierType": "%s" },
                          "customerIdentification": "%s"
                        }
                      }],
                      "accountNumber": ["%s"]
                    },
                    "beneficiary": {
                      "beneficiaryPersons": [{
                        "naturalPerson": {
                          "name": { "nameIdentifier": [{ "primaryIdentifier": "%s" }] },
                          "geographicAddress": [{ "country": "%s" }]
                        }
                      }],
                      "accountNumber": ["%s"]
                    },
                    "originatingVASP": {
                      "legalPerson": {
                        "name": { "nameIdentifier": [{ "primaryIdentifier": "%s" }] },
                        "nationalIdentification": { "nationalIdentifier": "%s", "nationalIdentifierType": "LEIX" }
                      }
                    },
                    "beneficiaryVASP": {
                      "legalPerson": {
                        "name": { "nameIdentifier": [{ "primaryIdentifier": "%s" }] },
                        "nationalIdentification": { "nationalIdentifier": "%s", "nationalIdentifierType": "LEIX" }
                      }
                    },
                    "transfer": {
                      "transferAmount": "%.8f",
                      "assetSymbol": "%s",
                      "usdValue": "%.2f",
                      "network": "%s",
                      "transactionHash": "%s"
                    }
                  }
                }
                """.trim(),
                escape(req.originatorLegalName()),
                escape(req.originatorAddress() != null ? req.originatorAddress() : "UNKNOWN"),
                escape(req.originatorCountry() != null ? req.originatorCountry() : "XX"),
                escape(req.originatorNationalId() != null ? req.originatorNationalId() : "N/A"),
                escape(req.originatorIdType() != null ? req.originatorIdType() : "PASSPORT"),
                escape(req.originatorCustomerId()),
                escape(req.originatorAccountOrWallet()),
                escape(req.beneficiaryLegalName()),
                escape(req.beneficiaryCountry() != null ? req.beneficiaryCountry() : "XX"),
                escape(req.beneficiaryAccountOrWallet()),
                escape(origVaspName),
                escape(origVaspLei),
                escape(beneVaspName),
                escape(beneVaspLei),
                req.amount(),
                escape(req.assetSymbol()),
                req.usdValue(),
                escape(req.network()),
                escape(req.transactionHash())
        );
    }

    public String computeSignature(String payload, String algorithm) {
        String algo = (algorithm != null && !algorithm.isBlank()) ? algorithm : "HmacSHA256";
        try {
            Mac mac = Mac.getInstance(algo);
            SecretKeySpec key = new SecretKeySpec("OENEXA-BANKING-TRAVEL-RULE-SECRET-KEY".getBytes(StandardCharsets.UTF_8), algo);
            mac.init(key);
            byte[] bytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception e) {
            return "SIG-TRAVEL-FALLBACK-" + Math.abs(payload.hashCode());
        }
    }

    public String computeSignature(String payload) {
        return computeSignature(payload, "HmacSHA256");
    }

    private boolean isBlank(String str) {
        return str == null || str.isBlank();
    }

    private boolean isSanctionedCountry(String country) {
        if (country == null) return false;
        return SANCTIONED_JURISDICTIONS.contains(country.trim().toUpperCase(Locale.ROOT));
    }

    private String escape(String s) {
        return s.replace("\"", "\\\"").replace("\n", " ");
    }
}
