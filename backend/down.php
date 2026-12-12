<?php
$nosession=true;
$nosecu=true;
include("./includes/common.php");
require_once SYSTEM_ROOT.'file_library.php';

/**
 * Standalone styled page for the download gate (password / error states).
 * These responses happen before any page shell exists, so the markup carries
 * its own tokens instead of pulling in the public stylesheet.
 */
function down_page($title, $body, $status = 200, $extra = '')
{
    http_response_code($status);
    header('Content-Type: text/html; charset=UTF-8');
    $safeTitle = htmlspecialchars($title, ENT_QUOTES, 'UTF-8');
    echo '<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">'
        . '<meta name="viewport" content="width=device-width, initial-scale=1">'
        . '<meta name="theme-color" content="#0b1220">'
        . '<title>' . $safeTitle . '</title>'
        . '<style>'
        . '*{box-sizing:border-box}'
        . 'html,body{margin:0;height:100%}'
        . 'body{display:flex;align-items:center;justify-content:center;padding:24px;'
        . 'background:radial-gradient(820px 380px at 82% -14%,rgba(122,173,255,.22),transparent 70%),'
        . 'radial-gradient(560px 300px at 6% 118%,rgba(47,107,255,.18),transparent 72%),#f5f7fb;'
        . 'color:#16233a;font:14px/1.65 -apple-system,BlinkMacSystemFont,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif}'
        . '.card{width:100%;max-width:420px;padding:30px 28px 26px;text-align:center;'
        . 'background:#fff;border:1px solid #e3eaf4;border-radius:20px;'
        . 'box-shadow:0 2px 3px rgba(16,32,64,.04),0 26px 54px -30px rgba(16,40,90,.42)}'
        . '.mark{display:inline-flex;align-items:center;justify-content:center;width:54px;height:54px;'
        . 'margin-bottom:16px;border-radius:16px;font-size:24px;'
        . 'background:linear-gradient(150deg,#3d78ff,#1d3f8f);color:#fff;'
        . 'box-shadow:0 16px 30px -16px rgba(29,63,143,.7)}'
        . '.mark.is-warn{background:linear-gradient(150deg,#f79009,#b45309)}'
        . '.mark.is-lock{background:linear-gradient(150deg,#245dcc,#12213f)}'
        . 'h1{margin:0 0 6px;font-size:18px;font-weight:700;letter-spacing:-.2px}'
        . 'p{margin:0;color:#64748b;font-size:13px;line-height:1.7;overflow-wrap:anywhere}'
        . '.name{margin:14px 0 0;padding:10px 14px;border-radius:11px;background:#f5f9ff;'
        . 'border:1px solid #e5eefc;color:#33445c;font-size:12.5px;font-weight:600;overflow-wrap:anywhere}'
        . '.row{display:flex;gap:10px;margin-top:18px}'
        . '.btn{display:inline-flex;align-items:center;justify-content:center;gap:7px;flex:1;'
        . 'height:42px;padding:0 18px;border:0;border-radius:11px;cursor:pointer;'
        . 'font-size:13.5px;font-weight:600;text-decoration:none;font-family:inherit;'
        . 'transition:background-color .15s,border-color .15s,color .15s}'
        . '.btn-primary{background:#245dcc;color:#fff}'
        . '.btn-primary:hover{background:#194aa9;color:#fff}'
        . '.btn-ghost{background:#fff;color:#4a5b72;border:1px solid #d5dde9}'
        . '.btn-ghost:hover{background:#f1f6ff;color:#245dcc;border-color:#c8d9fb}'
        . '.foot{margin-top:16px;color:#9aa8bd;font-size:11.5px}'
        . '</style></head><body><div class="card">' . $body . '</div>' . $extra . '</body></html>';
    exit;
}

// 仅限登录用户下载：后台开关 forcelogin_download=1 时生效
if (!empty($conf['forcelogin_download'] ?? 0) && empty($islogin2)) {
    // 分享链接（带 share 参数）仍然放行，由分享令牌自身校验
    if (empty($_GET['share'])) {
        down_page('需要登录',
            '<div class="mark is-lock"><i>🔒</i></div>'
            . '<h1>需要登录后下载</h1>'
            . '<p>本站已开启下载登录校验，登录后再回来即可获取文件。</p>'
            . '<div class="row"><a class="btn btn-primary" href="./login.php">去登录</a>'
            . '<a class="btn btn-ghost" href="./">返回首页</a></div>',
            401);
    }
}

$url = '';
$pwd = null;
$urlarr=explode('/',isset($_SERVER['PATH_INFO'])?$_SERVER['PATH_INFO']:'');
if (($length = count($urlarr)) > 1) {
$url = $urlarr[$length-1];
}
$extension=explode('&',$url);
if (($length = count($extension)) > 1) {
$pwd = $extension[$length-1];
$url = $extension[0];
}

