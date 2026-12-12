<?php

define('IN_ADMIN', true);
include '../includes/common.php';
if (empty($islogin)) { header('Location: ./login.php'); exit; }
require SYSTEM_ROOT.'app_release_simple.php';
if (empty($_SESSION['app_release_csrf'])) $_SESSION['app_release_csrf'] = bin2hex(random_bytes(32));
$release = appReleaseSimpleResolve($conf);
$notice = '';
if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'POST') {
    try {
        if (!is_string($_POST['csrf_token'] ?? null) ||
            !hash_equals($_SESSION['app_release_csrf'], $_POST['csrf_token'])) {
            throw new InvalidArgumentException('页面已过期，请刷新后重试');
        }
        $release = appReleaseSimpleSave($_POST['action'] ?? '', $_POST['version'] ?? '',
            $_POST['notes'] ?? '', $_FILES['apk'] ?? null);
        $notice = $release['enabled'] ? '更新已发布。' : '已暂停发布。';
    } catch (Throwable $e) {
        $notice = $e instanceof InvalidArgumentException ? $e->getMessage() : '保存失败，原发布保持不变，请重试';
    }
}
function releaseEscape($value) { return htmlspecialchars((string)$value, ENT_QUOTES, 'UTF-8'); }
$title = 'App更新设置';
include './head.php';
$manifest = $release['manifest'] ?? [];
?>
<div class="container"><div class="col-xs-12 col-lg-9 center-block" style="float:none">
<section class="cloud-hero"><div><span class="cloud-eyebrow">站长专属</span><h1>App更新设置</h1><p>上传安装包，填写版本号和更新公告即可发布。</p></div></section>
<?php if ($notice !== '') { ?><div class="alert alert-info" role="status"><?php echo releaseEscape($notice); ?></div><?php } ?>
<div class="panel panel-default"><div class="panel-body">
<p class="a-status-line">当前状态：<?php echo !empty($release['enabled']) ? '<span class="label label-success">已发布</span>' : '<span class="label label-default">已暂停</span>'; ?></p>
<form class="form-horizontal" method="post" enctype="multipart/form-data">
<input type="hidden" name="csrf_token" value="<?php echo releaseEscape($_SESSION['app_release_csrf']); ?>">
<input type="hidden" name="MAX_FILE_SIZE" value="104857600">
<div class="form-group"><label class="control-label" for="release-version">版本号</label><div><input id="release-version" class="form-control" name="version" value="<?php echo releaseEscape($manifest['version'] ?? ''); ?>" placeholder="例如 7.5.2" autocomplete="off" maxlength="27"></div></div>
<div class="form-group"><label class="control-label" for="release-apk">APK 文件</label><div><input id="release-apk" type="file" name="apk" accept=".apk,application/vnd.android.package-archive"><p class="a-help">最大 100MB，实际大小同时受服务器上传限制。首次发布或更改版本号时须上传 APK；只改当前版本的公告可不上传。</p></div></div>
<div class="form-group"><label class="control-label" for="release-notes">更新公告</label><div><textarea id="release-notes" class="form-control" name="notes" rows="5"><?php echo releaseEscape($manifest['notes'] ?? ''); ?></textarea></div></div>
<div class="a-form-actions">
<button class="btn btn-primary" type="submit" name="action" value="publish">发布更新</button>
<button class="btn btn-default" type="submit" name="action" value="pause">暂停发布</button>
<a class="btn btn-default" href="../app_release.php" target="_blank" rel="noopener">查看更新清单</a>
</div>
</form></div></div></div></div>
</body></html>
