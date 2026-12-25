package com.nisakhantalib.tooltrack.service;

import java.util.List;

/**
 * The fictional technicians in the sample data, offered as assignees on new work orders.
 * Who did an action comes from the sign-in, not from this list.
 */
public final class People {
    public static final List<String> COORDINATORS = List.of("Farah Nadia", "Jonathan Lee", "Siti Rahmah");
    public static final List<String> TECHNICIANS = List.of("Aiman Hakim", "Kumar Selvam", "Siti Rahmah");
    public static final List<String> EVERYONE = List.of("Aiman Hakim", "Farah Nadia", "Jonathan Lee", "Kumar Selvam", "Siti Rahmah");

    private People() { }
}
