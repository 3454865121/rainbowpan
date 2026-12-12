<?php
define('IN_ADMIN', true);
include("../includes/common.php");
$title='仪表盘';
include './head.php';
if($islogin==1){}else exit("<script language='javascript'>window.location.href='./login.php';</script>");
?>
<?php
$mysqlversion=$DB->getColumn("select VERSION()");

function a_hsize($n){
	$n=(float)$n; $u=['B','KB','MB','GB','TB']; $i=0;
	while($n>=1024 && $i<4){ $n/=1024; $i++; }
	return ($i?rtrim(rtrim(number_format($n,($n<10?2:1),'.',''),'0'),'.'):(string)round($n)).' '.$u[$i];
}

$week=[]; for($i=6;$i>=0;$i--){ $week[date('Y-m-d',strtotime("-$i day"))]=0; }
$wrows=$DB->getAll("SELECT DATE(addtime) d,COUNT(*) c FROM pre_file WHERE addtime>='".date('Y-m-d',strtotime('-6 day'))." 00:00:00' GROUP BY DATE(addtime)");
if(is_array($wrows)) foreach($wrows as $r){ if(isset($week[$r['d']])) $week[$r['d']]=(int)$r['c']; }
$wmax=max(1,max($week));

$fileTotal=(int)$DB->getColumn("SELECT count(*) FROM pre_file");
$sizeTotal=(float)$DB->getColumn("SELECT COALESCE(SUM(size),0) FROM pre_file");
$userTotal=(int)$DB->getColumn("SELECT count(*) FROM pre_user");

$typeRows=$DB->getAll("SELECT type,COUNT(*) c,COALESCE(SUM(size),0) s FROM pre_file GROUP BY type ORDER BY s DESC LIMIT 6");
if(!is_array($typeRows)) $typeRows=[];
$palette=['#2f6bff','#12b76a','#f79009','#7a5af8','#06aed4','#f04438'];
$segs=[]; $acc=0;
foreach($typeRows as $i=>$r){
	$p=$sizeTotal>0?((float)$r['s']/$sizeTotal*100):0;
	$start=$acc; $acc+=$p;
	$segs[]=$palette[$i%6].' '.round($start,2).'% '.round($acc,2).'%';
}
if(!$segs) $segs=['#e6ebf3 0% 100%'];
$donut='conic-gradient('.implode(',',$segs).')';

$recentFiles=$DB->getAll("SELECT id,name,type,size,addtime FROM pre_file ORDER BY id DESC LIMIT 3");
if(!is_array($recentFiles)) $recentFiles=[];
$recentUsers=$DB->getAll("SELECT uid,nickname,type,addtime FROM pre_user ORDER BY uid DESC LIMIT 3");
if(!is_array($recentUsers)) $recentUsers=[];

$hour=(int)date('G');
$greet=$hour<6?'夜深了':($hour<11?'早上好':($hour<14?'中午好':($hour<18?'下午好':'晚上好')));
$weekNames=['日','一','二','三','四','五','六'];
?>
<div class="container">
<div class="col-md-12 center-block" style="float: none;">
<div id="browser-notice"></div>

<section class="cloud-hero a-hero">
  <div class="a-hero-copy">
    <span class="cloud-eyebrow"><?php echo $greet; ?>，管理员</span>
    <h1>站点今天运转正常</h1>
    <p><?php echo $fileTotal; ?> 个文件占用 <?php echo a_hsize($sizeTotal); ?> · <?php echo $userTotal; ?> 位注册用户 · 数据时间 <?php echo htmlspecialchars($date,ENT_QUOTES,'UTF-8'); ?></p>
  </div>
  <div class="a-hero-side">
    <div class="a-hero-actions">
      <a class="btn btn-primary" href="file.php"><i class="fa fa-folder-open"></i> 管理文件</a>
      <a class="btn btn-default" href="set.php?mod=file"><i class="fa fa-cloud-upload"></i> 上传设置</a>
    </div>
  </div>
</section>

