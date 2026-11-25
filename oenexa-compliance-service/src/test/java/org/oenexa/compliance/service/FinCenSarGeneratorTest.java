package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.compliance.dto.SarFilingRequest;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class FinCenSarGeneratorTest {

    private FinCenSarGenerator generator;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        generator = new FinCenSarGenerator();
    }

    @Test
    @DisplayName("Given valid SAR request and alert, When generateFinCenSarXml is called, Then XML contains all elements and signature")
    void testGenerateFinCenSarXml_AllFields() {
        SarFilingRequest request = new SarFilingRequest(
                "AML-ALERT-1",
                "FINCEN_US",
                "INITIAL",
                "Alice Subject",
                "123-45-6789",
                "100 Wall Street, NY",
                "Multiple structured transactions observed",
                "OFFICER-007",
                "Confidential notes"
        );

        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-ALERT-1");
        alert.setCustomerId("CUST-100");
        alert.setPatternType(AmlPatternType.STRUCTURING);
        alert.setAmount(new BigDecimal("9800.00"));
        alert.setCurrency("USD");

        FinCenSarGenerator.SarFilingPayload payload = generator.generateFinCenSarXml(request, alert, "SAR-REF-100");

        assertThat(payload.sarReferenceId()).isEqualTo("SAR-REF-100");
        assertThat(payload.auditSignature()).isNotBlank();
        assertThat(payload.xmlContent())
                .contains("<FinCEN_BSAR_111")
                .contains("<FilingReferenceId>SAR-REF-100</FilingReferenceId>")
                .contains("<LegalName>Alice Subject</LegalName>")
                .contains("<TaxId>123-45-6789</TaxId>")
                .contains("<Address>100 Wall Street, NY</Address>")
                .contains("<PatternType>STRUCTURING</PatternType>")
                .contains("9800.00")
                .contains("<OfficerId>OFFICER-007</OfficerId>")
                .contains("<Signature>")
                .contains("</FinCEN_BSAR_111>");
    }

    @Test
    @DisplayName("Given null optional fields, When generateFinCenSarXml is called, Then defaults are used")
    void testGenerateFinCenSarXml_NullOptionalFields() {
        SarFilingRequest request = new SarFilingRequest(
                "AML-ALERT-2",
                null,
                null,
                "Bob Anonymous",
                null,
                null,
                "Smurfing activity",
                "OFFICER-008",
                null
        );

        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-ALERT-2");
        alert.setCustomerId("CUST-200");
        alert.setPatternType(null);
        alert.setAmount(null);
        alert.setCurrency(null);

        FinCenSarGenerator.SarFilingPayload payload = generator.generateFinCenSarXml(request, alert, "SAR-REF-200");

        assertThat(payload.xmlContent())
                .contains("<Jurisdiction>FINCEN_US</Jurisdiction>")
                .contains("<FilingType>INITIAL</FilingType>")
                .contains("<TaxId>NOT_PROVIDED</TaxId>")
                .contains("<Address>UNKNOWN_ADDRESS</Address>")
                .contains("<PatternType>UNUSUAL_ACTIVITY</PatternType>")
                .contains("0.00");
    }
}
