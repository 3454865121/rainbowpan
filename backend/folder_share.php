<?php
/**
 * 文件夹分享浏览页。
 *
 * 访问方式：folder_share.php?t=<token>[&folder=<id>]
 * token 存在 pre_folder_shares，可设有效期、可撤销。
 * 访客无需登录，只能看到该文件夹及其子文件夹里的公开文件。
 */
$nosession = true;
$nosecu = true;
include("./includes/common.php");
require_once SYSTEM_ROOT.'file_library.php';

$token = isset($_GET['t']) && is_string($_GET['t']) ? $_GET['t'] : '';
$subId = isset($_GET['folder']) ? intval($_GET['folder']) : 0;

function folderShareFail($msg, $code = 404)
{
    http_response_code($code);
    $safe = htmlspecialchars($msg, ENT_QUOTES, 'UTF-8');
    echo '<!doctype html><html><head><meta charset="utf-8">';
    echo '<meta name="viewport" content="width=device-width,initial-scale=1">';
    echo '<title>分享不可用</title>';
    echo '<style>body{margin:0;min-height:100vh;display:flex;align-items:center;';
    echo 'justify-content:center;background:#f6f7f9;color:#1a1c1e;';
    echo 'font-family:-apple-system,"PingFang SC",sans-serif}';
    echo '.b{text-align:center;padding:32px}h1{font-size:17px;font-weight:600;margin:0 0 10px}';
    echo 'p{font-size:13px;color:#5f6368;margin:0}</style></head>';
    echo '<body><div class="b"><h1>' . $safe . '</h1>';
    echo '<p>该分享链接可能已失效或被撤销</p></div></body></html>';
    exit;
}

if ($token === '' || !preg_match('/^[a-f0-9]{64}$/D', $token)) {
    folderShareFail('无效的分享链接');
}

$share = $DB->getRow(
    'SELECT * FROM pre_folder_shares WHERE token=:t AND revoked=0 AND (expires_at IS NULL OR expires_at>NOW()) LIMIT 1',
    array(':t' => hash('sha256', $token))
);
if (!$share) {
    folderShareFail('分享链接已失效');
}

$rootId = (int)$share['folder_id'];
$ownerId = (int)$share['uid'];

/** 判断某目录是否在这个分享的子树里 */
function folderInSubtree($DB, $folderId, $rootId, $ownerId)
{
    if ($folderId <= 0) return false;
    $cur = $folderId;
    for ($i = 0; $i < 20; $i++) {
        if ($cur === $rootId) return true;
        $row = $DB->getRow('SELECT parent_id,uid FROM pre_file_folders WHERE id=:id LIMIT 1', array(':id' => $cur));
        if (!$row) return false;
        if ((int)$row['uid'] !== $ownerId) return false;
        $cur = (int)$row['parent_id'];
        if ($cur <= 0) return false;
    }
    return false;
}

if ($subId > 0 && !folderInSubtree($DB, $subId, $rootId, $ownerId)) {
    folderShareFail('无权访问该目录', 403);
}

$viewId = $subId > 0 ? $subId : $rootId;
$current = $DB->getRow('SELECT id,name,parent_id FROM pre_file_folders WHERE id=:id LIMIT 1', array(':id' => $viewId));
if (!$current) {
    folderShareFail('文件夹不存在');
}

// 最近访问时间，尽力而为，不作为授权条件
$DB->exec('UPDATE pre_folder_shares SET lastaccess=NOW() WHERE token=:t', array(':t' => $share['token']));

// 子文件夹
$children = $DB->getAll(
    'SELECT id,name FROM pre_file_folders WHERE uid=:uid AND parent_id=:p ORDER BY name',
    array(':uid' => $ownerId, ':p' => $viewId)
);

