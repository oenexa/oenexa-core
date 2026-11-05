package org.oenexa.compliance.service;

import org.oenexa.common.util.AuditSignatureUtils;
import org.oenexa.compliance.dto.SarFilingRequest;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class FinCenSarGenerator {

    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    public record SarFilingPayload(
            String sarReferenceId,
            String xmlContent,
            String auditSignature
    ) {}

    public SarFilingPayload generateFinCenSarXml(SarFilingRequest request, AmlAlertEntity alert, String filingReferenceId) {
        String timestamp = LocalDateTime.now().format(ISO_FMT);
        String jurisdiction = request.reportingJurisdiction() != null ? request.reportingJurisdiction() : "FINCEN_US";
        String filingType = request.filingType() != null ? request.filingType() : "INITIAL";

        String subjectTax = request.subjectTaxId() != null ? request.subjectTaxId() : "NOT_PROVIDED";
        String subjectAddr = request.subjectAddress() != null ? request.subjectAddress() : "UNKNOWN_ADDRESS";
        String officerNotes = request.officerNotes() != null ? request.officerNotes() : "Filed by compliance automated engine";

        String signaturePayload = String.format("SAR:%s:ALERT=%s:CUST=%s:AMT=%s:TIME=%s",
                filingReferenceId, alert.getAlertId(), alert.getCustomerId(), alert.getAmount(), timestamp);
        String auditSignature = AuditSignatureUtils.generateSignature(signaturePayload);

        String xml = String.format("""
                <?xml version="1.0" encoding="UTF-8"?>
                <FinCEN_BSAR_111 xmlns="http://www.fincen.gov/bsar">
                    <FilingInformation>
                        <FilingReferenceId>%s</FilingReferenceId>
                        <FilingDate>%s</FilingDate>
                        <FilingType>%s</FilingType>
                        <Jurisdiction>%s</Jurisdiction>
                        <ReportingInstitution>
                            <Name>OENEXA Financial Technologies Inc.</Name>
                            <RegistrationNumber>MSB-31000289182374</RegistrationNumber>
                            <Address>Wall St Financial Hub, New York, NY, USA</Address>
                        </ReportingInstitution>
                    </FilingInformation>
                    <SubjectInformation>
                        <CustomerId>%s</CustomerId>
                        <LegalName>%s</LegalName>
                        <TaxId>%s</TaxId>
                        <Address>%s</Address>
                    </SubjectInformation>
                    <SuspiciousActivityInformation>
                        <AlertId>%s</AlertId>
                        <PatternType>%s</PatternType>
                        <SuspiciousAmount currency="%s">%s</SuspiciousAmount>
                        <SummaryNarrative>%s</SummaryNarrative>
                    </SuspiciousActivityInformation>
                    <ComplianceOfficer>
                        <OfficerId>%s</OfficerId>
                        <Notes>%s</Notes>
                    </ComplianceOfficer>
                    <CryptographicSeal>
                        <Algorithm>HMAC-SHA512</Algorithm>
                        <Signature>%s</Signature>
                    </CryptographicSeal>
                </FinCEN_BSAR_111>
                """,
                filingReferenceId,
                timestamp,
                filingType,
                jurisdiction,
                alert.getCustomerId(),
                request.subjectName(),
                subjectTax,
                subjectAddr,
                alert.getAlertId(),
                alert.getPatternType() != null ? alert.getPatternType().name() : "UNUSUAL_ACTIVITY",
                alert.getCurrency() != null ? alert.getCurrency() : "USD",
                alert.getAmount() != null ? alert.getAmount().toPlainString() : "0.00",
                request.summaryNarrative(),
                request.officerId(),
                officerNotes,
                auditSignature
        );

        return new SarFilingPayload(filingReferenceId, xml.trim(), auditSignature);
    }
}
