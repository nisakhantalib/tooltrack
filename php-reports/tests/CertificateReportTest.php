<?php
declare(strict_types=1);

use PHPUnit\Framework\TestCase;
use ToolTrack\CertificateReport;

final class CertificateReportTest extends TestCase
{
    private DateTimeImmutable $today;

    protected function setUp(): void
    {
        $this->today = new DateTimeImmutable('2026-12-25');
    }

    private function tool(string $serial, string $certDue, string $base = 'Miri Base', string $status = 'AVAILABLE'): array
    {
        return ['serialNo' => $serial, 'toolType' => 'MWD tool', 'baseName' => $base, 'status' => $status, 'certDue' => $certDue];
    }

    public function testDaysLeftIsNegativeOnceExpired(): void
    {
        $this->assertSame(-4, CertificateReport::daysLeft($this->tool('A', '2026-12-21'), $this->today));
        $this->assertSame(0, CertificateReport::daysLeft($this->tool('B', '2026-12-25'), $this->today));
        $this->assertSame(18, CertificateReport::daysLeft($this->tool('C', '2027-01-12'), $this->today));
    }

    public function testBucketEdges(): void
    {
        $this->assertSame('Expired', CertificateReport::bucket(-1));
        $this->assertSame('Due in 30 days', CertificateReport::bucket(0));
        $this->assertSame('Due in 30 days', CertificateReport::bucket(30));
        $this->assertSame('31 to 90 days', CertificateReport::bucket(31));
        $this->assertSame('91 to 180 days', CertificateReport::bucket(180));
        $this->assertSame('More than 180 days', CertificateReport::bucket(181));
    }

    public function testSummaryCountsPerBucketAndBase(): void
    {
        $tools = [
            $this->tool('A', '2026-12-21', 'Labuan Base'),   // expired
            $this->tool('B', '2027-01-12', 'Labuan Base'),   // 18 days
            $this->tool('C', '2027-03-01'),                  // 66 days
            $this->tool('D', '2028-01-01'),                  // more than 180
        ];
        $s = CertificateReport::summarise($tools, $this->today);

        $this->assertSame(4, $s['total']);
        $this->assertSame([1, 1, 1, 0, 1], array_values($s['buckets']));
        $this->assertSame(['Labuan Base', 'Miri Base'], array_keys($s['byBase']));
        $this->assertSame(1, $s['byBase']['Labuan Base']['Expired']);
        $this->assertSame(1, $s['byBase']['Miri Base']['More than 180 days']);
    }

    public function testDueByMonthStartsThisMonthAndCountsOverdueSeparately(): void
    {
        $tools = [
            $this->tool('A', '2026-12-21'),   // overdue
            $this->tool('B', '2026-12-30'),   // Dec 2026
            $this->tool('C', '2027-01-12'),   // Jan 2027
            $this->tool('D', '2027-01-31'),   // Jan 2027
            $this->tool('E', '2027-09-01'),   // beyond 3 months: not shown
        ];
        $m = CertificateReport::dueByMonth($tools, $this->today, 3);
        $this->assertSame(['Overdue' => 1, 'Dec 2026' => 1, 'Jan 2027' => 2, 'Feb 2027' => 0], $m);
    }

    public function testDueListGroupsByBaseSoonestFirstAndRespectsTheWindow(): void
    {
        $tools = [
            $this->tool('A', '2027-01-12', 'Miri Base'),     // 18 days
            $this->tool('B', '2026-12-21', 'Miri Base'),     // expired 4 days ago
            $this->tool('C', '2027-01-20', 'Bintulu Yard'),  // 26 days
            $this->tool('D', '2027-06-01', 'Bintulu Yard'),  // outside 30 days
        ];
        $g = CertificateReport::dueList($tools, $this->today, 30);
        $this->assertSame(['Bintulu Yard', 'Miri Base'], array_keys($g));
        $this->assertSame(['B', 'A'], array_column($g['Miri Base'], 'serialNo'));
        $this->assertSame([-4, 18], array_column($g['Miri Base'], 'daysLeft'));
        $this->assertCount(1, $g['Bintulu Yard']);
    }

    public function testDueTextWording(): void
    {
        $this->assertSame('expired 4 days ago', due_text(-4));
        $this->assertSame('expired yesterday', due_text(-1));
        $this->assertSame('due today', due_text(0));
        $this->assertSame('due in 18 days', due_text(18));
    }

    public function testMostUrgentIsOneListLongestExpiredFirst(): void
    {
        $tools = [
            $this->tool('A', '2027-01-12', 'Miri Base'),     // 18 days
            $this->tool('B', '2026-12-13', 'Labuan Base'),   // expired 12 days ago
            $this->tool('C', '2026-12-30', 'Bintulu Yard'),  // 5 days
            $this->tool('D', '2027-06-01', 'Bintulu Yard'),  // outside the window
        ];
        $this->assertSame(['B', 'C', 'A'], array_column(CertificateReport::mostUrgent($tools, $this->today, 30), 'serialNo'));
        $this->assertSame([], CertificateReport::mostUrgent([], $this->today, 30));
    }
}
