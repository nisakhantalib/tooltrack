package com.nisakhantalib.tooltrack.model;

import java.time.LocalDateTime;

/** A sign-in account. The password is never stored, only its PBKDF2 hash. */
public record AppUser(int id, String username, String fullName, Role role, String passwordHash, boolean active,
                      int failedLogins, LocalDateTime lockedUntil, LocalDateTime lastLogin) {

    public boolean isLockedAt(LocalDateTime now) { return lockedUntil != null && lockedUntil.isAfter(now); }

    // Getters for JSP EL, which reads bean-style properties.
    public String getUsername() { return username; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public boolean isActive() { return active; }
    public int getFailedLogins() { return failedLogins; }
    public String getLockedUntilText() { return Fmt.dateTime(lockedUntil); }
    public String getLastLoginText() { return lastLogin == null ? "Never" : Fmt.dateTime(lastLogin); }
}
