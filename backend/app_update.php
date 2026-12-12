<?php
$nosecu=true;$nosession=true;define('IN_ADMIN',true);require __DIR__.'/includes/common.php';
header('Content-Type: application/json; charset=UTF-8');header('Cache-Control: no-store, no-cache, must-revalidate');
$release=json_decode($conf['app_release']??'',true);
if(!is_array($release) && is_file(__DIR__.'/app-update.json')) { $legacy=json_decode(file_get_contents(__DIR__.'/app-update.json'),true); if(is_array($legacy)){echo json_encode($legacy,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);exit;} }
if(!is_array($release)||empty($release['enabled'])||!is_array($release['manifest']??null)){echo '{"version":"0.0.0","notes":"当前未发布更新"}';exit;}
echo json_encode(array_intersect_key($release['manifest'],array_flip(['version','url','sha256','notes','sig'])),JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);
