package org.oenexa.common.exception;

import org.springframework.http.HttpStatus;

public class ComplianceViolationException extends BusinessException {

    public ComplianceViolationException(String message) {
        super(message, HttpStatus.FORBIDDEN);
    }

    public ComplianceViolationException(String message, HttpStatus status) {
        super(message, status);
    }
}