<div class="a-stats">
  <a class="a-stat a-stat--accent" href="file.php">
    <span class="a-stat-icon"><i class="fa fa-cloud"></i></span>
    <span class="a-stat-meta"><span class="a-stat-label">文件总数</span><span class="a-stat-value" id="count1"><?php echo $fileTotal; ?></span><span class="a-stat-sub">占用 <?php echo a_hsize($sizeTotal); ?></span></span>
    <i class="fa fa-angle-right a-stat-go"></i>
  </a>
  <a class="a-stat" href="file.php">
    <span class="a-stat-icon is-green"><i class="fa fa-cloud-upload"></i></span>
    <span class="a-stat-meta"><span class="a-stat-label">今日上传</span><span class="a-stat-value" id="count2"><?php echo $week[date('Y-m-d')] ?? 0; ?></span><span class="a-stat-sub">近 7 天共 <?php echo array_sum($week); ?></span></span>
    <i class="fa fa-angle-right a-stat-go"></i>
  </a>
  <a class="a-stat" href="file.php">
    <span class="a-stat-icon is-amber"><i class="fa fa-inbox"></i></span>
    <span class="a-stat-meta"><span class="a-stat-label">昨日上传</span><span class="a-stat-value" id="count3"><?php echo $week[date('Y-m-d',strtotime('-1 day'))] ?? 0; ?></span><span class="a-stat-sub">单日峰值 <?php echo $wmax; ?></span></span>
    <i class="fa fa-angle-right a-stat-go"></i>
  </a>
  <a class="a-stat" href="user.php">
    <span class="a-stat-icon is-violet"><i class="fa fa-users"></i></span>
    <span class="a-stat-meta"><span class="a-stat-label">注册用户</span><span class="a-stat-value" id="count4"><?php echo $userTotal; ?></span><span class="a-stat-sub"><?php echo $recentUsers?'最近一位 '.date('m-d',strtotime($recentUsers[0]['addtime'])):'等待首位用户'; ?></span></span>
    <i class="fa fa-angle-right a-stat-go"></i>
  </a>
</div>

<div class="a-grid a-grid--dash">
  <section class="a-card a-card--chart">
    <div class="a-card-head"><h2><i class="fa fa-bar-chart"></i> 近 7 天上传</h2><span class="a-card-hint">共 <?php echo array_sum($week); ?> 个文件</span></div>
    <div class="a-bars">
      <?php foreach($week as $d=>$c){ $h=max(3,round($c/$wmax*100)); $isToday=$d===date('Y-m-d'); ?>
      <div class="a-bar<?php echo $isToday?' is-today':''; ?>" title="<?php echo $d.' · '.$c.' 个'; ?>">
        <span class="a-bar-val"><?php echo $c; ?></span>
        <span class="a-bar-track"><span class="a-bar-fill" style="height:<?php echo $h; ?>%"></span></span>
        <span class="a-bar-x"><?php echo $isToday?'今天':'周'.$weekNames[(int)date('w',strtotime($d))]; ?></span>
      </div>
      <?php } ?>
    </div>
  </section>

  <section class="a-card">
    <div class="a-card-head"><h2><i class="fa fa-pie-chart"></i> 存储分布</h2><span class="a-card-hint"><?php echo a_hsize($sizeTotal); ?></span></div>
    <div class="a-donut-row">
      <div class="a-donut" style="background:<?php echo $donut; ?>"><span><b><?php echo a_hsize($sizeTotal); ?></b><small>总计</small></span></div>
      <ul class="a-legend">
        <?php if(!$typeRows){ ?><li class="is-empty">暂无文件</li><?php } ?>
        <?php foreach($typeRows as $i=>$r){ $p=$sizeTotal>0?round((float)$r['s']/$sizeTotal*100,1):0; ?>
        <li><i style="background:<?php echo $palette[$i%6]; ?>"></i><span><?php echo htmlspecialchars((string)($r['type']?:'未知'),ENT_QUOTES,'UTF-8'); ?></span><b><?php echo $p; ?>%</b><small><?php echo (int)$r['c']; ?> 个</small></li>
        <?php } ?>
      </ul>
    </div>
  </section>
</div>

