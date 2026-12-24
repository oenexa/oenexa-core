package org.oenexa.wallet.service;

/** Requests an audited compliance decision for binding metadata only. Never authorizes settlement. */
@FunctionalInterface
public interface PqcBindingApproval {
    /** Returns the approved evaluation ID or throws SecurityException if approval cannot be established. */
    String requireApproval(String ownerUuid, String address);
}
