package com.nisakhantalib.tooltrack.model;

import java.time.LocalDateTime;

/** One sign-in attempt from sign_in_log. */
public record SignInRecord(String username, LocalDateTime time, String outcome, String ipAddress) {
    public String getUsername() { return username; }
    public String getWhen() { return Fmt.dateTime(time); }
    public String getOutcome() { return outcome; }
    public boolean isSuccess() { return "SUCCESS".equals(outcome); }
    public String getIpAddress() { return ipAddress == null ? "" : ipAddress; }
}
