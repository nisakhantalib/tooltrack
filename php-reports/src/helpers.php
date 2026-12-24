<?php
declare(strict_types=1);

/** Escape text for HTML output, so data like "<script>" is shown as text and never runs. */
function e(mixed $value): string
{
    return htmlspecialchars((string) $value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

/** Turn IN_MAINTENANCE into "In maintenance" for display. */
function label(string $status): string
{
    return ucfirst(strtolower(str_replace('_', ' ', $status)));
}

/** "expired 4 days ago", "due today", "due in 18 days". */
function due_text(int $daysLeft): string
{
    return match (true) {
        $daysLeft < -1 => 'expired ' . -$daysLeft . ' days ago',
        $daysLeft === -1 => 'expired yesterday',
        $daysLeft === 0 => 'due today',
        $daysLeft === 1 => 'due tomorrow',
        default => "due in $daysLeft days",
    };
}
