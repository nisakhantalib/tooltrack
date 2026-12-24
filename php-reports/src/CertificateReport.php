<?php
declare(strict_types=1);

namespace ToolTrack;

use DateTimeImmutable;

/**
 * Certificate expiry analytics. Every serialised tool has a certificate (inspection or load test) with a due date;
 * a tool with an expired certificate can't be sent to a rig. These functions turn the tool list from the API
 * into the numbers the dashboard and the printable list show. "Today" is passed in so tests can fix it.
 */
final class CertificateReport
{
    public const BUCKETS = ['Expired', 'Due in 30 days', '31 to 90 days', '91 to 180 days', 'More than 180 days'];

    /** Days until the certificate is due: negative when expired, 0 on the due date. */
    public static function daysLeft(array $tool, DateTimeImmutable $today): int
    {
        $due = new DateTimeImmutable($tool['certDue']);
        $days = (int) $today->setTime(0, 0)->diff($due->setTime(0, 0))->days;
        return $due < $today->setTime(0, 0) ? -$days : $days;
    }

    public static function bucket(int $daysLeft): string
    {
        return match (true) {
            $daysLeft < 0 => self::BUCKETS[0],
            $daysLeft <= 30 => self::BUCKETS[1],
            $daysLeft <= 90 => self::BUCKETS[2],
            $daysLeft <= 180 => self::BUCKETS[3],
            default => self::BUCKETS[4],
        };
    }

    /**
     * Number of tools in each expiry bucket, overall and per base.
     * @return array{total:int, buckets:array<string,int>, byBase:array<string,array<string,int>>}
     */
    public static function summarise(array $tools, DateTimeImmutable $today): array
    {
        $buckets = array_fill_keys(self::BUCKETS, 0);
        $byBase = [];
        foreach ($tools as $t) {
            $b = self::bucket(self::daysLeft($t, $today));
            $buckets[$b]++;
            $byBase[$t['baseName']] ??= array_fill_keys(self::BUCKETS, 0);
            $byBase[$t['baseName']][$b]++;
        }
        ksort($byBase);
        return ['total' => count($tools), 'buckets' => $buckets, 'byBase' => $byBase];
    }

    /**
     * Certificates falling due in each of the next N months (this month first), for the workload chart.
     * Expired certificates are counted separately under "Overdue".
     * @return array<string,int> e.g. ['Overdue' => 2, 'Dec 2026' => 3, 'Jan 2027' => 1, ...]
     */
    public static function dueByMonth(array $tools, DateTimeImmutable $today, int $months = 6): array
    {
        $start = $today->modify('first day of this month')->setTime(0, 0);
        $result = ['Overdue' => 0];
        for ($i = 0; $i < $months; $i++) {
            $result[$start->modify("+$i month")->format('M Y')] = 0;
        }
        foreach ($tools as $t) {
            if (self::daysLeft($t, $today) < 0) {
                $result['Overdue']++;
                continue;
            }
            $key = (new DateTimeImmutable($t['certDue']))->format('M Y');
            if (array_key_exists($key, $result)) {
                $result[$key]++;
            }
        }
        return $result;
    }

    /**
     * Tools whose certificate is expired or due within $withinDays, grouped by base, soonest first.
     * @return array<string, array<array<string,mixed>>>
     */
    public static function dueList(array $tools, DateTimeImmutable $today, int $withinDays): array
    {
        $groups = [];
        foreach ($tools as $t) {
            $left = self::daysLeft($t, $today);
            if ($left <= $withinDays) {
                $groups[$t['baseName']][] = $t + ['daysLeft' => $left];
            }
        }
        ksort($groups);
        foreach ($groups as &$list) {
            usort($list, fn ($a, $b) => $a['daysLeft'] <=> $b['daysLeft']);
        }
        return $groups;
    }

    /**
     * The same tools as dueList() in one list, most urgent first (the longest-expired at the top).
     * @return array<array<string,mixed>>
     */
    public static function mostUrgent(array $tools, DateTimeImmutable $today, int $withinDays): array
    {
        $list = array_merge(...array_values(self::dueList($tools, $today, $withinDays)) ?: [[]]);
        usort($list, fn ($a, $b) => [$a['daysLeft'], $a['serialNo']] <=> [$b['daysLeft'], $b['serialNo']]);
        return $list;
    }
}
