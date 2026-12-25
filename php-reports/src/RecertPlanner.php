<?php
declare(strict_types=1);

namespace ToolTrack;

use DateTimeImmutable;

/**
 * Recertification planner: which tools need a certification work order, and checks on what the supervisor submits.
 * Pure functions on the API's data, so they are tested without a server.
 */
final class RecertPlanner
{
    public const TECHNICIANS = ['Aiman Hakim', 'Kumar Selvam', 'Siti Rahmah'];

    /**
     * Tools whose certificate has expired or falls due within $withinDays, that are at a base (a work order can't be
     * opened for a tool on a rig or in transit), and that don't already have an open certification work order.
     * Most urgent first.
     *
     * @param array<array<string,mixed>> $tools
     * @param array<array<string,mixed>> $openCertifications
     * @return array<array<string,mixed>> each tool plus daysLeft
     */
    public static function candidates(array $tools, array $openCertifications, DateTimeImmutable $today, int $withinDays): array
    {
        $planned = array_flip(array_map(fn ($w) => (int) $w['toolId'], $openCertifications));
        $out = [];
        foreach ($tools as $t) {
            if (isset($planned[(int) $t['id']]) || in_array($t['status'], ['ON_JOB', 'IN_TRANSIT'], true)) {
                continue;
            }
            $days = CertificateReport::daysLeft($t, $today);
            if ($days <= $withinDays) {
                $out[] = $t + ['daysLeft' => $days];
            }
        }
        usort($out, fn ($a, $b) => [$a['daysLeft'], $a['serialNo']] <=> [$b['daysLeft'], $b['serialNo']]);
        return $out;
    }

    /**
     * Checks the form. Returns field => message; empty when it's fine.
     *
     * @param array<mixed> $toolIds
     * @param array<int> $allowedIds the candidate ids shown on the page
     * @return array<string,string>
     */
    public static function validate(array $toolIds, string $dueDate, string $assignee, array $allowedIds, DateTimeImmutable $today): array
    {
        $errors = [];
        $ids = array_map('intval', $toolIds);
        if ($ids === []) {
            $errors['tools'] = 'Tick at least one tool.';
        } elseif (array_diff($ids, $allowedIds) !== []) {
            $errors['tools'] = 'One of the ticked tools no longer needs planning. Reload the page.';
        } elseif (count($ids) > 20) {
            $errors['tools'] = 'Plan at most 20 tools at a time.';
        }
        $d = DateTimeImmutable::createFromFormat('!Y-m-d', $dueDate);
        if ($d === false || $d->format('Y-m-d') !== $dueDate) {
            $errors['dueDate'] = 'Use the format YYYY-MM-DD.';
        } elseif ($d < $today) {
            $errors['dueDate'] = "The due date can't be in the past.";
        } elseif ($d > $today->modify('+90 days')) {
            $errors['dueDate'] = 'Plan within the next 90 days.';
        }
        if (!in_array($assignee, self::TECHNICIANS, true)) {
            $errors['assignee'] = 'Choose a technician.';
        }
        return $errors;
    }

    /** The JSON body for POST /api/work-orders. Expired certificates get HIGH priority. */
    public static function workOrder(array $tool, string $dueDate, string $assignee, string $actor): array
    {
        return [
            'toolId' => $tool['id'],
            'type' => 'CERTIFICATION',
            'title' => 'Recertify: load test and inspection',
            'description' => 'Planned in the recertification planner. Certificate ' . due_text((int) $tool['daysLeft']) . '.',
            'priority' => $tool['daysLeft'] < 0 ? 'HIGH' : 'MEDIUM',
            'assignee' => $assignee,
            'dueDate' => $dueDate,
            'actor' => $actor,
        ];
    }
}
