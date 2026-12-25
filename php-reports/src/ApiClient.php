<?php
declare(strict_types=1);

namespace ToolTrack;

use RuntimeException;

/**
 * Talks to the ToolTrack REST API (Spring MVC on Tomcat): JSON reads, and writes with the X-API-Key header.
 * Both transports are injectable so tests can pass fakes instead of making real HTTP calls.
 */
final class ApiClient
{
    /** @var callable(string): array{0:int,1:string} */
    private $transport;
    /** @var callable(string, string, array<string>): array{0:int,1:string} */
    private $poster;

    public function __construct(private string $baseUrl, ?callable $transport = null, private string $apiKey = '', ?callable $poster = null)
    {
        $this->baseUrl = rtrim($baseUrl, '/');
        $this->transport = $transport ?? [self::class, 'curlGet'];
        $this->poster = $poster ?? [self::class, 'curlPost'];
    }

    /**
     * POSTs JSON. Doesn't throw for 400 or 409, because those carry the API's explanation (for example which field
     * is wrong), which the page shows next to the tool it concerns.
     *
     * @return array{status:int, data:array<mixed>}
     */
    public function post(string $path, array $body): array
    {
        if ($this->apiKey === '') {
            throw new RuntimeException('TOOLTRACK_API_KEY is not set, so the PHP module can\'t make changes');
        }
        $url = $this->baseUrl . '/' . ltrim($path, '/');
        [$status, $raw] = ($this->poster)($url, json_encode($body, JSON_THROW_ON_ERROR),
            ['Content-Type: application/json', 'Accept: application/json', 'X-API-Key: ' . $this->apiKey]);
        $data = json_decode($raw, true);
        if (!is_array($data)) {
            throw new RuntimeException("API returned HTTP $status with invalid JSON for $url");
        }
        if ($status >= 500 || $status === 401) {
            throw new RuntimeException("API returned HTTP $status for $url: " . ($data['error'] ?? ''));
        }
        return ['status' => $status, 'data' => $data];
    }

    /**
     * Every open certification work order. The API pages its results (12 per page), so this reads every page.
     *
     * @return array<array<string,mixed>>
     */
    public function openCertifications(): array
    {
        $all = [];
        $page = 1;
        do {
            $p = $this->get('work-orders', ['status' => 'OPEN_ALL', 'type' => 'CERTIFICATION', 'page' => $page]);
            $all = array_merge($all, $p['items'] ?? []);
            $page++;
        } while ($page <= ($p['totalPages'] ?? 1) && $page <= 50);
        return $all;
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
    private static function curlPost(string $url, string $json, array $headers): array
    {
        $ch = curl_init($url);
        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_POST => true,
            CURLOPT_POSTFIELDS => $json,
            CURLOPT_CONNECTTIMEOUT => 3,
            CURLOPT_TIMEOUT => 15,
            CURLOPT_HTTPHEADER => $headers,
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
