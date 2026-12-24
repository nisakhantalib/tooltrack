package com.nisakhantalib.tooltrack.service;

import java.util.List;

/**
 * The fictional team in the sample data. The app has no sign-in yet, so forms ask who is doing the action
 * and the name goes into the tool history.
 */
public final class People {
    public static final List<String> COORDINATORS = List.of("Farah Nadia", "Jonathan Lee", "Siti Rahmah");
    public static final List<String> TECHNICIANS = List.of("Aiman Hakim", "Kumar Selvam", "Siti Rahmah");
    public static final List<String> EVERYONE = List.of("Aiman Hakim", "Farah Nadia", "Jonathan Lee", "Kumar Selvam", "Siti Rahmah");

    private People() { }
}
