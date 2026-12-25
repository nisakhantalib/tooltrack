<?php
declare(strict_types=1);

require __DIR__ . '/../src/bootstrap.php';
require __DIR__ . '/../src/partials.php';

use ToolTrack\ApiClient;
use ToolTrack\RecertPlanner;
use ToolTrack\Session;

// Recertification planner: a supervisor ticks the tools that need recertifying, picks a technician and a date,
// and the page creates one certification work order per tool through the Java REST API.

const WITHIN_DAYS = 45;
const CSRF_COOKIE = 'TT_PHP_CSRF';

$https = ($_SERVER['HTTPS'] ?? '') === 'on' || ($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '') === 'https';
$csrf = $_COOKIE[CSRF_COOKIE] ?? '';
if (!preg_match('/^[A-Za-z0-9_-]{43}$/', $csrf)) {
    $csrf = Session::b64url(random_bytes(32));
    setcookie(CSRF_COOKIE, $csrf, ['path' => '/analytics', 'httponly' => true, 'samesite' => 'Lax', 'secure' => $https]);
}

$me = (new Session($config['session_secret']))->verify($_COOKIE[Session::COOKIE] ?? null, time());
$isSupervisor = $me !== null && $me['role'] === 'SUPERVISOR';
$today = new DateTimeImmutable('today');
$api = new ApiClient($config['api_url'], null, $config['api_key']);

$error = null;
$errors = [];
$results = [];
$form = ['tools' => [], 'dueDate' => $today->modify('+7 days')->format('Y-m-d'), 'assignee' => RecertPlanner::TECHNICIANS[0]];
try {
    $candidates = RecertPlanner::candidates($api->tools(), $api->openCertifications(), $today, WITHIN_DAYS);
    $byId = array_column($candidates, null, 'id');

    if ($_SERVER['REQUEST_METHOD'] === 'POST') {
        if (!hash_equals($csrf, (string) ($_POST['_csrf'] ?? ''))) {
            http_response_code(403);
            $error = 'The form expired. Reload the page and try again.';
        } elseif (!$isSupervisor) {
            http_response_code(403);
            $error = 'Only a base supervisor can plan recertifications.';
        } else {
            $form = ['tools' => array_values((array) ($_POST['tools'] ?? [])), 'dueDate' => (string) ($_POST['dueDate'] ?? ''),
                'assignee' => (string) ($_POST['assignee'] ?? '')];
            $errors = RecertPlanner::validate($form['tools'], $form['dueDate'], $form['assignee'], array_keys($byId), $today);
            if ($errors) {
                http_response_code(400);
            } else {
                foreach (array_map('intval', $form['tools']) as $id) {
                    $r = $api->post('work-orders', RecertPlanner::workOrder($byId[$id], $form['dueDate'], $form['assignee'], $me['fullName']));
                    $results[] = ['serialNo' => $byId[$id]['serialNo'], 'ok' => $r['status'] === 201,
                        'text' => $r['status'] === 201 ? 'WO-' . str_pad((string) $r['data']['id'], 5, '0', STR_PAD_LEFT) . ' opened'
                            : ($r['data']['error'] ?? 'Not created') . (isset($r['data']['fields']) ? ': ' . implode(' ', $r['data']['fields']) : '')];
                }
                // Read again, so tools that now have a work order drop off the list.
                $candidates = RecertPlanner::candidates($api->tools(), $api->openCertifications(), $today, WITHIN_DAYS);
                $form['tools'] = [];
            }
        }
    }
} catch (RuntimeException $ex) {
    $error = $ex->getMessage();
    $candidates = [];
}

page_start('Recertification planner', 'Analytics · plan certification work for the next ' . WITHIN_DAYS . ' days', 'plan', $config['app_url']);
?>
<?php if ($error): ?><div class="alert error" role="alert"><?= e($error) ?></div><?php endif; ?>
<?php if ($results): ?>
    <div class="alert <?= in_array(false, array_column($results, 'ok'), true) ? 'error' : 'ok' ?>" role="status">
        <div><?php foreach ($results as $r): ?><div><b class="mono"><?= e($r['serialNo']) ?></b>: <?= e($r['text']) ?></div><?php endforeach; ?></div>
    </div>
<?php endif; ?>

<?php if ($me === null): ?>
    <div class="alert info">Sign in to ToolTrack to plan work. <a href="<?= e($config['app_url']) ?>login">Sign in</a> as farah (supervisor) with password demo1234, then come back.</div>
<?php elseif (!$isSupervisor): ?>
    <div class="alert info">Signed in as <?= e($me['fullName']) ?>. Only base supervisors can plan recertifications, so the list below is read-only.</div>
<?php endif; ?>

<form method="post" action="plan.php" class="card">
    <input type="hidden" name="_csrf" value="<?= e($csrf) ?>">
    <div class="card-head"><h2>Tools needing a certification work order</h2>
        <span class="sub">Expired or due within <?= WITHIN_DAYS ?> days, at a base, with no certification already planned</span></div>
    <?php if (!$candidates): ?>
        <div class="empty">Nothing to plan: every tool due soon already has a certification work order.</div>
    <?php else: ?>
        <?php if (isset($errors['tools'])): ?><div class="field-error" style="padding:12px 20px 0"><?= e($errors['tools']) ?></div><?php endif; ?>
        <table class="grid">
            <thead><tr><th></th><th>Tool</th><th>Base</th><th>Status</th><th>Certificate</th></tr></thead>
            <tbody>
            <?php foreach ($candidates as $t): ?>
                <tr>
                    <td><input type="checkbox" name="tools[]" value="<?= e($t['id']) ?>" aria-label="Plan <?= e($t['serialNo']) ?>"
                        <?= in_array((string) $t['id'], array_map('strval', $form['tools']), true) ? 'checked' : '' ?> <?= $isSupervisor ? '' : 'disabled' ?>></td>
                    <td><b class="mono"><?= e($t['serialNo']) ?></b><span class="sub"><?= e($t['toolType']) ?></span></td>
                    <td><?= e($t['baseName']) ?></td>
                    <td><?= e(label($t['status'])) ?></td>
                    <td class="<?= $t['daysLeft'] < 0 ? 'late' : '' ?>"><?= e(due_text((int) $t['daysLeft'])) ?></td>
                </tr>
            <?php endforeach; ?>
            </tbody>
        </table>
        <?php if ($isSupervisor): ?>
        <div class="plan-form">
            <label>Technician
                <select name="assignee"><?php foreach (RecertPlanner::TECHNICIANS as $p): ?>
                    <option <?= $p === $form['assignee'] ? 'selected' : '' ?>><?= e($p) ?></option><?php endforeach; ?></select>
                <?php if (isset($errors['assignee'])): ?><span class="field-error"><?= e($errors['assignee']) ?></span><?php endif; ?>
            </label>
            <label>Due date
                <input type="date" name="dueDate" value="<?= e($form['dueDate']) ?>" min="<?= e($today->format('Y-m-d')) ?>">
                <?php if (isset($errors['dueDate'])): ?><span class="field-error"><?= e($errors['dueDate']) ?></span><?php endif; ?>
            </label>
            <button class="btn" type="submit">Create work orders</button>
        </div>
        <p class="sub" style="padding:0 20px 16px">Each tool gets one certification work order in ToolTrack, created through the REST API under your name.
            Expired certificates get high priority.</p>
        <?php endif; ?>
    <?php endif; ?>
</form>
<?php page_end(); ?>
