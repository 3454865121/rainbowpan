<?php
$nosecu = true;
$nosession = true;
define('IN_ADMIN', true);
require __DIR__.'/includes/common.php';
require SYSTEM_ROOT.'app_release_simple.php';
header('Content-Type: application/json; charset=UTF-8');
header('Cache-Control: no-store, no-cache, must-revalidate');
header('Pragma: no-cache');
header('X-Content-Type-Options: nosniff');
echo json_encode(appReleaseSimplePublic($conf), JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
