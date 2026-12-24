package com.nisakhantalib.tooltrack.model;

import java.util.EnumSet;
import java.util.Set;

/** Work order workflow: OPEN -> IN_PROGRESS -> DONE, or CANCELLED from either open state. */
public enum WorkOrderStatus {
    OPEN("Open", "Reopen"), IN_PROGRESS("In progress", "Start work"), DONE("Done", "Mark as done"), CANCELLED("Cancelled", "Cancel");

    private final String label;
    private final String action;
    WorkOrderStatus(String label, String action) { this.label = label; this.action = action; }
    public String getLabel() { return label; }
    public String getAction() { return action; }

    public Set<WorkOrderStatus> nextAllowed() {
        return switch (this) {
            case OPEN -> EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(DONE, CANCELLED);
            case DONE, CANCELLED -> EnumSet.noneOf(WorkOrderStatus.class);
        };
    }

    public boolean canMoveTo(WorkOrderStatus next) { return nextAllowed().contains(next); }
    public boolean isClosed() { return this == DONE || this == CANCELLED; }
}
