<?php
include __DIR__.'/includes/common.php';
require_once SYSTEM_ROOT.'file_library.php';
$hash = isset($_GET['hash']) && is_string($_GET['hash']) ? $_GET['hash'] : '';
$row=$DB->getRow('SELECT * FROM pre_file WHERE hash=:hash LIMIT 1',[':hash'=>$hash]);
if(!$row || !libraryCanAccess($row,$_GET['share']??null)){
    http_response_code(200);
    $publicUI = true;
    $title='文件不存在 - '.$conf['title'];
    include SYSTEM_ROOT.'header.php';
    echo '<div class="container pub-home fv-page"><div class="pub-card fv-main" style="max-width:520px;margin:40px auto">'
        .'<div class="fv-stage"><div class="fv-placeholder">'
        .'<span class="fv-badge is-warn"><i class="fa fa-exclamation-triangle" aria-hidden="true"></i></span>'
        .'<b>文件不存在</b><small>链接可能已失效或没有访问权限</small>'
        .'<div class="fv-actions"><a class="btn btn-primary" href="./">查看文件列表</a></div>'
        .'</div></div></div></div>';
    include SYSTEM_ROOT.'footer.php';
    exit;
}
$pwd=isset($_GET['pwd'])&&is_string($_GET['pwd'])?$_GET['pwd']:'';
$owner=libraryUid()>0&&libraryUid()===(int)$row['uid'];
if(!empty($row['pwd']) && !$owner && !hash_equals($row['pwd'],$pwd)){
    http_response_code(200);
    $publicUI = true;
    $title='需要密码 - '.$conf['title'];
    include SYSTEM_ROOT.'header.php';
    echo '<div class="container pub-home fv-page"><div class="pub-card fv-main" style="max-width:520px;margin:40px auto">'
        .'<div class="fv-stage"><div class="fv-placeholder">'
        .'<span class="fv-badge is-lock"><i class="fa fa-lock" aria-hidden="true"></i></span>'
        .'<b>此文件需要密码</b><small>请先在文件详情页输入下载密码</small>'
        .'<div class="fv-actions"><a class="btn btn-primary" href="./file.php?hash='.htmlspecialchars(rawurlencode($row['hash']),ENT_QUOTES,'UTF-8').'">去文件详情</a></div>'
        .'</div></div></div></div>';
    include SYSTEM_ROOT.'footer.php';
    exit;
}
$ext=strtolower($row['type']);
$url=($ext==='pdf'?'view.php/':'down.php/').rawurlencode($row['hash']).'.'.rawurlencode($ext);
if(!empty($row['pwd']))$url.='&'.rawurlencode($row['pwd']);
if(isset($_GET['share'])&&is_string($_GET['share']))$url.='?share='.rawurlencode($_GET['share']);
$title='预览 - '.html_entity_decode($row['name'],ENT_QUOTES,'UTF-8');
$safeName=htmlspecialchars(html_entity_decode($row['name'],ENT_QUOTES,'UTF-8'),ENT_QUOTES,'UTF-8');
$safeUrl=htmlspecialchars($url,ENT_QUOTES,'UTF-8');
$iconFile=type_to_icon((string)$row['type']);
$tintMap=['fa-file-image-o'=>'is-image','fa-file-audio-o'=>'is-audio','fa-file-video-o'=>'is-video','fa-file-text-o'=>'is-text','fa-file-code-o'=>'is-code','fa-file-archive-o'=>'is-archive','fa-file-word-o'=>'is-word','fa-file-excel-o'=>'is-excel','fa-file-pdf-o'=>'is-pdf','fa-file-powerpoint-o'=>'is-slide','fa-android'=>'is-android','fa-apple'=>'is-apple','fa-windows'=>'is-windows','fa-linux'=>'is-linux'];
$tint=$tintMap[$iconFile] ?? 'is-file';
$publicUI = true;
include SYSTEM_ROOT.'header.php';
?>
<div class="container pub-home pv-page">
  <nav class="fv-crumb" aria-label="位置">
    <a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 文件列表</a>
    <span aria-hidden="true">/</span>
    <b><?php echo $safeName ?></b>
  </nav>

  <section class="pub-card pv-main">
    <div class="fv-head">
      <span class="pub-icon <?php echo $tint ?>"><i class="fa <?php echo $iconFile ?>" aria-hidden="true"></i></span>
      <span class="fv-title">
        <b><?php echo $safeName ?></b>
        <small><?php echo size_format($row['size']); ?> · <?php echo strtoupper(htmlspecialchars((string)$row['type'],ENT_QUOTES,'UTF-8')) ?></small>
      </span>
      <a class="pub-act pv-dl" href="<?php echo $safeUrl ?>"><i class="fa fa-download" aria-hidden="true"></i> 下载</a>
    </div>
