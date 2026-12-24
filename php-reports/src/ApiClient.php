<?php
declare(strict_types=1);

namespace ToolTrack;

use RuntimeException;

/**
 * Reads JSON from the ToolTrack REST API (Spring MVC on Tomcat).
 * The transport is injectable so tests can pass a fake one instead of making real HTTP calls.
 */
final class ApiClient
{
    /** @var callable(string): array{0:int,1:string} */
    private $transport;

    public function __construct(private string $baseUrl, ?callable $transport = null)
    {
        $this->baseUrl = rtrim($baseUrl, '/');
        $this->transport = $transport ?? [self::class, 'curlGet'];
    }

    /** @return array<mixed> decoded JSON */
    public function get(string $path, array $query = []): array
    {
        $url = $this->baseUrl . '/' . ltrim($path, '/');
        if ($query !== []) {
            $url .= '?' . http_build_query($query);
        }
        [$status, $body] = ($this->transport)($url);
        if ($status !== 200) {
            throw new RuntimeException("API returned HTTP $status for $url");
        }
        $data = json_decode($body, true);
        if (!is_array($data)) {
            throw new RuntimeException("API returned invalid JSON for $url");
        }
        return $data;
    }

    /** @return array<array<string,mixed>> every tool, with serialNo, toolType, baseName, status and certDue */
    public function tools(): array
    {
        return $this->get('tools');
    }

    /** @return array{0:int,1:string} */
    private static function curlGet(string $url): array
    {
        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_CONNECTTIMEOUT => 3,
            CURLOPT_TIMEOUT => 10,
            CURLOPT_HTTPHEADER => ['Accept: application/json'],
        ]);
        $body = curl_exec($ch);
        if ($body === false) {
            $error = curl_error($ch);
            curl_close($ch);
            throw new RuntimeException("Can't reach the API at $url: $error");
        }
        $status = (int) curl_getinfo($ch, CURLINFO_RESPONSE_CODE);
        curl_close($ch);
        return [$status, (string) $body];
    }
}
