package com.nisakhantalib.tooltrack.model;

/** Where a tool is in its cycle: at a base ready to go, out on a rig, being serviced, or being shipped. */
public enum ToolStatus {
    AVAILABLE("Available"), ON_JOB("On job"), IN_MAINTENANCE("In maintenance"), IN_TRANSIT("In transit");

    private final String label;
    ToolStatus(String label) { this.label = label; }
    public String getLabel() { return label; }
}
