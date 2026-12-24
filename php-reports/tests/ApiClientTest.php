<?php
declare(strict_types=1);

use PHPUnit\Framework\TestCase;
use ToolTrack\ApiClient;

final class ApiClientTest extends TestCase
{
    public function testBuildsTheUrlAndDecodesJson(): void
    {
        $seen = null;
        $client = new ApiClient('http://localhost:8080/tooltrack/api/', function (string $url) use (&$seen) {
            $seen = $url;
            return [200, '[{"serialNo":"MWD-2215","certDue":"2026-12-21"}]'];
        });
        $tools = $client->tools();
        $this->assertSame('http://localhost:8080/tooltrack/api/tools', $seen);
        $this->assertSame('MWD-2215', $tools[0]['serialNo']);
    }

    public function testQueryStringIsEncoded(): void
    {
        $seen = null;
        $client = new ApiClient('http://api', function (string $url) use (&$seen) {
            $seen = $url;
            return [200, '[]'];
        });
        $client->get('tools', ['q' => 'MWD & JAR']);
        $this->assertSame('http://api/tools?q=MWD+%26+JAR', $seen);
    }

    public function testHttpErrorThrows(): void
    {
        $this->expectException(RuntimeException::class);
        (new ApiClient('http://api', fn () => [500, 'oops']))->tools();
    }

    public function testInvalidJsonThrows(): void
    {
        $this->expectException(RuntimeException::class);
        (new ApiClient('http://api', fn () => [200, '<html>']))->tools();
    }

    public function testOutputIsEscaped(): void
    {
        $this->assertSame('&lt;script&gt;alert(1)&lt;/script&gt;', e('<script>alert(1)</script>'));
    }
}
