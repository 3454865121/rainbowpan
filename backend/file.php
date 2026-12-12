<?php
include("./includes/common.php");
require_once SYSTEM_ROOT.'file_library.php';

$title = '文件查看 - '.$conf['title'];
$is_file=true;


$csrf_token = md5(mt_rand(0,999).time());
$_SESSION['csrf_token'] = $csrf_token;

$hash = isset($_GET['hash'])?$_GET['hash']:exit("<script language='javascript'>window.location.href='./';</script>");
$pwd = isset($_GET['pwd'])?$_GET['pwd']:null;
$row = $DB->getRow("SELECT * FROM pre_file WHERE hash=:hash", [':hash'=>$hash]);
if (!$row || !libraryCanAccess($row, $_GET['share'] ?? null)) {
    /* nginx rewrites a real 404 into /404.html, so answer 200 with a friendly page. */
    http_response_code(200);
    header('Content-Type: text/html; charset=UTF-8');
    echo '<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">'
        .'<meta name="viewport" content="width=device-width, initial-scale=1">'
        .'<title>文件不存在 - '.htmlspecialchars($conf['title'], ENT_QUOTES, 'UTF-8').'</title>'
        .'<style>*{box-sizing:border-box}html,body{margin:0;height:100%}'
        .'body{display:flex;align-items:center;justify-content:center;padding:24px;'
        .'background:radial-gradient(820px 380px at 82% -14%,rgba(122,173,255,.22),transparent 70%),'
        .'radial-gradient(560px 300px at 6% 118%,rgba(47,107,255,.18),transparent 72%),#f5f7fb;'
        .'color:#16233a;font:14px/1.65 -apple-system,BlinkMacSystemFont,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif}'
        .'.card{width:100%;max-width:420px;padding:30px 28px 26px;text-align:center;background:#fff;'
        .'border:1px solid #e3eaf4;border-radius:20px;box-shadow:0 2px 3px rgba(16,32,64,.04),0 26px 54px -30px rgba(16,40,90,.42)}'
        .'.mark{display:inline-flex;align-items:center;justify-content:center;width:54px;height:54px;'
        .'margin-bottom:16px;border-radius:16px;font-size:24px;color:#fff;'
        .'background:linear-gradient(150deg,#f79009,#b45309);box-shadow:0 16px 30px -16px rgba(180,83,9,.6)}'
        .'h1{margin:0 0 6px;font-size:18px;font-weight:700}p{margin:0;color:#64748b;font-size:13px;line-height:1.7}'
        .'.row{display:flex;gap:10px;margin-top:18px}'
        .'.btn{display:inline-flex;align-items:center;justify-content:center;flex:1;height:42px;padding:0 18px;'
        .'border:0;border-radius:11px;font-size:13.5px;font-weight:600;text-decoration:none}'
        .'.btn-primary{background:#245dcc;color:#fff}.btn-ghost{background:#fff;color:#4a5b72;border:1px solid #d5dde9}'
        .'</style></head><body><div class="card">'
        .'<div class="mark">!</div><h1>文件不存在</h1>'
        .'<p>链接可能已失效、文件已被移除，或没有访问权限。</p>'
        .'<div class="row"><a class="btn btn-primary" href="./">查看文件列表</a>'
        .'<a class="btn btn-ghost" href="./upload.php">上传文件</a></div></div></body></html>';
    exit;
}
$name = $row['name'];
$type = $row['type'];

$downurl = 'down.php/'.$row['hash'].'.'.$type;
if(!empty($row['pwd']))$downurl .= '&'.$row['pwd'];
$viewurl = 'view.php/'.$row['hash'].'.'.$type;
if(!empty($row['pwd']))$viewurl .= '&'.rawurlencode($row['pwd']);

if (isset($_GET['share']) && is_string($_GET['share'])) {
    $suffix = '?share='.rawurlencode($_GET['share']);
    $downurl .= $suffix; $viewurl .= $suffix;
}
$downurl_all = $siteurl.$downurl;
$viewurl_all = $siteurl.$viewurl;

$playerurl = $siteurl.'player.php?hash='.$row['hash'];
if(!empty($row['pwd']))$playerurl .= '&pwd='.rawurlencode($row['pwd']);
if(isset($_GET['share']) && is_string($_GET['share']))$playerurl .= '&share='.rawurlencode($_GET['share']);
$thisurl = $siteurl.'file.php?hash='.$row['hash'];
if(!empty($pwd))$thisurl .= '&pwd='.rawurlencode($pwd);
if(isset($_GET['share']) && is_string($_GET['share']))$thisurl .= '&share='.rawurlencode($_GET['share']);

