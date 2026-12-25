package com.nisakhantalib.tooltrack.model;

/** What a signed-in person may do. Checked on every request by the web layer and, for workflow rules, by the services. */
public enum Role {
    TECHNICIAN("Technician", "Sends tools out, logs returns, raises and works on work orders, requests and ships transfers."),
    SUPERVISOR("Base supervisor", "Everything a technician can do, plus approving transfers, cancelling, signing off certifications and unlocking accounts."),
    VIEWER("Viewer", "Read-only: dashboards, tools, history, reports and PDFs. Can't change anything.");

    private final String label;
    private final String description;

    Role(String label, String description) { this.label = label; this.description = description; }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public boolean canChange() { return this != VIEWER; }
}
