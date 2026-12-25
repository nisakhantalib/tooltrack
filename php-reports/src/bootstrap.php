<?php
declare(strict_types=1);

require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/ApiClient.php';
require_once __DIR__ . '/CertificateReport.php';
require_once __DIR__ . '/Session.php';
require_once __DIR__ . '/RecertPlanner.php';

$config = require __DIR__ . '/../config.php';
date_default_timezone_set($config['timezone']);
