<?php
declare(strict_types=1);

require __DIR__ . '/../src/bootstrap.php';
require __DIR__ . '/../src/partials.php';

use ToolTrack\ApiClient;
use ToolTrack\CertificateReport;

$today = new DateTimeImmutable('today');
$allowed = [30, 60, 90, 180];
$within = (int) ($_GET['within'] ?? 60);
if (!in_array($within, $allowed, true)) {
    $within = 60;
}
$error = null;
try {
    $groups = CertificateReport::dueList((new ApiClient($config['api_url']))->tools(), $today, $within);
} catch (RuntimeException $ex) {
    $error = $ex->getMessage();
}

page_start('Certificate expiry list', 'Analytics / Printable list', 'report', $config['app_url']);
?>
<div class="print-head"><strong>ToolTrack · certificates expired or due within <?= e($within) ?> days</strong> · printed <?= e($today->format('j F Y')) ?></div>
<form class="card toolbar no-print" method="get" action="report.php">
    <div class="field"><label for="within">Show certificates expired or due within</label>
        <select id="within" name="within">
            <?php foreach ($allowed as $d): ?><option value="<?= e($d) ?>" <?= $d === $within ? 'selected' : '' ?>><?= e($d) ?> days</option><?php endforeach; ?>
        </select></div>
    <button class="btn" type="submit">Show</button>
    <button class="btn secondary" type="button" onclick="window.print()">Print</button>
</form>
<?php if ($error): ?>
    <div class="alert error" role="alert">Can't load data: <?= e($error) ?></div>
<?php elseif (!$groups): ?>
    <div class="card"><div class="empty">No certificates expired or due within <?= e($within) ?> days.</div></div>
<?php else: ?>
    <div class="stack">
    <?php foreach ($groups as $base => $list): ?>
        <section class="card">
            <div class="card-head"><h2><?= e($base) ?></h2><span class="sub"><?= e(count($list)) ?> tool<?= count($list) === 1 ? '' : 's' ?></span></div>
            <div class="table-wrap">
                <table class="grid">
                    <thead><tr><th>Serial</th><th>Tool type</th><th>Status</th><th>Certificate due</th><th>Days</th></tr></thead>
                    <tbody>
                    <?php foreach ($list as $t): ?>
                        <tr class="<?= $t['daysLeft'] < 0 ? 'flag' : '' ?>">
                            <td class="mono strong"><?= e($t['serialNo']) ?></td>
                            <td><?= e($t['toolType']) ?></td>
                            <td><span class="tag s-<?= e($t['status']) ?>"><?= e(label($t['status'])) ?></span></td>
                            <td><?= e((new DateTimeImmutable($t['certDue']))->format('j M Y')) ?></td>
                            <td><span class="tag plain <?= $t['daysLeft'] < 0 ? 'cert-expired' : 'cert-soon' ?>"><?= e(due_text($t['daysLeft'])) ?></span></td>
                        </tr>
                    <?php endforeach; ?>
                    </tbody>
                </table>
            </div>
        </section>
    <?php endforeach; ?>
    </div>
<?php endif; ?>
<?php page_end(); ?>
</body>
</html>