$publicUI = true;
include SYSTEM_ROOT.'header.php';

if($islogin2 && $row['uid']==$uid || !$islogin2 && isset($_SESSION['fileids']) && in_array($row['id'], $_SESSION['fileids']) && strtotime($row['addtime'])>strtotime("-7 days")){
  $is_mine = true;
}

$view_type = get_view_type($type);

/* Probe the backend once so the preview can degrade instead of showing a broken media element. */
$storOk = false;
$storErr = '';
try {
    $storOk = (bool)$stor->exists($row['hash']);
} catch (Throwable $e) {
    $storOk = false;
    $storErr = $e->getMessage();
}
if (!$storOk && $storErr === '' && method_exists($stor, 'errmsg')) {
    $storErr = (string)$stor->errmsg();
}

if($view_type == 'image'){
  $filetype = 1;
  $title = '图片预览';
  $htmlcode = htmlspecialchars('<img src="'.$viewurl_all.'"/>');
  $ubbcode = '[img]'.$viewurl_all.'[/img]';
  $linktitle = '图片链接';
}elseif($view_type == 'audio'){
  $filetype = 2;
  $title = '音乐播放';
  $htmlcode = htmlspecialchars('<audio id="bgmMusic" src="'.$viewurl_all.'" autoplay="autoplay" loop="loop" preload="auto"></audio>');
  $htmlcode2 = htmlspecialchars('<iframe src="'.$playerurl.'" width="407" scrolling="no"frameborder="0"height="70"></iframe>');
  $ubbcode = '[audio=X]'.$viewurl_all.'[/audio]';
  $linktitle = '音乐链接';
}elseif($view_type == 'video'){
  $filetype = 3;
  $title = '视频播放';
  $htmlcode = htmlspecialchars('<video id="movies" src="'.$viewurl_all.'" autobuffer="true" controls="" width="100
  %"></video>');
  $htmlcode2 = htmlspecialchars('<iframe src="'.$playerurl.'" width="800" height="500" scrolling="no" frameborder="0"></iframe>');
  $ubbcode = '[movie=320*180]'.$viewurl_all.'[/movie]';
  $linktitle = '视频链接';
}else{
  $filetype = 0;
  $title = '文件信息';
  $htmlcode = htmlspecialchars('<a href="'.$downurl_all.'" target="_blank">'.$name.'</a>');
  $ubbcode = '[url='.$downurl_all.']'.$name.'[/url]';
  if($view_type == 'office' && empty($_GET['share']) && empty($row['pwd']) && empty(libraryMeta($row['id'])['private'])){
    $office_url = 'https://view.officeapps.live.com/op/view.aspx?src='.rawurlencode($downurl_all);
  }
}

/* Type tint reuses the vocabulary from the file list. */
$iconFile = type_to_icon((string)$type);
$tintMap = [
  'fa-file-image-o'=>'is-image','fa-file-audio-o'=>'is-audio','fa-file-video-o'=>'is-video',
  'fa-file-text-o'=>'is-text','fa-file-code-o'=>'is-code','fa-file-archive-o'=>'is-archive',
  'fa-file-word-o'=>'is-word','fa-file-excel-o'=>'is-excel','fa-file-pdf-o'=>'is-pdf',
  'fa-file-powerpoint-o'=>'is-slide','fa-android'=>'is-android','fa-apple'=>'is-apple',
  'fa-windows'=>'is-windows','fa-linux'=>'is-linux',
];
$tint = $tintMap[$iconFile] ?? 'is-file';
$safeName = htmlspecialchars((string)$name, ENT_QUOTES, 'UTF-8');
$safeType = htmlspecialchars((string)($type ?: '未知'), ENT_QUOTES, 'UTF-8');

function pub_stage($filetype, $row, $viewurl, $name, $downurl, $office_url, $storOk, $storErr)
{
  $safeName = htmlspecialchars((string)$name, ENT_QUOTES, 'UTF-8');
  if (!$storOk) {
    $title = $storErr !== '' ? '存储服务暂时不可用' : '文件已丢失';
    $note  = $storErr !== '' ? '文件记录还在，但远端存储当前无法读取。稍后重试，或联系站点管理员检查存储配置。'
                             : '存储中找不到这个文件，可能已被清理。请让上传者重新上传。';
    return '<div class="fv-stage"><div class="fv-placeholder">'
      . '<span class="fv-badge is-warn"><i class="fa fa-exclamation-triangle" aria-hidden="true"></i></span>'
      . '<b>'.$title.'</b><small>'.$safeName.'</small><em>'.$note.'</em>'
      . '<div class="fv-actions"><a class="btn btn-primary" href="'.htmlspecialchars($downurl, ENT_QUOTES, 'UTF-8').'">重试下载</a>'
      . '<a class="btn btn-ghost" href="./">返回文件列表</a></div>'
      . '</div></div>';
  }
  if ($filetype == 1) {
    return '<div class="fv-stage is-media"><a class="fv-image" href="'.$viewurl.'" title="点击查看原图">'
      . '<img alt="'.htmlspecialchars((string)$name, ENT_QUOTES, 'UTF-8').'" src="'.$viewurl.'" class="image"></a></div>';
  }
  if ($filetype == 2) {
    return '<div class="fv-stage is-media"><div class="fv-audio" id="aplayer"></div></div>';
  }
  if ($filetype == 3 && $row['block'] == 0) {
    return '<div class="fv-stage is-media"><div class="videoplayer"></div></div>';
  }
  $note = $filetype == 3
    ? '视频需审核通过后才能在线播放和下载，请等待审核通过。'
    : '该类型不支持在线预览，可直接下载后查看。';
  $size = $filetype == 3 ? '' : '<small>'.size_format($row['size']).' · '.$safeType.'</small>';
  return '<div class="fv-stage"><div class="fv-placeholder">'
    . '<span class="fv-badge"><i class="fa '.type_to_icon((string)$row['type']).'" aria-hidden="true"></i></span>'
    . '<b>'.$safeName.'</b>'.$size
    . '<em>'.$note.'</em>'
    . '<div class="fv-actions">'
    . '<a class="btn btn-primary" href="'.$downurl.'"><i class="fa fa-download" aria-hidden="true"></i> 下载文件</a>'
    . (!empty($office_url) ? '<a class="btn btn-ghost" href="'.$office_url.'" target="_blank" rel="noopener"><i class="fa fa-eye" aria-hidden="true"></i> 在线预览</a>' : '')
    . '</div></div></div>';
}
?>
<div class="container pub-home fv-page">
  <nav class="fv-crumb" aria-label="位置">
    <a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 文件列表</a>
    <span aria-hidden="true">/</span>
    <b><?php echo $safeName ?></b>
  </nav>

  <div class="fv-layout">
    <section class="pub-card fv-main">
      <div class="fv-head">
        <span class="pub-icon <?php echo $tint ?>"><i class="fa <?php echo $iconFile ?>" aria-hidden="true"></i></span>
        <span class="fv-title">
          <b><?php echo $safeName ?></b>
          <small><?php echo size_format($row['size']); ?> · <?php echo $safeType; ?> · <?php echo $row['addtime'] ?></small>
        </span>
        <span class="pub-chip <?php echo $tint ?>"><?php echo $safeType ?></span>
      </div>
<?php
if($row['pwd']!=null && $row['pwd']!=$pwd){ ?>
      <div class="fv-locked" id="fv-locked">
        <span class="fv-badge is-lock"><i class="fa fa-lock" aria-hidden="true"></i></span>
        <b>此文件需要密码</b>
        <small>请输入分享者设置的下载密码</small>
        <form onsubmit="return fvUnlock()">
          <input id="fv-pwd" class="form-control" type="password" autocomplete="off" placeholder="下载密码" aria-label="下载密码">
          <button class="btn btn-primary" type="submit">确认</button>
        </form>
      </div>
<?php
  } else {
    echo pub_stage($filetype, $row, $viewurl, $name, $downurl, isset($office_url) ? $office_url : '', $storOk, $storErr);
  }
?>

      <div class="fv-tabs" role="tablist">
        <button class="fv-tab is-on" data-pane="link" type="button" role="tab" aria-selected="true"><i class="fa fa-link" aria-hidden="true"></i> 外链</button>
        <button class="fv-tab" data-pane="code" type="button" role="tab" aria-selected="false"><i class="fa fa-code" aria-hidden="true"></i> 代码</button>
        <button class="fv-tab" data-pane="info" type="button" role="tab" aria-selected="false"><i class="fa fa-info-circle" aria-hidden="true"></i> 详情</button>
        <?php if($is_mine){ ?><button class="fv-tab" data-pane="manage" type="button" role="tab" aria-selected="false"><i class="fa fa-cog" aria-hidden="true"></i> 管理</button><?php } ?>
      </div>

      <div class="fv-panes">
        <div class="fv-pane is-on" id="fv-pane-link" role="tabpanel">
          <?php if($filetype!=0){ ?>
          <div class="fv-field">
            <label for="link1"><?php echo $linktitle?></label>
            <div class="fv-copy">
              <input type="text" class="form-control" id="link1" readonly value="<?php echo htmlspecialchars($viewurl_all, ENT_QUOTES, 'UTF-8')?>">
              <button class="btn btn-primary copy-btn" type="button" data-clipboard-text="<?php echo htmlspecialchars($viewurl_all, ENT_QUOTES, 'UTF-8')?>"><i class="fa fa-clipboard" aria-hidden="true"></i> 复制</button>
            </div>
          </div>
          <?php } ?>
          <div class="fv-field">
            <label for="link2">下载链接</label>
            <div class="fv-copy">
              <input type="text" class="form-control" id="link2" readonly value="<?php echo htmlspecialchars($downurl_all, ENT_QUOTES, 'UTF-8')?>">
              <button class="btn btn-primary copy-btn" type="button" data-clipboard-text="<?php echo htmlspecialchars($downurl_all, ENT_QUOTES, 'UTF-8')?>"><i class="fa fa-clipboard" aria-hidden="true"></i> 复制</button>
            </div>
          </div>
        </div>

        <div class="fv-pane" id="fv-pane-code" role="tabpanel">
          <?php if($filetype>=2){ ?>
          <div class="fv-field">
            <label for="code1">播放器代码</label>
            <div class="fv-copy">
              <input type="text" class="form-control" id="code1" readonly value="<?php echo $htmlcode2 ?>">
              <button class="btn btn-primary copy-btn" type="button" data-clipboard-text="<?php echo $htmlcode2 ?>"><i class="fa fa-clipboard" aria-hidden="true"></i> 复制</button>
            </div>
          </div>
          <?php } ?>
          <div class="fv-field">
            <label for="code2">HTML 代码</label>
            <div class="fv-copy">
              <input type="text" class="form-control" id="code2" readonly value="<?php echo $htmlcode ?>">
              <button class="btn btn-primary copy-btn" type="button" data-clipboard-text="<?php echo $htmlcode ?>"><i class="fa fa-clipboard" aria-hidden="true"></i> 复制</button>
            </div>
          </div>
          <div class="fv-field">
            <label for="code3">UBB 代码</label>
            <div class="fv-copy">
              <input type="text" class="form-control" id="code3" readonly value="<?php echo htmlspecialchars($ubbcode, ENT_QUOTES, 'UTF-8')?>">
              <button class="btn btn-primary copy-btn" type="button" data-clipboard-text="<?php echo htmlspecialchars($ubbcode, ENT_QUOTES, 'UTF-8')?>"><i class="fa fa-clipboard" aria-hidden="true"></i> 复制</button>
            </div>
          </div>
        </div>

        <div class="fv-pane" id="fv-pane-info" role="tabpanel">
          <dl class="fv-kv">
            <div><dt>文件名称</dt><dd><?php echo $safeName ?></dd></div>
            <div><dt>文件大小</dt><dd><?php echo size_format($row['size']); ?> <small>(<?php echo (int)$row['size']; ?> 字节)</small></dd></div>
            <div><dt>文件格式</dt><dd><?php echo $safeType ?></dd></div>
            <div><dt>上传时间</dt><dd><?php echo htmlspecialchars((string)$row['addtime'], ENT_QUOTES, 'UTF-8') ?></dd></div>
            <div><dt>上传者 IP</dt><dd><?php echo preg_replace('/\d+$/','*',$row['ip'])?></dd></div>
            <div><dt>下载次数</dt><dd><?php echo (int)$row['count'] ?> 次</dd></div>
          </dl>
        </div>

        <?php if($is_mine){ ?>
        <div class="fv-pane" id="fv-pane-manage" role="tabpanel">
          <input type="hidden" id="hash" name="hash" value="<?php echo htmlspecialchars((string)$row['hash'], ENT_QUOTES, 'UTF-8')?>">
          <input type="hidden" id="csrf_token" name="csrf_token" value="<?php echo $csrf_token ?>">
          <p class="fv-hint">删除后不可恢复，链接会立即失效。</p>
          <button onclick="delete_confirm()" class="btn btn-danger"><i class="fa fa-trash" aria-hidden="true"></i> 删除这个文件</button>
        </div>
        <?php } ?>
      </div>
    </section>

    <aside class="fv-side">
      <section class="pub-card fv-note">
        <div class="fv-side-head"><i class="fa fa-exclamation-circle" aria-hidden="true"></i> 提示</div>
        <div class="fv-side-body"><?php echo $conf['gg_file'] ?></div>
      </section>

      <section class="pub-card fv-qr hidden-xs">
        <div class="fv-side-head"><i class="fa fa-qrcode" aria-hidden="true"></i> 手机扫码下载</div>
        <div class="fv-side-body is-center">
        <?php if(empty($_GET['share']) && empty($row['pwd']) && empty(libraryMeta($row['id'])['private'])){ ?>
          <img alt="下载二维码" referrerpolicy="no-referrer" src="https://api.qrserver.com/v1/create-qr-code/?size=180x180&amp;margin=10&amp;data=<?php echo urlencode($thisurl);?>">
          <small>用手机扫一扫，直达下载</small>
        <?php }else{ ?>
          <p class="fv-hint">受保护链接不发送到第三方二维码服务，可用 App 本地生成二维码。</p>
        <?php } ?>
        </div>
      </section>

      <section class="pub-card fv-side-actions">
        <a class="btn btn-primary" href="<?php echo htmlspecialchars($downurl, ENT_QUOTES, 'UTF-8')?>"><i class="fa fa-download" aria-hidden="true"></i> 下载文件</a>
        <a class="btn btn-ghost" href="./"><i class="fa fa-list" aria-hidden="true"></i> 返回文件列表</a>
      </section>
    </aside>
  </div>
</div>
<?php include SYSTEM_ROOT.'footer.php';?>
<?php if($filetype==2){?>
<script type="text/javascript" src="<?php echo $cdnpublic?>aplayer/1.10.1/APlayer.min.js"></script>
<script type="text/javascript">
var ap = new APlayer({
  container: document.getElementById('aplayer'),
  loop: 'none',
  theme: '#245dcc',
  audio: [{
      title: '<?php echo addslashes($name)?>',
      author: 'none',
      url: '<?php echo $viewurl_all?>',
      cover: './assets/img/music.png',
  }]
});
</script>
<?php }elseif($filetype==3 && $row['block']==0){?>
<script type="text/javascript" src="assets/js/ckplayer.min.js"></script>
<?php if($type=='m3u8'){$plug='hls.js';?><script src="<?php echo $cdnpublic?>hls.js/1.6.14/hls.min.js"></script><?php }?>
<?php if($type=='flv'||$type=='f4v'){$plug='flv.js';?><script src="<?php echo $cdnpublic?>flv.js/1.6.2/flv.min.js"></script><?php }?>
<script type="text/javascript">
  var videoObject = {
    container: '.videoplayer',
    plug:'<?php echo $plug?>',
    video:'<?php echo $viewurl_all?>',
    webFull:true,
  };
  var player=new ckplayer(videoObject);
</script>
<?php }?>
<script src="<?php echo $cdnpublic?>layer/3.1.1/layer.js"></script>
<script src="<?php echo $cdnpublic?>clipboard.js/1.7.1/clipboard.min.js"></script>
<script>
function fvUnlock(){
  var v = document.getElementById('fv-pwd').value;
  if(!v){ document.getElementById('fv-pwd').focus(); return false; }
  window.location.href = <?php echo json_encode('./file.php?hash='.$row['hash'].(isset($_GET['share']) && is_string($_GET['share'])?'&share='.rawurlencode($_GET['share']):''), JSON_HEX_TAG|JSON_HEX_AMP); ?> + '&pwd=' + encodeURIComponent(v);
  return false;
}
$('.fv-tab').on('click', function(){
  var pane = $(this).data('pane');
  $('.fv-tab').removeClass('is-on').attr('aria-selected','false');
  $(this).addClass('is-on').attr('aria-selected','true');
  $('.fv-pane').removeClass('is-on');
  $('#fv-pane-' + pane).addClass('is-on');
});
function delete_confirm(){
  var hash = $("#hash").val();
  var csrf_token = $("#csrf_token").val();
  var confirmobj = layer.confirm('删除文件后不可恢复，确定删除吗？', {
	  btn: ['确定','取消'], icon: 0
	}, function(){
    var ii = layer.load(2);
	  $.ajax({
      type : 'POST',
      url : 'ajax.php?act=deleteFile',
      data : {hash:hash, csrf_token:csrf_token},
      dataType : 'json',
      success : function(data) {
        layer.close(ii);
        if(data.code == 0){
          layer.alert('删除成功', {icon:1}, function(){window.location.href="./";});
        }else{
          layer.alert(data.msg, {icon:2});
        }
      },
      error:function(data){
        layer.close(ii);
        layer.msg('服务器错误');
      }
	  });
	}, function(){
	  layer.close(confirmobj);
	});
}
$(document).ready(function(){
  var clipboard = new Clipboard('.copy-btn');
  clipboard.on('success', function (e) {
    layer.msg('复制成功！', {icon: 1});
  });
  clipboard.on('error', function (e) {
    layer.msg('复制失败，请长按链接后手动复制', {icon: 2});
  });
})
</script>
</body>
</html>