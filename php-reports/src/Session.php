<?php
declare(strict_types=1);

namespace ToolTrack;

/**
 * Reads the Java app's sign-in cookie (TT_AUTH), so the PHP module knows who is signed in without its own login.
 * Format: "v1.<payload>.<signature>", base64url; payload "username|ROLE|Full Name|expiry"; signature HMAC-SHA256
 * with the shared SESSION_SECRET. Same rules as SessionToken.java, and a test in each language checks one fixed token.
 */
final class Session
{
    public const COOKIE = 'TT_AUTH';

    public function __construct(private string $secret)
    {
    }

    /** @return array{username:string, role:string, fullName:string, expiresAt:int}|null */
    public function verify(?string $token, int $now): ?array
    {
        if ($this->secret === '' || $token === null) {
            return null;
        }
        $parts = explode('.', $token);
        if (count($parts) !== 3 || $parts[0] !== 'v1') {
            return null;
        }
        $expected = self::b64url(hash_hmac('sha256', $parts[1], $this->secret, true));
        if (!hash_equals($expected, $parts[2])) {
            return null;
        }
        $payload = self::unb64url($parts[1]);
        $f = $payload === null ? [] : explode('|', $payload);
        if (count($f) !== 4 || !ctype_digit($f[3]) || $now >= (int) $f[3]) {
            return null;
        }
        return ['username' => $f[0], 'role' => $f[1], 'fullName' => $f[2], 'expiresAt' => (int) $f[3]];
    }

    public static function b64url(string $bytes): string
    {
        return rtrim(strtr(base64_encode($bytes), '+/', '-_'), '=');
    }

    private static function unb64url(string $text): ?string
    {
        $raw = base64_decode(strtr($text, '-_', '+/'), true);
        return $raw === false ? null : $raw;
    }
}
