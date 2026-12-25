<?php
declare(strict_types=1);

use PHPUnit\Framework\TestCase;
use ToolTrack\ApiClient;
use ToolTrack\RecertPlanner;

final class RecertPlannerTest extends TestCase
{
    private DateTimeImmutable $today;

    protected function setUp(): void
    {
        $this->today = new DateTimeImmutable('2026-12-25');
    }

    private function tool(int $id, string $serial, string $certDue, string $status = 'AVAILABLE'): array
    {
        return ['id' => $id, 'serialNo' => $serial, 'toolType' => 'MWD tool', 'baseName' => 'Labuan Base', 'status' => $status, 'certDue' => $certDue];
    }

    public function testPicksDueToolsAtABaseWithoutAPlannedCertification(): void
    {
        $tools = [
            $this->tool(1, 'MWD-2215', '2026-12-21'),                   // expired: yes
            $this->tool(2, 'JAR-4401', '2027-01-03'),                   // due in 9 days: yes
            $this->tool(3, 'WL-1088', '2027-12-25'),                    // a year away: no
            $this->tool(4, 'MTR-3118', '2027-01-19', 'ON_JOB'),         // on a rig: no
            $this->tool(5, 'JAR-4417', '2026-12-13', 'IN_MAINTENANCE'), // already planned: no
        ];
        $planned = [['toolId' => 5, 'type' => 'CERTIFICATION']];
        $c = RecertPlanner::candidates($tools, $planned, $this->today, 45);
        $this->assertSame(['MWD-2215', 'JAR-4401'], array_column($c, 'serialNo'));
        $this->assertSame(-4, $c[0]['daysLeft']);
    }

    public function testValidationCatchesEveryProblem(): void
    {
        $this->assertSame([], RecertPlanner::validate(['1'], '2027-01-05', 'Kumar Selvam', [1, 2], $this->today));
        $e = RecertPlanner::validate([], '2026-12-01', 'Somebody', [1], $this->today);
        $this->assertSame(['tools', 'dueDate', 'assignee'], array_keys($e));
        $this->assertStringContainsString('no longer', RecertPlanner::validate(['9'], '2027-01-05', 'Kumar Selvam', [1], $this->today)['tools']);
        $this->assertStringContainsString('format', RecertPlanner::validate(['1'], '05/01/2027', 'Kumar Selvam', [1], $this->today)['dueDate']);
        $this->assertStringContainsString('90 days', RecertPlanner::validate(['1'], '2027-06-01', 'Kumar Selvam', [1], $this->today)['dueDate']);
    }

    public function testExpiredCertificatesGetHighPriority(): void
    {
        $expired = RecertPlanner::workOrder(['id' => 1, 'daysLeft' => -4], '2027-01-05', 'Kumar Selvam', 'Farah Nadia');
        $this->assertSame('HIGH', $expired['priority']);
        $this->assertSame('CERTIFICATION', $expired['type']);
        $this->assertSame('Farah Nadia', $expired['actor']);
        $this->assertSame('MEDIUM', RecertPlanner::workOrder(['id' => 2, 'daysLeft' => 9], '2027-01-05', 'Kumar Selvam', 'Farah Nadia')['priority']);
    }

    public function testPostSendsTheApiKeyAndReturnsApiErrorsInsteadOfThrowing(): void
    {
        $seen = [];
        $client = new ApiClient('http://api', null, 'secret-key', function (string $url, string $json, array $headers) use (&$seen) {
            $seen = [$url, json_decode($json, true), $headers];
            return [409, '{"error":"MTR-3118 is on job"}'];
        });
        $r = $client->post('work-orders', ['toolId' => 10]);
        $this->assertSame('http://api/work-orders', $seen[0]);
        $this->assertSame(['toolId' => 10], $seen[1]);
        $this->assertContains('X-API-Key: secret-key', $seen[2]);
        $this->assertSame(409, $r['status']);
        $this->assertSame('MTR-3118 is on job', $r['data']['error']);
    }

    public function testPostWithoutAKeyOrWithAServerErrorThrows(): void
    {
        $this->expectException(RuntimeException::class);
        (new ApiClient('http://api'))->post('work-orders', []);
    }

    public function testReadsEveryPageOfOpenCertifications(): void
    {
        $pages = [1 => '{"items":[{"toolId":1}],"totalPages":2}', 2 => '{"items":[{"toolId":2}],"totalPages":2}'];
        $client = new ApiClient('http://api', function (string $url) use ($pages) {
            parse_str((string) parse_url($url, PHP_URL_QUERY), $q);
            return [200, $pages[(int) $q['page']]];
        });
        $this->assertSame([1, 2], array_column($client->openCertifications(), 'toolId'));
    }
}