if(strpos($url,".")){
    $hash=substr($url,0,strpos($url,"."));
}else{
    $hash=$url;
}

$row = $DB->getRow("SELECT * FROM `pre_file` WHERE `hash`=:hash limit 1", [':hash'=>$hash]);
if (!$row || !libraryCanAccess($row, $_GET['share'] ?? null)) {
    down_page('文件不存在',
        '<div class="mark is-warn"><i>!</i></div>'
        . '<h1>文件不存在</h1>'
        . '<p>链接可能已失效、文件已被移除，或没有访问权限。</p>'
        . '<div class="row"><a class="btn btn-primary" href="./">查看文件列表</a>'
        . '<a class="btn btn-ghost" href="./upload.php">上传文件</a></div>',
        200);
}
if($row['block']>=1){
    down_page('文件已被封禁',
        '<div class="mark is-warn"><i>!</i></div>'
        . '<h1>文件已被封禁</h1>'
        . '<p>该文件不再提供下载。如有疑问请联系站点管理员。</p>'
        . '<div class="name">' . htmlspecialchars((string)$row['name'], ENT_QUOTES, 'UTF-8') . '</div>'
        . '<div class="row"><a class="btn btn-primary" href="./">返回首页</a></div>',
        200);
}

if($row['pwd']!=null && $row['pwd']!=$pwd){
    $shareSuffix = isset($_GET['share']) && is_string($_GET['share']) ? '?share='.rawurlencode($_GET['share']) : '';
    $target = json_encode($siteurl.'down.php/'.$row['hash'].'.'.$row['type'], JSON_HEX_TAG|JSON_HEX_AMP);
    $shareJs = json_encode($shareSuffix, JSON_HEX_TAG|JSON_HEX_AMP);
    $nameJs  = json_encode((string)$row['name'], JSON_HEX_TAG|JSON_HEX_AMP|JSON_UNESCAPED_UNICODE);
    down_page('请输入下载密码',
        '<div class="mark is-lock"><i>🔒</i></div>'
        . '<h1>此文件需要密码</h1>'
        . '<p>请输入分享者设置的下载密码。</p>'
        . '<div class="name" id="file-name">' . htmlspecialchars((string)$row['name'], ENT_QUOTES, 'UTF-8') . '</div>'
        . '<form class="row" method="get" onsubmit="return goPwd()">'
        . '<input id="pwd-input" class="btn btn-ghost" style="text-align:left;font-weight:500;padding:0 14px" '
        . 'type="password" inputmode="text" autocomplete="off" placeholder="下载密码" aria-label="下载密码">'
        . '<button class="btn btn-primary" type="submit">下载</button></form>'
        . '<div class="foot">密码由上传者设置，本站不做保存</div>',
        200,
        '<script>(function(){'
        . 'var target=' . $target . ',share=' . $shareJs . ';'
        . 'function goPwd(){var v=document.getElementById("pwd-input").value;'
        . 'if(!v){document.getElementById("pwd-input").focus();return false;}'
        . 'window.location.href=target+"&"+encodeURIComponent(v)+share;return false;}'
        . 'window.goPwd=goPwd;'
        . 'var i=document.getElementById("pwd-input");if(i)i.focus();'
        . '})();</script>');
}

if($stor->exists($row['hash']))
{
    $DB->exec("UPDATE `pre_file` SET `lasttime`=NOW(),`count`=`count`+1 WHERE `id`='{$row['id']}'");

    file_output($row['hash'], $row['type'], $row['size'], $row['name']);
}
else{
    /* exists() reported false: either the object is gone or the storage backend
       refused the request. Surface the difference so the admin can act. */
    $storErr = method_exists($stor, 'errmsg') ? (string)$stor->errmsg() : '';
    if ($storErr !== '') {
        down_page('存储服务暂时不可用',
            '<div class="mark is-warn"><i>!</i></div>'
            . '<h1>存储服务暂时不可用</h1>'
            . '<p>文件本身还在，只是远端存储暂时无法读取。稍后重试，或联系站点管理员检查存储配置。</p>'
            . '<div class="name">' . htmlspecialchars((string)$row['name'], ENT_QUOTES, 'UTF-8') . '</div>'
            . '<div class="row"><a class="btn btn-primary" href="' . htmlspecialchars($_SERVER['REQUEST_URI'] ?? './', ENT_QUOTES, 'UTF-8') . '">重试下载</a>'
            . '<a class="btn btn-ghost" href="./">返回首页</a></div>',
            200);
    }
    down_page('文件已丢失',
        '<div class="mark is-warn"><i>!</i></div>'
        . '<h1>文件已丢失</h1>'
        . '<p>存储中找不到该文件，可能已被清理。请让上传者重新上传。</p>'
        . '<div class="name">' . htmlspecialchars((string)$row['name'], ENT_QUOTES, 'UTF-8') . '</div>'
        . '<div class="row"><a class="btn btn-primary" href="./">返回首页</a></div>',
        200);
}