<?php
if (version_compare(PHP_VERSION, '8.1.0', '<')) {
    die('require PHP >= 8.1 !');
}
include("./includes/common.php");
require_once SYSTEM_ROOT.'file_library.php';

$searchable = $conf['filesearch']==1;
if(isset($_GET['m']) && $_GET['m']=='mine'){
    $searchable = true;
    $title = '我的文件 - ' . $conf['title'];
    $htext = '我上传的文件';
    if($islogin2){
        $sql = " uid='{$uid}'";
    }else{
        if($conf['userlogin']==1){
            $htext .= '<span class="text-muted" style="font-size:16px">（根据浏览器缓存记录，<a href="login.php">登录</a>后可永久保留记录）</span>';
        }else{
            $htext .= '<span class="text-muted" style="font-size:16px">（根据浏览器缓存记录）</span>';
        }
        if(isset($_SESSION['fileids']) && count($_SESSION['fileids'])>0){
            $ids = array_reverse($_SESSION['fileids']);
            if(count($ids) > 60){
                $ids = array_splice($ids, 0, 60);
            }
            $ids = implode(',',$ids);
            $sql = " id IN ($ids)";
        }else{
            $sql = " 1=2";
        }
    }
    $link = '&m=mine';
}else{
    $title = $conf['title'];
    $htext = '文件列表';
    $sql = " hide=0";
    $link = '';
}
$mineMode = isset($_GET['m']) && $_GET['m']==='mine';
if ($mineMode && !empty($islogin2)) $sql .= ' AND '.libraryWhereVisible(true);
elseif ($mineMode) $sql .= ' AND NOT EXISTS (SELECT 1 FROM pre_file_meta lm WHERE lm.file_id=pre_file.id AND (lm.deleted_at IS NOT NULL OR lm.purged_at IS NOT NULL OR lm.private=1))';
else $sql .= ' AND '.libraryWhereVisible(false);
$kw = isset($_GET['kw']) && is_string($_GET['kw'])?trim(strip_tags($_GET['kw'])):null;
if($searchable && $kw){
    $sql.=" AND name LIKE '%".daddslashes($kw)."%'";
    $link .= '&kw='.urlencode($kw);
}

$numrows=(int)$DB->getColumn("SELECT count(*) from pre_file WHERE{$sql}");
$pagesize=15;
$pages=max(1,(int)ceil($numrows/$pagesize));
$page=isset($_GET['page'])?intval($_GET['page']):1;
if($page<1)$page=1;
if($page>$pages)$page=$pages;
$offset=$pagesize*($page - 1);

$sumSize=(float)$DB->getColumn("SELECT COALESCE(SUM(size),0) FROM pre_file WHERE{$sql}");
$lastTime=$DB->getColumn("SELECT addtime FROM pre_file WHERE{$sql} ORDER BY id DESC LIMIT 1");

$publicHomeUI = true;
include SYSTEM_ROOT.'header.php';

