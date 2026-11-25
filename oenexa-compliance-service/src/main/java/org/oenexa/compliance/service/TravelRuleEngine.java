package org.oenexa.compliance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleStatus;
import org.oenexa.compliance.dto.VaspLicensingStatus;
import org.oenexa.compliance.service.helper.ComplianceAuditSigner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Set;

@Component
public class TravelRuleEngine {

    public static final BigDecimal FATF_TRAVEL_RULE_THRESHOLD_USD = new BigDecimal("1000.00");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final ComplianceAuditSigner auditSigner;

    public TravelRuleEngine() {
        this(new ComplianceAuditSigner());
    }

    @Autowired
    public TravelRuleEngine(ComplianceAuditSigner auditSigner) {
        this.auditSigner = auditSigner;
    }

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

    public boolean requiresTravelRule(BigDecimal usdValue) {
        return usdValue != null && usdValue.compareTo(FATF_TRAVEL_RULE_THRESHOLD_USD) >= 0;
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

        ObjectNode ivms101 = OBJECT_MAPPER.createObjectNode();
        ObjectNode origPerson = OBJECT_MAPPER.createObjectNode();
        origPerson.set("naturalPerson", buildNaturalPerson(
                req.originatorLegalName(),
                req.originatorAddress() != null ? req.originatorAddress() : "UNKNOWN",
                req.originatorCountry() != null ? req.originatorCountry() : "XX",
                req.originatorNationalId() != null ? req.originatorNationalId() : "N/A",
                req.originatorIdType() != null ? req.originatorIdType() : "PASSPORT",
                req.originatorCustomerId()
        ));
        ObjectNode originator = OBJECT_MAPPER.createObjectNode();
        originator.set("originatorPersons", OBJECT_MAPPER.createArrayNode().add(origPerson));
        originator.set("accountNumber", singleArray(req.originatorAccountOrWallet()));
        ivms101.set("originator", originator);

        ObjectNode beneNatural = OBJECT_MAPPER.createObjectNode();
        beneNatural.set("name", buildNameIdentifier(req.beneficiaryLegalName()));
        ObjectNode beneAddr = OBJECT_MAPPER.createObjectNode()
                .put("country", req.beneficiaryCountry() != null ? req.beneficiaryCountry() : "XX");
        beneNatural.set("geographicAddress", OBJECT_MAPPER.createArrayNode().add(beneAddr));
        ObjectNode benePerson = OBJECT_MAPPER.createObjectNode();
        benePerson.set("naturalPerson", beneNatural);
        ObjectNode beneficiary = OBJECT_MAPPER.createObjectNode();
        beneficiary.set("beneficiaryPersons", OBJECT_MAPPER.createArrayNode().add(benePerson));
        beneficiary.set("accountNumber", singleArray(req.beneficiaryAccountOrWallet()));
        ivms101.set("beneficiary", beneficiary);

        ivms101.set("originatingVASP", buildLegalVasp(origVaspName, origVaspLei));
        ivms101.set("beneficiaryVASP", buildLegalVasp(beneVaspName, beneVaspLei));

        ObjectNode transfer = OBJECT_MAPPER.createObjectNode()
                .put("transferAmount", req.amount().setScale(8, RoundingMode.HALF_UP).toPlainString())
                .put("assetSymbol", req.assetSymbol())
                .put("usdValue", req.usdValue().setScale(2, RoundingMode.HALF_UP).toPlainString())
                .put("network", req.network())
                .put("transactionHash", req.transactionHash());
        ivms101.set("transfer", transfer);

        return OBJECT_MAPPER.createObjectNode().set("ivms101", ivms101).toPrettyString();
    }

    private ObjectNode buildNaturalPerson(
            String legalName, String addressLine, String country, String nationalId, String idType, String customerId
    ) {
        ObjectNode natural = OBJECT_MAPPER.createObjectNode();
        natural.set("name", buildNameIdentifier(legalName));
        ObjectNode addr = OBJECT_MAPPER.createObjectNode();
        addr.set("addressLine", singleArray(addressLine));
        addr.put("country", country);
        natural.set("geographicAddress", OBJECT_MAPPER.createArrayNode().add(addr));
        natural.set("nationalIdentification", OBJECT_MAPPER.createObjectNode()
                .put("nationalIdentifier", nationalId)
                .put("nationalIdentifierType", idType));
        natural.put("customerIdentification", customerId);
        return natural;
    }

    private ObjectNode buildLegalVasp(String name, String lei) {
        ObjectNode legalPerson = OBJECT_MAPPER.createObjectNode();
        legalPerson.set("name", buildNameIdentifier(name));
        legalPerson.set("nationalIdentification", OBJECT_MAPPER.createObjectNode()
                .put("nationalIdentifier", lei)
                .put("nationalIdentifierType", "LEIX"));
        return OBJECT_MAPPER.createObjectNode().set("legalPerson", legalPerson);
    }

    private ObjectNode buildNameIdentifier(String primaryIdentifier) {
        ObjectNode idNode = OBJECT_MAPPER.createObjectNode().put("primaryIdentifier", primaryIdentifier);
        return OBJECT_MAPPER.createObjectNode().set("nameIdentifier", OBJECT_MAPPER.createArrayNode().add(idNode));
    }

    private ArrayNode singleArray(String value) {
        return OBJECT_MAPPER.createArrayNode().add(value);
    }

    public String computeSignature(String payload, String algorithm) {
        return auditSigner.sign(payload, algorithm);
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
}