// 当前目录的文件：排除已删除、私密、冻结
$files = $DB->getAll(
    'SELECT f.id,f.name,f.type,f.size,f.hash,f.pwd,f.addtime
       FROM pre_file f
       LEFT JOIN pre_file_meta m ON m.file_id=f.id
      WHERE f.uid=:uid
        AND COALESCE(m.folder_id,0)=:folder
        AND m.deleted_at IS NULL AND m.purged_at IS NULL
        AND COALESCE(m.private,0)=0
        AND f.block=0
      ORDER BY f.id DESC',
    array(':uid' => $ownerId, ':folder' => $viewId)
);

// 面包屑：从当前目录往根走，直到分享根
$crumbs = array();
$cur = $viewId;
for ($i = 0; $i < 20 && $cur > 0; $i++) {
    $row = $DB->getRow('SELECT id,name,parent_id FROM pre_file_folders WHERE id=:id LIMIT 1', array(':id' => $cur));
    if (!$row) break;
    array_unshift($crumbs, $row);
    if ($cur === $rootId) break;
    $cur = (int)$row['parent_id'];
}

$siteName = htmlspecialchars($conf['title'] ?? '彩虹云盘', ENT_QUOTES, 'UTF-8');
$viewName = htmlspecialchars($current['name'], ENT_QUOTES, 'UTF-8');
$base = './folder_share.php?t=' . urlencode($token);

?>
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title><?php echo $viewName; ?> - <?php echo $siteName; ?></title>
<link rel="stylesheet" href="<?php echo $cdnpublic; ?>font-awesome/4.7.0/css/font-awesome.min.css">
<style>
*{box-sizing:border-box}
html,body{margin:0}
body{min-height:100vh;
  background:radial-gradient(820px 380px at 82% -14%,rgba(122,173,255,.20),transparent 70%),
             radial-gradient(560px 300px at 6% 118%,rgba(47,107,255,.16),transparent 72%),#f5f7fb;
  color:#16233a;
  font-family:-apple-system,BlinkMacSystemFont,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif;
  font-size:14px;line-height:1.6;-webkit-font-smoothing:antialiased}
