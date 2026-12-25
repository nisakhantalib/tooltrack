<?php
declare(strict_types=1);

use PHPUnit\Framework\TestCase;
use ToolTrack\Session;

final class SessionTest extends TestCase
{
    // Issued by SessionToken.java with this secret; SecurityTest.java checks it produces exactly this string.
    private const SECRET = 'contract-test-secret-shared-by-java-and-php';
    private const JAVA_TOKEN = 'v1.ZmFyYWh8U1VQRVJWSVNPUnxGYXJhaCBOYWRpYXw0MTAyNDQ0ODAw.X6_IQ1fYjqnA5UtbYJxsla740F94DAelIIUo8WjEKpc';

    public function testReadsATokenSignedByTheJavaApp(): void
    {
        $claims = (new Session(self::SECRET))->verify(self::JAVA_TOKEN, 1_800_000_000);
        $this->assertSame(['username' => 'farah', 'role' => 'SUPERVISOR', 'fullName' => 'Farah Nadia', 'expiresAt' => 4102444800], $claims);
    }

    public function testRefusesAnExpiredTokenAWrongSecretAndEdits(): void
    {
        $s = new Session(self::SECRET);
        $this->assertNull($s->verify(self::JAVA_TOKEN, 4102444800), 'expired at the expiry second');
        $this->assertNull((new Session('another-secret'))->verify(self::JAVA_TOKEN, 1_800_000_000));
        [$v, $payload, $sig] = explode('.', self::JAVA_TOKEN);
        $forged = $v . '.' . Session::b64url('aiman|SUPERVISOR|Aiman Hakim|4102444800') . '.' . $sig;
        $this->assertNull($s->verify($forged, 1_800_000_000));
        $this->assertNull($s->verify('garbage', 1_800_000_000));
        $this->assertNull($s->verify(null, 1_800_000_000));
    }

    public function testNoSecretMeansNobodyIsSignedIn(): void
    {
        $this->assertNull((new Session(''))->verify(self::JAVA_TOKEN, 1_800_000_000));
    }
}