<?php if($ext==='pdf'){ ?>
    <div class="pv-stage">
      <object type="application/pdf" data="<?php echo $safeUrl ?>" class="pv-frame"><p>浏览器不支持 PDF 预览，请下载后打开。</p></object>
    </div>
<?php }elseif(in_array($ext,['mp4','webm','mov','m4v','mkv'],true)){ ?>
    <div class="pv-stage is-dark">
      <video controls playsinline preload="metadata" class="pv-video" src="<?php echo $safeUrl ?>"></video>
    </div>
    <p class="pv-note"><i class="fa fa-info-circle" aria-hidden="true"></i> 能否播放取决于浏览器与设备解码器，不行就下载后用本地播放器打开。</p>
<?php }elseif(in_array($ext,['txt','md','json','log','csv','xml','yaml','yml','ini','conf','js','css','html','php','java','py'],true)){ ?>
    <div class="pv-stage is-text">
      <div class="pv-bar">
        <div class="pv-copy">
          <i class="fa fa-search" aria-hidden="true"></i>
          <input id="text-search" class="form-control" placeholder="在文本中查找">
          <button id="find" class="btn btn-ghost" type="button">查找下一个</button>
        </div>
      </div>
      <textarea id="text-body" readonly class="form-control pv-text" aria-label="文本内容">正在读取…</textarea>
    </div>
    <script>(function(){var box=document.getElementById('text-body'),next=0;fetch(<?php echo json_encode($url,JSON_HEX_TAG|JSON_HEX_AMP); ?>,{credentials:'same-origin'}).then(function(r){if(!r.ok)throw Error();var n=Number(r.headers.get('Content-Length')||0);if(n>1048576)throw Error('文本超过1MB，请下载查看');if(!r.body||!r.body.getReader)throw Error('浏览器不支持受限流读取，请下载查看');var reader=r.body.getReader(),parts=[],size=0;function read(){return reader.read().then(function(x){if(x.done){var data=new Uint8Array(size),at=0;parts.forEach(function(p){data.set(p,at);at+=p.length;});var enc=data[0]===255&&data[1]===254?'utf-16le':data[0]===254&&data[1]===255?'utf-16be':'utf-8';box.value=new TextDecoder(enc).decode(data);return;}size+=x.value.length;if(size>1048576){reader.cancel();throw Error('文本超过1MB，请下载查看');}parts.push(x.value);return read();});}return read();}).catch(function(e){box.value=e.message||'读取失败，请下载查看';});document.getElementById('find').onclick=function(){var s=document.getElementById('text-search').value;if(!s)return;var i=box.value.indexOf(s,next);if(i<0)i=box.value.indexOf(s);if(i>=0){box.focus();box.setSelectionRange(i,i+s.length);next=i+s.length;}};})();</script>
<?php }elseif(in_array($ext,['png','jpg','jpeg','gif','bmp','webp','ico','svg','avif'],true)){ ?>
    <div class="pv-stage is-dark">
      <a class="pv-image" href="<?php echo $safeUrl ?>" title="点击查看原图"><img alt="<?php echo $safeName ?>" src="<?php echo $safeUrl ?>"></a>
    </div>
<?php }else{ ?>
    <div class="pv-stage">
      <div class="fv-placeholder">
        <span class="fv-badge <?php echo $tint ?>"><i class="fa <?php echo $iconFile ?>" aria-hidden="true"></i></span>
        <b><?php echo $safeName ?></b>
        <small><?php echo size_format($row['size']); ?> · <?php echo htmlspecialchars((string)($row['type']?:'未知'),ENT_QUOTES,'UTF-8') ?></small>
        <em>该格式暂不支持内嵌预览</em>
        <div class="fv-actions"><a class="btn btn-primary" href="<?php echo $safeUrl ?>"><i class="fa fa-download" aria-hidden="true"></i> 下载文件</a></div>
      </div>
    </div>
<?php } ?>
  </section>
</div>
<?php include SYSTEM_ROOT.'footer.php'; ?>
</body></html>