function pub_icon_class($type){
	$icon = type_to_icon((string)$type);
	$map = [
		'fa-file-image-o' => 'is-image',
		'fa-file-audio-o' => 'is-audio',
		'fa-file-video-o' => 'is-video',
		'fa-file-text-o'  => 'is-text',
		'fa-file-code-o'  => 'is-code',
		'fa-file-archive-o' => 'is-archive',
		'fa-file-word-o'  => 'is-word',
		'fa-file-excel-o' => 'is-excel',
		'fa-file-pdf-o'   => 'is-pdf',
		'fa-file-powerpoint-o' => 'is-slide',
		'fa-android'      => 'is-android',
		'fa-apple'        => 'is-apple',
		'fa-windows'      => 'is-windows',
		'fa-linux'        => 'is-linux',
	];
	return [$icon, $map[$icon] ?? 'is-file'];
}
?>
<div class="container pub-home">
  <section class="pub-hero">
    <div class="pub-hero-copy">
      <span class="pub-eyebrow">RAINBOW CLOUD</span>
      <h1><?php echo $mineMode?'你的文件，随时可达':'让文件分享更简单'; ?></h1>
      <p><?php echo $mineMode?'这里是你上传过的全部文件，登录后可长期保留记录。':'上传、预览与分享，在一个清晰的空间里完成。'; ?></p>
      <div class="pub-hero-actions">
        <a class="btn btn-primary" href="./upload.php"><i class="fa fa-cloud-upload" aria-hidden="true"></i> 上传文件</a>
        <?php if(!$mineMode){ ?><a class="btn btn-ghost" href="./?m=mine"><i class="fa fa-folder-open-o" aria-hidden="true"></i> 我的文件</a><?php } ?>
      </div>
    </div>
    <div class="pub-hero-stats">
      <div class="pub-figure"><b><?php echo number_format($numrows); ?></b><small>个文件</small></div>
      <div class="pub-figure"><b><?php echo $numrows?size_format($sumSize):'0 B'; ?></b><small>占用空间</small></div>
      <div class="pub-figure"><b><?php echo $lastTime?date('m-d',strtotime($lastTime)):'—'; ?></b><small>最近上传</small></div>
    </div>
  </section>

  <section class="pub-card">
    <div class="pub-bar">
      <div class="pub-bar-title">
        <h2><?php echo $mineMode?'我上传的文件':'文件列表'?></h2>
        <span class="pub-count">共 <?php echo number_format($numrows); ?> 个</span>
      </div>
      <?php if($searchable){ ?>
      <form class="pub-search" action="./" method="GET" role="search">
        <?php if(isset($_GET['m'])){?><input name="m" type="hidden" value="<?php echo htmlspecialchars($_GET['m'])?>"><?php }?>
        <i class="fa fa-search" aria-hidden="true"></i>
        <input name="kw" class="form-control" type="search" placeholder="搜索文件名" value="<?php echo htmlspecialchars((string)$kw)?>" required>
        <button class="btn btn-primary" type="submit">搜索</button>
      </form>
      <?php } ?>
    </div>

    <div class="pub-list">
      <div class="pub-head">
        <span class="pub-col-idx">#</span>
        <span class="pub-col-name">文件</span>
        <span class="pub-col-size">大小</span>
        <span class="pub-col-type">格式</span>
        <span class="pub-col-time">上传时间</span>
        <span class="pub-col-ip">来源 IP</span>
        <span class="pub-col-act">操作</span>
      </div>
<?php
$rs=$DB->query("SELECT * FROM pre_file WHERE{$sql} ORDER BY id DESC LIMIT $offset,$pagesize");
$i=$offset+1;
$rowsOut='';
while($rs && $res = $rs->fetch())
{
	$fileurl = './down.php/'.$res['hash'].'.'.($res['type']?$res['type']:'file');
	$viewurl = './file.php?hash='.$res['hash'];
	$typename = $res['type']?$res['type']:'未知';
	list($icon,$tint) = pub_icon_class($res['type']);
	$safeName = htmlspecialchars((string)$res['name'], ENT_QUOTES, 'UTF-8');
	$rowsOut .= '<div class="pub-item">'
		.'<span class="pub-col-idx">'.$i++.'</span>'
		.'<span class="pub-col-name"><span class="pub-icon '.$tint.'"><i class="fa '.$icon.'" aria-hidden="true"></i></span><span class="pub-name" title="'.$safeName.'">'.$safeName.'</span></span>'
		.'<span class="pub-col-size">'.size_format($res['size']).'</span>'
		.'<span class="pub-col-type"><span class="pub-chip '.$tint.'">'.htmlspecialchars($typename, ENT_QUOTES, 'UTF-8').'</span></span>'
		.'<span class="pub-col-time">'.$res['addtime'].'</span>'
		.'<span class="pub-col-ip">'.preg_replace('/\d+$/','*',$res['ip']).'</span>'
		.'<span class="pub-col-act"><a class="pub-act" href="'.$fileurl.'" title="下载文件"><i class="fa fa-download" aria-hidden="true"></i> 下载</a>'
		.'<a class="pub-act is-quiet" href="'.$viewurl.'" title="查看详情"><i class="fa fa-external-link" aria-hidden="true"></i> 查看</a></span>'
		.'</div>';
}
if($numrows == 0){
	$rowsOut = '<div class="pub-empty"><i class="fa fa-inbox" aria-hidden="true"></i><b>'.($kw?'没有找到匹配的文件':'还没上传过任何文件').'</b><small>'.($kw?'换个关键词再试试':'上传第一个文件，随时分享给别人').'</small>'.($kw?'':'<a class="btn btn-primary" href="./upload.php">上传文件</a>').'</div>';
}
echo $rowsOut;
?>
    </div>

    <?php /* App (RainbowPan APK) scrapes the legacy table when ajax.php?act=filelist
             is unavailable: <tr><td><b>N</b></td>...</td><td><font ...>type</font></td>...
             Keep it in the DOM, hidden from the redesigned layout. */ ?>
    <div class="pub-legacy" hidden aria-hidden="true">
      <table class="table filelist">
        <thead><tr><th>#</th><th>操作</th><th>文件名</th><th>文件大小</th><th>文件格式</th><th>上传时间</th><th>上传者IP</th></tr></thead>
        <tbody>
