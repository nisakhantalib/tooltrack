package com.nisakhantalib.tooltrack.service;

import com.nisakhantalib.tooltrack.model.Role;

/**
 * Who is doing an action, for rules that depend on the role (approving, cancelling, signing off).
 * The name goes into the tool history. Calls from the REST API act as a trusted system with supervisor rights.
 */
public record Actor(String name, Role role) {
    public static Actor system(String name) {
        String n = name == null || name.isBlank() ? "API" : name;
        return new Actor(n, Role.SUPERVISOR);
    }

    public boolean isSupervisor() { return role == Role.SUPERVISOR; }
}
