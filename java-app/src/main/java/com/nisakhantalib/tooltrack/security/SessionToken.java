package com.nisakhantalib.tooltrack.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * The sign-in cookie: "v1.&lt;payload&gt;.&lt;signature&gt;", both parts base64url.
 * The payload is "username|ROLE|Full Name|expiry in epoch seconds"; the signature is HMAC-SHA256 of the payload
 * with SESSION_SECRET. Any copy of the app (and the PHP module) can check it without a shared session store.
 * The role in the payload is only a hint for the PHP module; the Java app re-reads the account on every request,
 * so a deactivated account loses access at once.
 */
public final class SessionToken {
    public static final String COOKIE = "TT_AUTH";
    private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DEC = Base64.getUrlDecoder();

    public record Claims(String username, String role, String fullName, long expiresAt) { }

    private final byte[] secret;

    public SessionToken(String secret) {
        if (secret == null || secret.length() < 32) throw new IllegalArgumentException("SESSION_SECRET must be at least 32 characters");
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issue(String username, String role, String fullName, Instant expiresAt) {
        String payload = String.join("|", username, role, fullName.replace("|", " "), String.valueOf(expiresAt.getEpochSecond()));
        String p = ENC.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return "v1." + p + "." + ENC.encodeToString(sign(p));
    }

    /** The claims if the signature is right and the token hasn't expired; otherwise empty. */
    public Optional<Claims> verify(String token, Instant now) {
        if (token == null) return Optional.empty();
        String[] parts = token.split("\\.");
        if (parts.length != 3 || !"v1".equals(parts[0])) return Optional.empty();
        try {
            if (!MessageDigest.isEqual(sign(parts[1]), DEC.decode(parts[2]))) return Optional.empty();
            String[] f = new String(DEC.decode(parts[1]), StandardCharsets.UTF_8).split("\\|", -1);
            if (f.length != 4) return Optional.empty();
            long exp = Long.parseLong(f[3]);
            if (now.getEpochSecond() >= exp) return Optional.empty();
            return Optional.of(new Claims(f[0], f[1], f[2], exp));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
