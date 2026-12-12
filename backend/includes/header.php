<?php
@header('Content-Type: text/html; charset=UTF-8');
?><!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8">
  <meta name="renderer" content="webkit">
  <meta http-equiv="X-UA-Compatible" content="IE=edge">
  <title><?php echo $title?></title>
  <meta name="keywords" content="<?php echo $conf['keywords']?>">
  <meta name="description" content="<?php echo $conf['description']?>">
  <!-- Mobile support -->
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="apple-mobile-web-app-capable" content="yes">
  <meta name="apple-mobile-web-app-status-bar-style" content="black">
  <meta name="format-detection" content="telephone=no">
  <!-- Bootstrap Material Design -->
  <link href="<?php echo $cdnpublic?>font-awesome/4.7.0/css/font-awesome.min.css" rel="stylesheet">
  <link href="<?php echo $cdnpublic?>twitter-bootstrap/3.4.1/css/bootstrap.min.css" rel="stylesheet">
  <link href="<?php echo $cdnpublic?>bootstrap-material-design/0.5.10/css/bootstrap-material-design.min.css" rel="stylesheet">
  <link href="<?php echo $cdnpublic?>bootstrap-material-design/0.5.10/css/ripples.min.css" rel="stylesheet">
  <?php if($is_file){?><link rel="stylesheet" href="<?php echo $cdnpublic?>aplayer/1.10.1/APlayer.min.css"><link href="assets/css/ckplayer.css" rel="stylesheet"><?php }?>
  <link href="assets/css/style.css?v=<?php echo VERSION?>" rel="stylesheet">
  <link href="assets/css/cloud-ui.css?v=20261115-1" rel="stylesheet">
  <?php if(!empty($publicHomeUI) || !empty($publicUI)){ ?><link href="assets/css/public-ui.css?v=20261212-20" rel="stylesheet"><?php } ?>
  <!--[if lt IE 9]>
    <script src="<?php echo $cdnpublic?>html5shiv/3.7.3/html5shiv.min.js"></script>
    <script src="<?php echo $cdnpublic?>respond.js/1.4.2/respond.min.js"></script>
  <![endif]-->
  <script type="text/javascript" src="<?php echo $cdnpublic?>jquery/3.7.1/jquery.min.js"></script>
</head>
<body class="cloud-public">

  <div class="navbar navbar-default cloud-navbar">
      <div class="container">
        <div class="navbar-header">
          <button type="button" class="navbar-toggle" data-toggle="collapse" data-target=".navbar-responsive-collapse" aria-label="展开网站导航" aria-expanded="false">
            <span class="icon-bar"></span>
            <span class="icon-bar"></span>
            <span class="icon-bar"></span>
          </button>
          <a class="navbar-brand" href="./"><span class="cloud-logo-mark"><i class="fa fa-cloud" aria-hidden="true"></i></span> <?php echo htmlspecialchars($conf['title'],ENT_QUOTES,'UTF-8');?></a>
        </div>
        <div class="navbar-collapse collapse navbar-responsive-collapse">
          <ul class="nav navbar-nav">
            <li class="<?php echo checkIfActive('index,')?>"><a href="./"><i class="fa fa-list" aria-hidden="true"></i> 文件列表</a></li>
            <?php if(!empty($islogin2)){ ?><li><a href="./library.php"><i class="fa fa-folder-open"></i> 回收站</a></li><li><a href="./devices.php"><i class="fa fa-desktop"></i> 登录设备</a></li><?php } ?>
            <li class="<?php echo checkIfActive('upload')?>"><a href="./upload.php"><i class="fa fa-upload" aria-hidden="true"></i> 上传文件</a></li>
            <?php if($is_file){?>
            <li class="<?php echo checkIfActive('file')?>"><a href=""><i class="fa fa-file" aria-hidden="true"></i> 文件查看</a></li>
            <?php }?>
          </ul>
          <ul class="nav navbar-nav navbar-right">
            <li class="<?php echo checkIfActive('mine')?>"><a href="./?m=mine"><i class="fa fa-folder-open" aria-hidden="true"></i> 我的文件</a></li>
            <?php if($conf['userlogin']){?>
              <?php if($islogin2){?>
              <li class="dropdown">
                <?php require_once SYSTEM_ROOT.'account_avatar.php'; $accountImage = accountAvatar($userrow); ?>
                <a data-target="#" class="dropdown-toggle" data-toggle="dropdown"><?php if($accountImage !== ''){ ?><img src="<?php echo htmlspecialchars($accountImage, ENT_QUOTES, 'UTF-8'); ?>" alt="账号头像" width="24" height="24" referrerpolicy="no-referrer" style="border-radius:50%;object-fit:cover" onerror="this.style.display='none';this.nextElementSibling.style.display='inline'"><i class="fa fa-user-circle" style="display:none" aria-hidden="true"></i><?php }else{ ?><i class="fa fa-user-circle" aria-hidden="true"></i><?php } ?> <?php echo $userrow['nickname']?><b class="caret"></b></a>
                <ul class="dropdown-menu">
                  <li><a href="./account.php"><i class="fa fa-user-circle" aria-hidden="true"></i> 账号管理</a></li>
                  <?php if($userrow['type']==='qq'){ ?><li><a href="./bind_email.php"><i class="fa fa-envelope" aria-hidden="true"></i> 绑定QQ邮箱</a></li><?php } ?>
                  <li><a href="./login.php?logout=1" onclick="return confirm('是否确定退出登录？')"><i class="fa fa-sign-out" aria-hidden="true"></i> 退出登录</a></li>
                </ul>
              </li>
              <?php }else{?>
              <li class="<?php echo checkIfActive('login')?>"><a href="./login.php"><i class="fa fa-user-circle" aria-hidden="true"></i> 登录 / 注册</a></li>
              <?php }?>
            <?php }?>
          </ul>
      </div>
    </div>
  </div>