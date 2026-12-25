package com.nisakhantalib.tooltrack.security;

import com.nisakhantalib.tooltrack.model.Role;

/** The signed-in person for this request. Controllers get it with @RequestAttribute("me"). */
public record CurrentUser(String username, String fullName, Role role) {
    public static final String ATTRIBUTE = "me";

    public boolean isSupervisor() { return role == Role.SUPERVISOR; }
    public boolean canChange() { return role.canChange(); }

    public String getUsername() { return username; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public String getInitials() {
        StringBuilder b = new StringBuilder();
        for (String w : fullName.split(" ")) if (!w.isEmpty() && b.length() < 2) b.append(w.charAt(0));
        return b.toString().toUpperCase();
    }
}
