<?php
include __DIR__.'/includes/common.php';
require_once __DIR__.'/includes/email_settings.php';

if ($islogin2 != 1) {
    header('Location: ./login.php');
    exit;
}
if (($userrow['type'] ?? '') !== 'qq') {
    sysmsg('仅已登录的QQ账号可以绑定邮箱');
    exit;
}
$emailSettings = emailSettingsLoad($conf);
$bindingConfigured = !empty($conf['userlogin']) && $emailSettings['registration_enabled'] && emailSettingsReady($emailSettings);
$title = '绑定QQ邮箱 - '.$conf['title'];
$publicUI = true;
include SYSTEM_ROOT.'header.php';
?>
<div class="container pub-home au-page">
  <div class="au-shell">
    <div class="au-brand">
      <span class="au-mark"><i class="fa fa-envelope-o" aria-hidden="true"></i></span>
      <b>绑定 QQ 邮箱</b>
      <small>绑定后可以用邮箱登录，密码也能自行重置</small>
    </div>

    <div class="pub-card au-card">
      <div class="au-head">
        <h1>绑定 QQ 邮箱</h1>
        <p>为当前 QQ 账号绑定邮箱并设置登录密码。绑定后不支持更换邮箱。</p>
      </div>

      <div id="bind-message" class="au-msg hidden" role="alert" aria-live="polite"></div>
      <p id="bind-status" class="au-status" role="status">正在读取邮箱绑定状态…</p>
      <div id="bound-info" class="au-msg is-ok hidden">已绑定邮箱：<strong id="bound-email"></strong>，暂不支持更换。</div>
      <noscript><p class="au-msg is-warn">请启用 JavaScript 后使用邮箱绑定功能。</p></noscript>

      <form id="bind-form" novalidate>
        <fieldset id="bind-fields" disabled>
          <div class="au-field">
            <label for="bind-email">QQ 邮箱</label>
            <input id="bind-email" type="email" class="form-control" placeholder="请输入@qq.com邮箱" autocomplete="email" maxlength="150" required>
          </div>
          <div class="au-field">
            <label for="bind-code">邮箱验证码</label>
            <div class="au-input-row">
              <input id="bind-code" type="text" class="form-control" placeholder="6 位数字" inputmode="numeric" autocomplete="one-time-code" maxlength="6" required>
              <button id="bind-send-code" type="button" class="btn btn-ghost">发送验证码</button>
            </div>
          </div>
          <div class="au-field">
            <label for="bind-password">邮箱登录密码</label>
            <input id="bind-password" type="password" class="form-control" autocomplete="new-password" required aria-describedby="bind-password-help">
            <span id="bind-password-help" class="au-help">8–72 个 UTF-8 字节，中文等字符占多个字节，首尾空格会保留。</span>
          </div>
          <button id="bind-submit" type="submit" class="btn btn-primary au-submit">绑定邮箱</button>
        </fieldset>
      </form>
    </div>

    <p class="au-foot"><a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 返回文件列表</a></p>
  </div>
</div>
<?php include SYSTEM_ROOT.'footer.php'; ?>
<script>
(function($){
    'use strict';
    var configured = <?php echo $bindingConfigured ? 'true' : 'false'; ?>;
    var canBind = false;
    var boundEmail = '';
    var busy = false;
    var cooldownUntil = 0;
    var timer = null;
    function message(text, success){
        $('#bind-message').removeClass('hidden is-bad is-ok')
            .addClass(success ? 'is-ok' : 'is-bad').text(text);
    }
    function responseMessage(data, fallback){
        return data && typeof data.msg === 'string' ? data.msg : fallback;
    }
    function controls(){
        var remaining = Math.max(0, Math.ceil((cooldownUntil - Date.now()) / 1000));
        $('#bind-fields').prop('disabled', busy || !canBind || !!boundEmail);
        $('#bind-send-code').prop('disabled', busy || !canBind || !!boundEmail || remaining > 0)
            .text(remaining > 0 ? remaining + '秒后重发' : '发送验证码');
        $('#bind-submit').text(busy ? '处理中…' : '绑定邮箱');
        if (!remaining && timer !== null){
            clearInterval(timer);
            timer = null;
        }
    }
    function showBound(email){
        boundEmail = email;
        canBind = false;
        $('#bound-email').text(email);
        $('#bound-info').removeClass('hidden');
        $('#bind-status').addClass('hidden');
        $('#bind-password, #bind-code').val('');
        controls();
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
        controls();
        $('#bind-message').addClass('hidden');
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
            if (action === 'send_bind_code'){
                cooldownUntil = Date.now() + 60000;
                timer = setInterval(controls, 1000);
                message(responseMessage(result, '验证码已发送，请查收邮箱'), true);
            } else {
                showBound(data.email);
                message(responseMessage(result, '邮箱绑定成功'), true);
            }
        }).fail(function(xhr){
            message(responseMessage(xhr.responseJSON, '请求失败或超时，请稍后刷新核对绑定状态；若刚发送验证码，请先查看邮箱。'));
        }).always(function(){
            busy = false;
            controls();
        });
    }
    $('#bind-send-code').on('click', function(){
        if (busy || !canBind || boundEmail || Date.now() < cooldownUntil) return;
        var email = $.trim($('#bind-email').val());
        if (!validEmail(email)) return message('请输入有效的@qq.com邮箱地址');
        post('send_bind_code', {email: email});
    });
    $('#bind-form').on('submit', function(event){
        event.preventDefault();
        if (busy || !canBind || boundEmail) return;
        var email = $.trim($('#bind-email').val());
        var code = $.trim($('#bind-code').val());
        var password = $('#bind-password').val();
        if (!validEmail(email)) return message('请输入有效的@qq.com邮箱地址');
        if (!/^\d{6}$/.test(code)) return message('请输入6位数字验证码');
        var bytes = utf8Length(password);
        if (bytes < 8 || bytes > 72) return message('密码长度须为8至72个UTF-8字节');
        post('bind', {email: email, verify_code: code, password: password});
    });
    $.ajax({
        type: 'GET',
        url: 'email_auth.php?action=profile',
        dataType: 'json',
        cache: false,
        timeout: 15000
    }).done(function(data){
        if (!data || data.code !== 0){
            $('#bind-status').text(responseMessage(data, '无法读取邮箱绑定状态，请稍后刷新重试。'));
            return;
        }
        if (typeof data.can_bind_email !== 'boolean' || typeof data.bound_email !== 'string'){
            $('#bind-status').text('邮箱绑定状态格式无效，请稍后刷新重试。');
            return;
        }
        if (data.bound_email){
            showBound(data.bound_email);
            return;
        }
        canBind = configured && data.can_bind_email;
        if (canBind){
            $('#bind-status').addClass('hidden');
        } else {
            $('#bind-status').text(configured ? '当前账号无法绑定邮箱，请刷新页面或重新登录QQ账号。' : '邮箱绑定暂不可用，请联系管理员开启邮箱注册并完善邮箱配置。');
        }
        controls();
    }).fail(function(xhr){
        $('#bind-status').text(responseMessage(xhr.responseJSON, '无法读取邮箱绑定状态，请稍后刷新重试。'));
    });
})(jQuery);
</script>
</body>
</html>