<div class="a-grid a-grid--dash">
  <section class="a-card">
    <div class="a-card-head"><h2><i class="fa fa-clock-o"></i> 最新文件</h2><a class="a-card-more" href="file.php">全部 <i class="fa fa-angle-right"></i></a></div>
    <ul class="a-list">
      <?php if(!$recentFiles){ ?><li class="is-empty">还没有上传记录</li><?php } ?>
      <?php foreach($recentFiles as $f){ ?>
      <li>
        <span class="a-list-icon is-<?php echo htmlspecialchars((string)($f['type']?:'file'),ENT_QUOTES,'UTF-8'); ?>"><i class="fa fa-file-o"></i></span>
        <span class="a-list-body"><b><?php echo htmlspecialchars((string)$f['name'],ENT_QUOTES,'UTF-8'); ?></b><small><?php echo a_hsize($f['size']); ?> · <?php echo htmlspecialchars((string)$f['addtime'],ENT_QUOTES,'UTF-8'); ?></small></span>
        <span class="a-list-tag"><?php echo htmlspecialchars((string)($f['type']?:'—'),ENT_QUOTES,'UTF-8'); ?></span>
      </li>
      <?php } ?>
    </ul>
  </section>

  <section class="a-card">
    <div class="a-card-head"><h2><i class="fa fa-user-plus"></i> 最近注册</h2><a class="a-card-more" href="user.php">全部 <i class="fa fa-angle-right"></i></a></div>
    <ul class="a-list">
      <?php if(!$recentUsers){ ?><li class="is-empty">还没有注册用户</li><?php } ?>
      <?php foreach($recentUsers as $u){ ?>
      <li>
        <span class="a-list-avatar"><?php echo htmlspecialchars(mb_substr((string)($u['nickname']?:'游'),0,1,'UTF-8'),ENT_QUOTES,'UTF-8'); ?></span>
        <span class="a-list-body"><b><?php echo htmlspecialchars((string)($u['nickname']?:('用户'.$u['uid'])),ENT_QUOTES,'UTF-8'); ?></b><small>UID <?php echo (int)$u['uid']; ?> · <?php echo htmlspecialchars((string)$u['addtime'],ENT_QUOTES,'UTF-8'); ?></small></span>
        <span class="a-list-tag"><?php echo $u['type']==='qq'?'QQ':($u['type']==='wx'?'微信':'邮箱'); ?></span>
      </li>
      <?php } ?>
    </ul>
  </section>
</div>

<div class="a-grid a-grid--dash a-grid--info">
  <section class="a-card">
    <div class="a-card-head"><h2><i class="fa fa-server"></i> 运行环境与版本</h2><span class="a-card-hint"><?php echo htmlspecialchars((string)($mysqlversion), ENT_QUOTES, 'UTF-8'); ?></span></div>
    <dl class="a-kv">
      <div><dt>PHP</dt><dd><?php echo phpversion(); ?> <?php echo ZEND_THREAD_SAFE?'TS':'NTS'; ?></dd></div>
      <div><dt>MySQL</dt><dd><?php echo htmlspecialchars((string)$mysqlversion, ENT_QUOTES, 'UTF-8'); ?></dd></div>
      <div><dt>服务器时间</dt><dd><?php echo htmlspecialchars($date,ENT_QUOTES,'UTF-8'); ?></dd></div>
      <div><dt>程序版本</dt><dd>v<?php echo VERSION; ?></dd></div>
      <div><dt>数据版本</dt><dd><?php echo DB_VERSION; ?></dd></div>
      <div><dt>更新方式</dt><dd>本地维护</dd></div>
    </dl>
  </section>

  <section class="a-card">
    <div class="a-card-head"><h2><i class="fa fa-bolt"></i> 快捷操作</h2></div>
    <div class="a-quick a-quick--compact">
      <a href="file.php"><i class="fa fa-folder-open"></i><span>管理文件</span></a>
      <a href="user.php"><i class="fa fa-users"></i><span>管理用户</span></a>
      <a href="set.php?mod=site"><i class="fa fa-sliders"></i><span>网站信息</span></a>
      <a href="set_stor.php"><i class="fa fa-database"></i><span>存储设置</span></a>
      <a href="app_update.php"><i class="fa fa-refresh"></i><span>App 更新</span></a>
      <a href="set.php?mod=account"><i class="fa fa-user-circle-o"></i><span>管理员账号</span></a>
    </div>
  </section>
</div>

</div>
</div>
<script>
$(document).ready(function(){
    $.ajax({
        type : "GET",
        url : "ajax.php?act=getcount",
        dataType : 'json',
        async: true,
        success : function(data) {
            if(data && data.code == 0){
                $('#count1').html(data.count1);
                $('#count2').html(data.count2);
                $('#count3').html(data.count3);
                $('#count4').html(data.count4);
            }
        }
    })
})
</script>
<script>
function speedModeNotice(){
    var ua = window.navigator.userAgent;
    if(ua.indexOf('Windows NT')>-1 && ua.indexOf('Trident/')>-1){
        var html = "<div class=\"alert alert-warning\">当前浏览器是兼容模式，为确保后台功能正常使用，请切换到<b>极速模式</b>！<br>操作方法：点击浏览器地址栏右侧的IE符号 <i class='fa fa-internet-explorer'></i> → 选择“<i class='fa fa-flash'></i> 极速模式”</div>";
        $("#browser-notice").html(html)
    }
}
speedModeNotice();
</script>
</body></html>
