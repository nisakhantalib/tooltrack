<?php
declare(strict_types=1);

require __DIR__ . '/../src/bootstrap.php';
require __DIR__ . '/../src/partials.php';

use ToolTrack\ApiClient;
use ToolTrack\CertificateReport;

$today = new DateTimeImmutable('today');
$error = null;
try {
    $tools = (new ApiClient($config['api_url']))->tools();
    $s = CertificateReport::summarise($tools, $today);
    $months = CertificateReport::dueByMonth($tools, $today, 6);
    $soon = CertificateReport::mostUrgent($tools, $today, 30);
} catch (RuntimeException $ex) {
    $error = $ex->getMessage();
}
$chart = $error ? [] : array_map(fn ($m, $n) => ['label' => $m, 'count' => $n, 'overdue' => $m === 'Overdue'], array_keys($months), $months);
$tones = ['tone-red', 'tone-amber', 'tone-blue', 'tone-green', 'tone-green'];

page_start('Certificate expiry', 'Analytics · as of ' . $today->format('j F Y'), 'dashboard', $config['app_url']);
?>
<?php if ($error): ?>
    <div class="alert error" role="alert">Can't load data: <?= e($error) ?>. Check that Tomcat is running and TOOLTRACK_API_URL is right.</div>
<?php else: ?>
    <div class="kpis even">
        <?php foreach (CertificateReport::BUCKETS as $i => $b): ?>
            <div class="card kpi <?= $i === 0 && $s['buckets'][$b] > 0 ? 'warn' : '' ?>">
                <div class="lbl"><span class="dot <?= e($tones[$i]) ?>"></span><?= e($b) ?></div>
                <div class="num"><?= e($s['buckets'][$b]) ?></div>
                <div class="note">of <?= e($s['total']) ?> tools</div>
            </div>
        <?php endforeach; ?>
    </div>

    <div class="grid-2">
        <section class="card">
            <div class="card-head"><h2>Certificates falling due</h2><span class="sub">by month, drawn with D3.js · plan recertification workload</span></div>
            <div class="chart-box"><div id="chart" role="img" aria-label="Column chart of certificates due per month"></div></div>
        </section>
        <section class="card">
            <div class="card-head"><h2>Expired or due in 30 days</h2><a class="sub" href="report.php?within=30">printable list</a></div>
            <?php if (!$soon): ?>
                <div class="empty">Nothing due in the next 30 days.</div>
            <?php else: ?>
                <ul class="attention">
                    <?php foreach ($soon as $t): ?>
                        <li><span class="badge-icon <?= $t['daysLeft'] < 0 ? 'tone-red' : 'tone-amber' ?>"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg></span>
                            <div><span class="what mono"><?= e($t['serialNo']) ?></span> <?= e(due_text($t['daysLeft'])) ?>
                            <div class="why"><?= e($t['toolType'] . ' · ' . $t['baseName'] . ' · ' . label($t['status'])) ?></div></div></li>
                    <?php endforeach; ?>
                </ul>
            <?php endif; ?>
        </section>
    </div>

    <section class="card">
        <div class="card-head"><h2>Certificate status by base</h2></div>
        <div class="table-wrap">
            <table class="grid">
                <thead><tr><th>Base</th><?php foreach (CertificateReport::BUCKETS as $b): ?><th><?= e($b) ?></th><?php endforeach; ?><th>Total</th></tr></thead>
                <tbody>
                <?php foreach ($s['byBase'] as $base => $counts): ?>
                    <tr class="<?= $counts['Expired'] > 0 ? 'flag' : '' ?>">
                        <td class="strong"><?= e($base) ?></td>
                        <?php foreach ($counts as $n): ?><td><?= $n === 0 ? '<span class="muted">-</span>' : e($n) ?></td><?php endforeach; ?>
                        <td class="strong"><?= e(array_sum($counts)) ?></td>
                    </tr>
                <?php endforeach; ?>
                </tbody>
            </table>
        </div>
    </section>
<?php endif; ?>
<?php page_end(); ?>
<script type="application/json" id="chart-data"><?= json_encode($chart, JSON_HEX_TAG | JSON_HEX_AMP | JSON_HEX_APOS | JSON_HEX_QUOT) ?></script>
<script src="assets/vendor/d3.min.js"></script>
<script src="assets/chart.js"></script>
</body>
</html>
