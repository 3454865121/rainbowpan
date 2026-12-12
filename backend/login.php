<?php
include("./includes/common.php");

if(!$conf['userlogin']){
    @header('Content-Type: text/html; charset=UTF-8');
	exit("<script language='javascript'>alert('未开启登录');window.location.href='./';</script>");
}
if(isset($_GET['logout'])){
	if(!checkRefererHost())exit();
	setcookie("user_token", "", time() - 1, '/');
	@header('Content-Type: text/html; charset=UTF-8');
	exit("<script language='javascript'>alert('您已成功注销本次登录！');window.location.href='./login.php';</script>");
}elseif($islogin2==1){
	@header('Content-Type: text/html; charset=UTF-8');
	exit("<script language='javascript'>alert('您已登录！');window.location.href='./';</script>");
}elseif(isset($_GET['act']) && $_GET['act']=='connect'){
    @header('Content-Type: application/json; charset=UTF-8');
    $type = isset($_POST['type'])?$_POST['type']:exit('{"code":-1,"msg":"no type"}');
    if(!$conf['login_apiurl'] || !$conf['login_appid'] || !$conf['login_appkey'])exit('{"code":-1,"msg":"未配置好快捷登录接口信息"}');
    $Oauth = new \lib\Oauth($conf['login_apiurl'], $conf['login_appid'], $conf['login_appkey']);
    $res = $Oauth->login($type);
    if(isset($res['code']) && $res['code']==0){
        $result = ['code'=>0, 'url'=>$res['url']];
    }elseif(isset($res['code'])){
        $result = ['code'=>-1, 'msg'=>$res['msg']];
    }else{
        $result = ['code'=>-1, 'msg'=>'快捷登录接口请求失败'];
    }
    exit(json_encode($result));
}elseif($_GET['code'] && $_GET['type'] && $_GET['state']){
	if($_GET['state'] != $_SESSION['Oauth_state']){
		sysmsg("<h2>The state does not match. You may be a victim of CSRF.</h2>");
	}
	$type = $_GET['type'];
    $typename = $type=='wx'?'微信':'QQ';
	$Oauth = new \lib\Oauth($conf['login_apiurl'], $conf['login_appid'], $conf['login_appkey']);
	$arr = $Oauth->callback();
	if(isset($arr['code']) && $arr['code']==0){
		$openid=$arr['social_uid'];
		$access_token=$arr['access_token'];
		$nickname=trim($arr['nickname']);
        if(empty($nickname) || $nickname=='-') $nickname = $typename.'用户';
		$faceimg=$arr['faceimg'];
	}elseif(isset($arr['code'])){
		sysmsg('<h3>error:</h3>'.$arr['errcode'].'<h3>msg  :</h3>'.$arr['msg']);
	}else{
		sysmsg('获取登录数据失败');
	}

    $userrow=$DB->find('user','*',['type'=>$type, 'openid'=>$openid], null, '1');
	if(!$userrow){
        if(!$DB->insert('user', [
            'type' => $type,
            'openid' => $openid,
            'nickname' => $nickname,
            'faceimg' => $faceimg,
            'enable' => 1,
            'regip' => $clientip,
            'loginip' => $clientip,
            'addtime' => 'NOW()',
            'lasttime' => 'NOW()',
        ]))sysmsg('用户注册失败 '.$DB->error());
        $uid = $DB->lastInsertId();
	}else{
        if($userrow['enable']==0){
            $_SESSION['user_block'] = true;
            sysmsg('当前用户已被禁止登录');
        }
        $uid = $userrow['uid'];
        $DB->update('user', ['loginip' => $clientip, 'lasttime'=>'NOW()'], ['uid'=>$uid]);
    }
    if($_SESSION['user_block']){
        $DB->update('user', ['enable' => 0], ['uid'=>$uid]);
        sysmsg('当前用户已被禁止登录');
    }
    require_once SYSTEM_ROOT.'account_files.php';
    if (!accountClaimSessionFiles($uid)) sysmsg('文件归属同步失败，请稍后重新登录');
    $token = accountSecurityIssueToken($uid, $type, $openid);
    if ($token === false) sysmsg('账号状态已变化，请重新登录');
    ob_clean();
    exit("<script language='javascript'>window.location.href='./';</script>");
}

