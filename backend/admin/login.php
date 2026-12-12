<?php
/**
 * 登录
**/
$verifycode = 1;//验证码开关

if(!function_exists("imagecreate") || !file_exists('code.php'))$verifycode=0;
define('IN_ADMIN', true);
include("../includes/common.php");
if(isset($_POST['user']) && isset($_POST['pass'])){
	if(!$_SESSION['pass_error'])$_SESSION['pass_error']=0;
	$user=(string)$_POST['user'];
	$pass=(string)$_POST['pass'];
	$code=daddslashes($_POST['code']);
	if ($verifycode==1 && (!$code || strtolower($code) != $_SESSION['vc_code'])) {
		unset($_SESSION['vc_code']);
		@header('Content-Type: text/html; charset=UTF-8');
		exit("<script language='javascript'>alert('验证码错误！');history.go(-1);</script>");
	}elseif($_SESSION['pass_error']>5) {
		@header('Content-Type: text/html; charset=UTF-8');
		exit("<script language='javascript'>alert('用户名或密码不正确！');history.go(-1);</script>");
	}elseif($user===$conf['admin_user'] && $pass===$conf['admin_pwd']) {
		$session=md5($user.$pass.$password_hash);
		$expiretime=time()+2592000;
		$token=authcode("{$user}\t{$session}\t{$expiretime}", 'ENCODE', SYS_KEY);
		ob_clean();
		setcookie("admin_token", $token, time() + 2592000);
		@header('Content-Type: text/html; charset=UTF-8');
		exit("<script language='javascript'>alert('登陆管理中心成功！');window.location.href='./';</script>");
	}else {
		$_SESSION['pass_error']++;
		@header('Content-Type: text/html; charset=UTF-8');
		exit("<script language='javascript'>alert('用户名或密码不正确！');history.go(-1);</script>");
	}
}elseif(isset($_GET['logout'])){
	setcookie("admin_token", "", time() - 2592000);
	@header('Content-Type: text/html; charset=UTF-8');
	exit("<script language='javascript'>alert('您已成功注销本次登陆！');window.location.href='./login.php';</script>");
}elseif($islogin==1){
	exit("<script language='javascript'>alert('您已登陆！');window.location.href='./';</script>");
}
$title='用户登录';
?>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
	<meta charset="UTF-8">
	<meta name="renderer" content="webkit">
	<meta name="viewport" content="width=device-width, initial-scale=1">
	<meta name="theme-color" content="#0b1220">
	<title>管理员登录 · 彩虹云盘</title>
	<link href="../assets/libs/twitter-bootstrap/3.4.1/css/bootstrap.min.css" rel="stylesheet"/>
	<link href="../assets/libs/font-awesome/4.7.0/css/font-awesome.min.css" rel="stylesheet"/>
	<link href="../assets/css/cloud-ui.css?v=20261115-1" rel="stylesheet">
	<link href="../assets/css/admin-ui.css?v=20261212-19" rel="stylesheet">
</head>
<body class="cloud-admin cloud-auth">
<div class="a-auth">
	<div class="a-auth-brand">
		<div class="a-auth-brand-top"><span class="a-auth-logo"><i class="fa fa-cloud"></i></span><span>彩虹云盘</span></div>
		<div>
			<h1>站长控制台</h1>
			<p>文件、用户、存储与发布渠道，都在同一个后台完成。</p>
			<ul class="a-auth-points">
				<li><i class="fa fa-folder-open"></i><span>文件与回收站全生命周期管理</span></li>
				<li><i class="fa fa-users"></i><span>用户状态、登录方式与权限控制</span></li>
				<li><i class="fa fa-refresh"></i><span>App 版本与安装包自主发布</span></li>
			</ul>
		</div>
		<p class="a-auth-brand-foot">RAINBOW CLOUD · ADMIN CONSOLE</p>
	</div>
	<div class="a-auth-form">
		<form class="a-auth-card" method="post">
			<span class="a-auth-eyebrow">SIGN IN</span>
			<h2>登录管理后台</h2>
			<p class="a-auth-sub">请输入管理员账号继续</p>
			<label for="admin-user">管理员用户名</label>
			<div class="a-field">
				<input id="admin-user" required name="user" type="text" class="form-control" placeholder="请输入用户名" autocomplete="username">
				<i class="fa fa-user"></i>
			</div>
			<label for="admin-pass">登录密码</label>
			<div class="a-field">
				<input id="admin-pass" required name="pass" type="password" class="form-control" placeholder="请输入密码" autocomplete="current-password"/>
				<i class="fa fa-lock"></i>
			</div>
			<button type="submit" class="a-auth-submit">登录控制台 <i class="fa fa-arrow-right"></i></button>
			<a class="a-auth-back" href="../">返回网站首页</a>
		</form>
	</div>
</div>
</body>
</html>