<?php
$rs2=$DB->query("SELECT * FROM pre_file WHERE{$sql} ORDER BY id DESC LIMIT $offset,$pagesize");
$j=$offset+1;
while($rs2 && $r2 = $rs2->fetch())
{
	$dl2 = './down.php/'.$r2['hash'].'.'.($r2['type']?$r2['type']:'file');
	$vw2 = './file.php?hash='.$r2['hash'];
	echo '<tr><td><b>'.$j++.'</b></td>'
		.'<td><a href="'.$dl2.'">下载</a>｜<a href="'.$vw2.'">查看</a></td>'
		.'<td><i class="fa '.type_to_icon($r2['type']).' fa-fw"></i>'.htmlspecialchars((string)$r2['name'], ENT_QUOTES, 'UTF-8').'</td>'
		.'<td>'.size_format($r2['size']).'</td>'
		.'<td><font color="blue">'.htmlspecialchars((string)($r2['type']?:'未知'), ENT_QUOTES, 'UTF-8').'</font></td>'
		.'<td>'.htmlspecialchars((string)$r2['addtime'], ENT_QUOTES, 'UTF-8').'</td>'
		.'<td>'.preg_replace('/\d+$/','*',$r2['ip']).'</td></tr>';
}
?>
        </tbody>
      </table>
    </div>

    <div class="pub-foot">
      <span class="pub-sum">共 <?php echo number_format($numrows); ?> 个文件 · 第 <?php echo $page; ?> / <?php echo $pages; ?> 页</span>
      <?php if($pages > 1){ ?>
      <nav class="pub-pager" aria-label="分页">
<?php
$first=1; $prev=$page-1; $next=$page+1; $last=$pages;
if ($page>1) {
	echo '<a href="index.php?page='.$first.$link.'" title="首页">首页</a>';
	echo '<a href="index.php?page='.$prev.$link.'" rel="prev" title="上一页">&laquo;</a>';
} else {
	echo '<span class="is-off">首页</span><span class="is-off">&laquo;</span>';
}
$start=max(1,$page-3);
$end=min($pages,$page+3);
if($start>1) echo '<span class="is-gap">…</span>';
for ($p=$start;$p<$page;$p++) echo '<a href="index.php?page='.$p.$link.'">'.$p.'</a>';
echo '<span class="is-now" aria-current="page">'.$page.'</span>';
for ($p=$page+1;$p<=$end;$p++) echo '<a href="index.php?page='.$p.$link.'">'.$p.'</a>';
if($end<$pages) echo '<span class="is-gap">…</span>';
if ($page<$pages) {
	echo '<a href="index.php?page='.$next.$link.'" rel="next" title="下一页">&raquo;</a>';
	echo '<a href="index.php?page='.$last.$link.'" title="尾页">尾页</a>';
} else {
	echo '<span class="is-off">&raquo;</span><span class="is-off">尾页</span>';
}
?>
      </nav>
      <?php } ?>
    </div>
  </section>
</div>
<?php include SYSTEM_ROOT.'footer.php';?>
<?php if(!empty($conf['gonggao'])){?>
<link href="<?php echo $cdnpublic?>snackbarjs/1.1.0/snackbar.min.css" rel="stylesheet">
<script src="<?php echo $cdnpublic?>snackbarjs/1.1.0/snackbar.min.js"></script>
<script src="<?php echo $cdnpublic?>jquery-cookie/1.4.1/jquery.cookie.min.js"></script>
<script>
$(function() {
    if(!$.cookie('gonggao')){
        $.snackbar({content: "<?php echo $conf['gonggao']?>", timeout: 10000});
        var cookietime = new Date();
        cookietime.setTime(cookietime.getTime() + (60*60*1000));
        $.cookie('gonggao', false, { expires: cookietime });
    }
});
</script>
<?php }?>
</body>
</html>