$title = '用户登录 - ' . $conf['title'];
$publicUI = true;
include SYSTEM_ROOT.'header.php';
?>
<div class="container pub-home au-page">
  <div class="au-shell">
    <div class="au-brand">
      <span class="au-mark"><i class="fa fa-cloud" aria-hidden="true"></i></span>
      <b><?php echo htmlspecialchars($conf['title'], ENT_QUOTES, 'UTF-8'); ?></b>
      <small>登录后可以长期保存你的上传记录</small>
    </div>

    <div class="pub-card au-card">
      <div class="au-head">
        <h1>用户登录 / 注册</h1>
        <p>使用 QQ 邮箱与验证码进入，或从下方快捷登录。</p>
      </div>

      <div id="auth-message" class="au-msg hidden" role="alert" aria-live="polite"></div>
      <p id="email-status" class="au-status" role="status">正在读取邮箱登录与注册状态…</p>
      <noscript><p class="au-msg is-warn">请启用 JavaScript 后使用登录和注册功能。</p></noscript>

      <div id="email-auth" class="hidden">
        <div class="au-tabs" role="group" aria-label="邮箱登录与注册">
          <div id="email-login-entry" class="hidden" role="group">
            <button type="button" id="email-login-tab" class="au-tab is-on">邮箱登录</button>
          </div>
          <div id="email-register-entry" class="hidden" role="group">
            <button type="button" id="email-register-tab" class="au-tab">邮箱注册</button>
          </div>
        </div>
        <form id="email-form" novalidate>
          <fieldset id="email-fields">
            <div class="au-field">
              <label for="auth-email">QQ 邮箱</label>
              <input type="email" id="auth-email" class="form-control" placeholder="请输入@qq.com邮箱" autocomplete="email" maxlength="150" required>
            </div>
            <div class="au-field register-only hidden">
              <label for="auth-nickname">昵称</label>
              <input type="text" id="auth-nickname" class="form-control" autocomplete="nickname" maxlength="255">
            </div>
            <div class="au-field register-only hidden">
              <label for="auth-code">邮箱验证码</label>
              <div class="au-input-row">
                <input type="text" id="auth-code" class="form-control" placeholder="6位数字" inputmode="numeric" autocomplete="one-time-code" maxlength="6">
                <button type="button" id="send-email-code" class="btn btn-ghost">发送验证码</button>
              </div>
            </div>
            <div class="au-field">
              <label for="auth-password">密码</label>
              <input type="password" id="auth-password" class="form-control" autocomplete="current-password" required aria-describedby="password-help">
              <span id="password-help" class="au-help">8–72 个 UTF-8 字节，中文等字符占多个字节，首尾空格会保留。</span>
            </div>
            <button type="submit" id="email-submit" class="btn btn-primary au-submit">登录</button>
            <p class="au-aside"><a href="./account.php?reset=1">忘记密码？</a></p>
          </fieldset>
        </form>
      </div>

      <?php if($conf['login_qq'] || $conf['login_wx']){?>
      <div class="au-oauth">
        <div class="au-divide"><span>快捷登录</span></div>
        <p id="loginform" class="au-oauth-row">
          <?php if($conf['login_qq']){?><a href="javascript:connect('qq')" class="btn au-oauth-btn is-qq" aria-label="QQ快捷登录"><i class="fa fa-qq" aria-hidden="true"></i> QQ 登录</a><?php }?>
          <?php if($conf['login_wx']){?><a href="javascript:connect('wx')" class="btn au-oauth-btn is-wx" aria-label="微信快捷登录"><i class="fa fa-wechat" aria-hidden="true"></i> 微信登录</a><?php }?>
        </p>
        <p class="au-help is-center">新用户快捷登录后会自动注册账号</p>
      </div>
      <?php }?>
    </div>

    <p class="au-foot"><a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 返回文件列表</a></p>
  </div>
