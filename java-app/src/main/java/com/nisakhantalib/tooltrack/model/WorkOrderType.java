package com.nisakhantalib.tooltrack.model;

public enum WorkOrderType {
    POST_JOB_INSPECTION("Post-job inspection"), REPAIR("Repair"), CERTIFICATION("Certification");

    private final String label;
    WorkOrderType(String label) { this.label = label; }
    public String getLabel() { return label; }
}
