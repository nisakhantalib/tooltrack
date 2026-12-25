package com.nisakhantalib.tooltrack.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Password hashing and the signed sign-in cookie, without Spring. */
class SecurityTest {
    private static final String SECRET = "test-secret-that-is-at-least-32-characters-long";

    @Test
    void passwordHashesAreSaltedAndVerify() {
        String a = Passwords.hash("demo1234", 1000);
        String b = Passwords.hash("demo1234", 1000);
        assertNotEquals(a, b, "a random salt makes each hash different");
        assertTrue(a.startsWith("pbkdf2_sha256$1000$"));
        assertTrue(Passwords.verify("demo1234", a));
        assertFalse(Passwords.verify("demo12345", a));
        assertFalse(Passwords.verify("demo1234", "not-a-hash"));
        assertFalse(Passwords.verify(null, a));
    }

    @Test
    void theSeedHashesUseTheRecommendedIterationCount() {
        assertEquals(600_000, Passwords.ITERATIONS);
    }

    @Test
    void aTokenRoundTripsUntilItExpires() {
        SessionToken tokens = new SessionToken(SECRET);
        Instant now = Instant.parse("2026-12-25T08:00:00Z");
        String t = tokens.issue("farah", "SUPERVISOR", "Farah Nadia", now.plusSeconds(3600));
        SessionToken.Claims c = tokens.verify(t, now).orElseThrow();
        assertEquals("farah", c.username());
        assertEquals("SUPERVISOR", c.role());
        assertEquals("Farah Nadia", c.fullName());
        assertTrue(tokens.verify(t, now.plusSeconds(3600)).isEmpty(), "expired at the expiry second");
    }

    @Test
    void anEditedOrForeignTokenIsRefused() {
        SessionToken tokens = new SessionToken(SECRET);
        Instant now = Instant.now();
        String t = tokens.issue("aiman", "TECHNICIAN", "Aiman Hakim", now.plusSeconds(600));
        String[] parts = t.split("\\.");
        // Change the role in the payload but keep the old signature: the signature no longer matches.
        String forged = parts[0] + "." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
            ("aiman|SUPERVISOR|Aiman Hakim|" + now.plusSeconds(600).getEpochSecond()).getBytes()) + "." + parts[2];
        assertTrue(tokens.verify(forged, now).isEmpty());
        assertTrue(new SessionToken(SECRET + "-other").verify(t, now).isEmpty(), "signed with another secret");
        assertTrue(tokens.verify("garbage", now).isEmpty());
        assertTrue(tokens.verify(null, now).isEmpty());
    }

    /** The PHP module reads this cookie too: php-reports/tests/SessionTest.php verifies exactly this string. */
    @Test
    void theTokenFormatMatchesThePhpModule() {
        SessionToken tokens = new SessionToken("contract-test-secret-shared-by-java-and-php");
        assertEquals("v1.ZmFyYWh8U1VQRVJWSVNPUnxGYXJhaCBOYWRpYXw0MTAyNDQ0ODAw.X6_IQ1fYjqnA5UtbYJxsla740F94DAelIIUo8WjEKpc",
            tokens.issue("farah", "SUPERVISOR", "Farah Nadia", Instant.ofEpochSecond(4_102_444_800L)));
    }

    @Test
    void aShortSecretIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SessionToken("short"));
    }
}