</div>
<?php include SYSTEM_ROOT.'footer.php';?>
<script src="<?php echo $cdnpublic?>layer/3.1.1/layer.js"></script>
<script>
(function($){
    'use strict';
    var registrationEnabled = false;
    var loginEnabled = false;
    var hasOauth = <?php echo ($conf['login_qq'] || $conf['login_wx']) ? 'true' : 'false'; ?>;
    var mode = 'login';
    var busy = false;
    var cooldownUntil = 0;
    var countdownTimer = null;

    function message(text, success){
        $('#auth-message').removeClass('hidden is-ok is-bad')
            .addClass(success ? 'is-ok' : 'is-bad').text(text);
    }
    function responseMessage(data, fallback){
        return data && typeof data.msg === 'string' ? data.msg : fallback;
    }
    function refreshControls(){
        var remaining = Math.max(0, Math.ceil((cooldownUntil - Date.now()) / 1000));
        $('#email-fields').prop('disabled', busy);
        $('#email-login-tab, #email-register-tab').prop('disabled', busy);
        $('#send-email-code').prop('disabled', busy || !registrationEnabled || remaining > 0)
            .text(remaining > 0 ? remaining + '秒后重发' : '发送验证码');
        $('#email-submit').text(busy ? '处理中…' : (mode === 'register' ? '注册并登录' : '登录'));
        $('.au-oauth-btn').attr('aria-disabled', busy ? 'true' : 'false').toggleClass('disabled', busy);
        if (!remaining && countdownTimer !== null){
            clearInterval(countdownTimer);
            countdownTimer = null;
        }
    }
    function setMode(next){
        if (next === 'register' ? !registrationEnabled : !loginEnabled) return;
        mode = next;
        $('.register-only').toggleClass('hidden', mode !== 'register');
        $('#auth-nickname, #auth-code').prop('required', mode === 'register');
        $('#auth-password').attr('autocomplete', mode === 'register' ? 'new-password' : 'current-password');
        $('#email-login-tab').toggleClass('is-on', mode === 'login').attr('aria-pressed', mode === 'login' ? 'true' : 'false');
        $('#email-register-tab').toggleClass('is-on', mode === 'register').attr('aria-pressed', mode === 'register' ? 'true' : 'false');
        $('#auth-message').addClass('hidden');
        refreshControls();
    }
    function validEmail(email){
        return email.length <= 150 && /^[^\s@]+@qq\.com$/i.test(email);
    }
    function utf8Length(value){
        try {
            return encodeURIComponent(value).replace(/%[0-9A-F]{2}/gi, 'x').length;
        } catch (e) {
            return -1;
        }
    }
    function post(action, data){
        busy = true;
        refreshControls();
        $('#auth-message').addClass('hidden');
        var navigating = false;
        $.ajax({
            type: 'POST',
            url: 'email_auth.php?action=' + action,
            data: data,
            dataType: 'json',
            timeout: 60000
        }).done(function(result){
            if (!result || result.code !== 0){
                message(responseMessage(result, '操作失败，请稍后重试'));
                return;
            }
            if (action === 'send_code'){
                cooldownUntil = Date.now() + 60000;
                countdownTimer = setInterval(refreshControls, 1000);
                message(responseMessage(result, '验证码已发送，请查收邮箱'), true);
            } else {
                navigating = true;
                window.location.replace('./');
            }
        }).fail(function(){
            message('请求失败或超时，请稍后重试；若刚发送验证码，请先查看邮箱。');
        }).always(function(){
            if (!navigating) busy = false;
            refreshControls();
        });
    }
    $('#email-login-tab').on('click', function(){ if (!busy) setMode('login'); });
    $('#email-register-tab').on('click', function(){ if (!busy) setMode('register'); });
    $('#send-email-code').on('click', function(){
        if (busy || !registrationEnabled || Date.now() < cooldownUntil) return;
        var email = $.trim($('#auth-email').val());
        if (!validEmail(email)) return message('请输入有效的@qq.com邮箱地址');
        post('send_code', {email: email});
    });
    $('#email-form').on('submit', function(event){
        event.preventDefault();
        if (busy || (mode === 'register' ? !registrationEnabled : !loginEnabled)) return;
        var email = $.trim($('#auth-email').val());
        var password = $('#auth-password').val();
        if (!validEmail(email)) return message('请输入有效的@qq.com邮箱地址');
        var passwordBytes = utf8Length(password);
        if (passwordBytes < 8 || passwordBytes > 72) return message('密码长度须为8至72个UTF-8字节');
        var data = {email: email, password: password};
        if (mode === 'register'){
            data.nickname = $.trim($('#auth-nickname').val());
            data.verify_code = $.trim($('#auth-code').val());
            if (!data.nickname) return message('请输入昵称');
            if (!/^\d{6}$/.test(data.verify_code)) return message('请输入6位数字验证码');
        }
        post(mode, data);
    });
    $.ajax({
        type: 'GET',
        url: 'email_auth.php?action=status',
        dataType: 'json',
        cache: false,
        timeout: 15000
    }).done(function(data){
        if (!data || data.code !== 0 || typeof data.registration_enabled !== 'boolean' || typeof data.email_login_enabled !== 'boolean'){
            $('#email-status').text('无法读取邮箱登录与注册状态，请稍后刷新重试。');
            return;
        }
        registrationEnabled = data.registration_enabled;
        loginEnabled = data.email_login_enabled;
        if (!registrationEnabled && !loginEnabled){
            $('#email-status').text(hasOauth ? '邮箱注册和邮箱登录均已关闭，请使用下方快捷登录。' : '当前所有登录和注册方式均已关闭，请联系管理员。');
            return;
        }
        $('#email-status').addClass('hidden');
        $('#email-auth').removeClass('hidden');
        $('#email-login-entry').toggleClass('hidden', !loginEnabled);
        $('#email-register-entry').toggleClass('hidden', !registrationEnabled);
        setMode(loginEnabled ? 'login' : 'register');
    }).fail(function(){
        $('#email-status').text('无法读取邮箱登录与注册状态，请稍后刷新重试。');
    });
    window.connect = function(type){
        if (busy) return;
        busy = true;
        refreshControls();
        var navigating = false;
        var ii = layer.load(2, {shade:[0.1,'#fff']});
        $.ajax({
            type: 'POST',
            url: 'login.php?act=connect',
            data: {type: type},
            dataType: 'json',
            timeout: 30000
        }).done(function(data){
            if (data && data.code == 0 && typeof data.url === 'string'){
                navigating = true;
                window.location.href = data.url;
            } else {
                message(responseMessage(data, '快捷登录失败，请稍后重试'));
            }
        }).fail(function(){
            message('快捷登录请求失败，请稍后重试');
        }).always(function(){
            layer.close(ii);
            if (!navigating) busy = false;
            refreshControls();
        });
    };
})(jQuery);
</script>
</body>
</html>