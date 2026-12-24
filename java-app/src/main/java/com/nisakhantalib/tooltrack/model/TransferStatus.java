package com.nisakhantalib.tooltrack.model;

import java.util.EnumSet;
import java.util.Set;

/** A transfer is requested, then shipped, then received at the new base. It can be cancelled before shipping. */
public enum TransferStatus {
    REQUESTED("Requested"), SHIPPED("Shipped"), RECEIVED("Received"), CANCELLED("Cancelled");

    private final String label;
    TransferStatus(String label) { this.label = label; }
    public String getLabel() { return label; }

    public Set<TransferStatus> nextAllowed() {
        return switch (this) {
            case REQUESTED -> EnumSet.of(SHIPPED, CANCELLED);
            case SHIPPED -> EnumSet.of(RECEIVED);
            case RECEIVED, CANCELLED -> EnumSet.noneOf(TransferStatus.class);
        };
    }

    public boolean canMoveTo(TransferStatus next) { return nextAllowed().contains(next); }
    public boolean isOpen() { return this == REQUESTED || this == SHIPPED; }
}
