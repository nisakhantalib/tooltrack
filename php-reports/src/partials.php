<?php
declare(strict_types=1);

/** Shared sidebar layout, so the PHP pages look like the Java app they sit next to. */
function page_start(string $title, string $crumb, string $active, string $appUrl): void
{
    $nav = [
        'dashboard' => ['index.php', 'Certificate expiry', '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="M12 8v4M12 16h.01"/>'],
        'plan' => ['plan.php', 'Recertification planner', '<rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18M9 16l2 2 4-4"/>'],
        'report' => ['report.php', 'Printable list', '<path d="M6 9V2h12v7"/><path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/><rect x="6" y="14" width="12" height="8"/>'],
    ];
    ?>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><?= e($title) ?> · ToolTrack Analytics</title>
    <link rel="stylesheet" href="assets/style.css">
</head>
<body>
<div class="app">
<aside class="sidebar">
    <a class="brand" href="index.php">
        <span class="brand-mark"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M3 3v18h18"/><path d="M18 17V9M13 17V5M8 17v-3"/></svg></span>
        <span><b>ToolTrack</b><small>Analytics · PHP module</small></span>
    </a>
    <nav class="nav" aria-label="Main">
        <div class="nav-label">Analytics</div>
        <?php foreach ($nav as $key => [$href, $label, $icon]): ?>
            <a href="<?= e($href) ?>" class="<?= $key === $active ? 'active' : '' ?>"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><?= $icon ?></svg><?= e($label) ?></a>
        <?php endforeach; ?>
        <div class="nav-label">Operations</div>
        <a href="<?= e($appUrl) ?>"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>Back to ToolTrack</a>
    </nav>
    <div class="sidebar-foot">Personal portfolio project.<br>All tools, bases and people are fictional sample data.</div>
</aside>
<div class="main">
<header class="topbar">
    <div>
        <div class="crumbs"><?= e($crumb) ?></div>
        <h1><?= e($title) ?></h1>
    </div>
</header>
<main class="content">
    <?php
}

function page_end(): void
{
    ?>
</main>
</div>
</div>
    <?php
}
