package com.nisakhantalib.tooltrack.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * A transfer is requested, approved by a supervisor, shipped, then received at the new base.
 * It can be cancelled until it ships.
 */
public enum TransferStatus {
    REQUESTED("Requested"), APPROVED("Approved"), SHIPPED("Shipped"), RECEIVED("Received"), CANCELLED("Cancelled");

    private final String label;
    TransferStatus(String label) { this.label = label; }
    public String getLabel() { return label; }

    public Set<TransferStatus> nextAllowed() {
        return switch (this) {
            case REQUESTED -> EnumSet.of(APPROVED, CANCELLED);
            case APPROVED -> EnumSet.of(SHIPPED, CANCELLED);
            case SHIPPED -> EnumSet.of(RECEIVED);
            case RECEIVED, CANCELLED -> EnumSet.noneOf(TransferStatus.class);
        };
    }

    public boolean canMoveTo(TransferStatus next) { return nextAllowed().contains(next); }
    /** Waiting to leave the base: the tool can't be dispatched or transferred again meanwhile. */
    public boolean isPending() { return this == REQUESTED || this == APPROVED; }
    public boolean isOpen() { return this == REQUESTED || this == APPROVED || this == SHIPPED; }
}