.wrap{max-width:760px;margin:0 auto;padding:26px 16px 44px}
.hd{display:flex;align-items:center;gap:11px;margin-bottom:4px}
.hd .mk{display:inline-flex;align-items:center;justify-content:center;flex-shrink:0;
  width:40px;height:40px;border-radius:12px;font-size:17px;
  background:linear-gradient(150deg,#3d78ff,#1d3f8f);color:#fff;
  box-shadow:0 14px 28px -16px rgba(29,63,143,.7)}
.hd h1{font-size:20px;font-weight:700;margin:0;flex:1;min-width:0;overflow-wrap:anywhere;letter-spacing:-.2px}
.sub{font-size:12.5px;color:#8494a9;margin:0 0 16px 51px}
.crumbs{display:flex;align-items:center;gap:7px;flex-wrap:wrap;
  font-size:12.5px;color:#8494a9;margin-bottom:13px}
.crumbs a{color:#5b7cab;text-decoration:none}
.crumbs a:hover{color:#245dcc}
.crumbs .sep{color:#c3cfe0}
.card{background:#fff;border:1px solid #e3eaf4;border-radius:18px;overflow:hidden;
  margin-bottom:14px;box-shadow:0 2px 3px rgba(16,32,64,.04),0 18px 40px -30px rgba(16,40,90,.3)}
.row{display:flex;align-items:center;gap:12px;padding:11px 16px;
  border-bottom:1px solid #f2f5fa;text-decoration:none;color:inherit;
  transition:background-color .15s ease}
.row:last-child{border-bottom:none}
.row:hover{background:#f7faff}
.ico{width:31px;height:31px;border-radius:9px;display:flex;align-items:center;
  justify-content:center;font-size:13px;flex-shrink:0}
.folder-ico{background:#eaf1ff;color:#245dcc}
.file-ico{background:#eef3fb;color:#5b7cab}
.meta{flex:1;min-width:0}
.name{font-size:13.5px;font-weight:500;color:#1b2942;
  white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.info{font-size:11.5px;color:#94a3b8;margin-top:1px}
.chip{flex-shrink:0;padding:2px 8px;border-radius:7px;background:#eef3fb;color:#4a6fa5;
  font-size:11px;font-weight:600;text-transform:uppercase;letter-spacing:.02em}
.arrow{color:#c3cfe0;font-size:15px;margin-left:2px;flex-shrink:0}
.empty{text-align:center;padding:56px 20px;color:#94a3b8;font-size:13px}
.foot{text-align:center;font-size:11.5px;color:#a8b4c6;margin-top:22px}
@media(max-width:520px){
  .wrap{padding:18px 13px 34px}
  .hd h1{font-size:17px}
  .sub{margin-left:0;margin-bottom:12px}
  .row{padding:10px 13px;gap:10px}
}
</style>
</head>
<body>
<div class="wrap">
  <div class="hd"><span class="mk">&#128193;</span><h1><?php echo $viewName; ?></h1></div>
  <div class="sub">由 <?php echo $siteName; ?> 分享</div>

<?php if (count($crumbs) > 1): ?>
  <div class="crumbs">
    <a href="<?php echo $base; ?>">根目录</a>
<?php
    foreach ($crumbs as $c) {
        if ((int)$c['id'] === $rootId) continue;
        $link = $base . '&folder=' . (int)$c['id'];
        echo '<span class="sep">/</span><a href="' . htmlspecialchars($link, ENT_QUOTES, 'UTF-8') . '">'
            . htmlspecialchars($c['name'], ENT_QUOTES, 'UTF-8') . '</a>';
    }
?>
  </div>
<?php endif; ?>

<?php if (count($children) === 0 && count($files) === 0): ?>
  <div class="card"><div class="empty">这个文件夹是空的</div></div>
<?php else: ?>

<?php if (count($children) > 0): ?>
  <div class="card">
<?php foreach ($children as $c): ?>
    <a class="row" href="<?php echo $base . '&folder=' . (int)$c['id']; ?>">
      <div class="ico folder-ico"><i class="fa fa-folder-o"></i></div>
      <div class="meta"><div class="name"><?php echo htmlspecialchars($c['name'], ENT_QUOTES, 'UTF-8'); ?></div></div>
      <div class="arrow">&rsaquo;</div>
    </a>
<?php endforeach; ?>
  </div>
<?php endif; ?>

<?php if (count($files) > 0): ?>
  <div class="card">
<?php
foreach ($files as $f) {
    $sz = (int)$f['size'];
    if ($sz >= 1073741824) $szText = round($sz / 1073741824, 2) . ' GB';
    elseif ($sz >= 1048576) $szText = round($sz / 1048576, 2) . ' MB';
    elseif ($sz >= 1024) $szText = round($sz / 1024, 1) . ' KB';
    else $szText = $sz . ' B';

    $dl = 'down.php/' . rawurlencode($f['hash']) . '.' . rawurlencode($f['type']);
    if (!empty($f['pwd'])) $dl .= '&' . rawurlencode($f['pwd']);

    $fname = htmlspecialchars(htmlspecialchars_decode($f['name']), ENT_QUOTES, 'UTF-8');
    $ext = $f['type'] ? strtoupper(htmlspecialchars($f['type'], ENT_QUOTES, 'UTF-8')) : '';
?>
    <a class="row" href="<?php echo htmlspecialchars($dl, ENT_QUOTES, 'UTF-8'); ?>">
      <div class="ico file-ico"><i class="fa fa-file-o"></i></div>
      <div class="meta">
        <div class="name"><?php echo $fname; ?></div>
        <div class="info"><?php echo $szText; ?></div>
      </div>
      <?php if ($ext) echo '<span class="chip">' . $ext . '</span>'; ?>
      <div class="arrow">&darr;</div>
    </a>
<?php } ?>
  </div>
<?php endif; ?>

<?php endif; ?>

  <div class="foot">
    分享链接
    <?php
    if ($share['expires_at']) {
        echo '有效期至 ' . htmlspecialchars($share['expires_at'], ENT_QUOTES, 'UTF-8');
    } else {
        echo '长期有效';
    }
    ?>
  </div>
</div>
</body>
</html>