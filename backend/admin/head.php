<?php
@header('Content-Type: text/html; charset=UTF-8');
$cloudActive=basename($_SERVER['SCRIPT_NAME']??'index.php');
$cloudMod=isset($_GET['mod'])&&is_string($_GET['mod'])?$_GET['mod']:'';
$cloudNav=[
 ['工作空间', [['index.php','overview','仪表盘','dashboard'],['file.php','files','文件管理','folder-open'],['user.php','users','用户管理','users']]],
 ['站点配置', [['set.php?mod=site','site','网站信息','sliders'],['set.php?mod=user','user','登录方式','sign-in'],['set.php?mod=file','file','上传规则','cloud-upload'],['set_stor.php','storage','存储设置','database']]],
 ['系统与集成', [['app_update.php','app_update','App 更新','refresh'],['set.php?mod=api','api','上传 API','code'],['set.php?mod=iptype','iptype','访问与 IP','globe'],['set.php?mod=email','email','邮箱服务','envelope-o']]],
];$cloudGroup='';$cloudLabel='控制台';
foreach($cloudNav as $g){foreach($g[1] as $it){
  $on=strpos($it[0],'?')!==false?($cloudActive==='set.php'&&$cloudMod===$it[1]):$cloudActive===$it[0];
  if($on){$cloudGroup=$g[0];$cloudLabel=$it[2];}
}}
$cloudAccount=$cloudActive==='set.php'&&$cloudMod==='account';
if($cloudAccount){$cloudGroup='系统与集成';$cloudLabel='管理员账号';}
?>
<!DOCTYPE html><html lang="zh-CN"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="theme-color" content="#0b1220">
<title><?php echo htmlspecialchars($title,ENT_QUOTES,'UTF-8'); ?></title>
<link href="../assets/libs/twitter-bootstrap/3.4.1/css/bootstrap.min.css" rel="stylesheet">
<link href="../assets/libs/font-awesome/4.7.0/css/font-awesome.min.css" rel="stylesheet">
<link href="../assets/css/bootstrap-table.css?v=1" rel="stylesheet">
<link href="../assets/css/cloud-ui.css?v=20261115-1" rel="stylesheet">
<link href="../assets/css/admin-ui.css?v=20261212-19" rel="stylesheet">
<script src="../assets/libs/jquery/3.7.1/jquery.min.js"></script>
<script src="../assets/libs/twitter-bootstrap/3.4.1/js/bootstrap.min.js"></script>
</head><body class="cloud-admin<?php echo empty($islogin)?' cloud-auth':''; ?>">
<?php if(!empty($islogin)){ ?>
<aside class="cloud-sidebar" id="cloud-sidebar" aria-label="管理导航">
<a class="cloud-logo" href="./"><span class="cloud-logo-mark"><i class="fa fa-cloud" aria-hidden="true"></i></span><span>彩虹云盘<small>站长控制台</small></span></a>
<button class="cloud-side-close" type="button" aria-label="关闭导航"><i class="fa fa-times" aria-hidden="true"></i></button>
<?php foreach($cloudNav as $group){ ?><div class="cloud-nav-group"><p><?php echo $group[0]; ?></p><nav>
<?php foreach($group[1] as $item){$active=strpos($item[0],'?')!==false?($cloudActive==='set.php'&&$cloudMod===$item[1]):$cloudActive===$item[0]; ?>
<a href="./<?php echo $item[0]; ?>" class="<?php echo $active?'is-active':''; ?>" <?php if($active)echo 'aria-current="page"'; ?>><i class="fa fa-<?php echo $item[3]; ?>" aria-hidden="true"></i><span><?php echo $item[2]; ?></span></a>
<?php } ?></nav></div><?php } ?>
<div class="cloud-sidebar-bottom">
<a class="a-side-user<?php echo $cloudAccount?' is-active':''; ?>" href="./set.php?mod=account"<?php if($cloudAccount)echo ' aria-current="page"'; ?>><span class="a-avatar"><i class="fa fa-user" aria-hidden="true"></i></span><span><b>管理员</b><small>最高权限</small></span></a>
<a href="../" target="_blank" rel="noopener"><i class="fa fa-external-link"></i> 打开网站</a>
<a href="./login.php?logout=1" onclick="return confirm('退出管理后台？')"><i class="fa fa-sign-out"></i> 退出登录</a>
</div>
</aside>
<button class="cloud-nav-mask" aria-label="关闭导航" type="button"></button>
<header class="cloud-admin-bar">
<button class="cloud-menu-toggle" type="button" aria-controls="cloud-sidebar" aria-expanded="false" aria-label="打开导航"><i class="fa fa-bars"></i></button>
<div class="a-crumb"><span class="a-crumb-path">彩虹云盘<i class="fa fa-angle-right"></i><?php echo htmlspecialchars($cloudGroup?:'控制台',ENT_QUOTES,'UTF-8'); ?></span><h1 class="cloud-page-title"><?php echo htmlspecialchars($cloudLabel,ENT_QUOTES,'UTF-8'); ?></h1></div>
<div class="a-bar-actions"><a class="a-bar-link" href="../" target="_blank" rel="noopener"><i class="fa fa-globe"></i><span>查看站点</span></a><a class="a-bar-avatar" href="./set.php?mod=account" title="管理员账号"><i class="fa fa-user"></i></a></div>
</header>
<script>(function(){var toggle=document.querySelector('.cloud-menu-toggle'),mask=document.querySelector('.cloud-nav-mask');function set(open){document.body.classList.toggle('cloud-nav-open',open);toggle.setAttribute('aria-expanded',String(open));}toggle.onclick=function(){set(!document.body.classList.contains('cloud-nav-open'));};mask.onclick=function(){set(false);};var sc=document.querySelector('.cloud-side-close');if(sc)sc.onclick=function(){set(false);};document.querySelectorAll('#cloud-sidebar a').forEach(function(a){a.addEventListener('click',function(){set(false);});});document.addEventListener('keydown',function(e){if(e.key==='Escape')set(false);});})();</script>
<?php } ?>
