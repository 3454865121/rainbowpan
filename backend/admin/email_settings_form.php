<?php
if (!defined('IN_ADMIN') || $islogin != 1) exit;
require_once SYSTEM_ROOT.'email_settings.php';
$emailConfig = emailSettingsLoad($conf);
if (empty($_SESSION['email_settings_csrf'])) $_SESSION['email_settings_csrf'] = bin2hex(random_bytes(32));
function emailSettingEscape($value) { return htmlspecialchars((string)$value, ENT_QUOTES, 'UTF-8'); }
?>
<div class="panel panel-primary">
<div class="panel-heading"><h3 class="panel-title">邮箱注册设置</h3></div>
<div class="panel-body">
<p class="text-muted">开启并配置发信服务后，网站和App才可发送验证码、注册QQ邮箱账号。关闭注册不影响已有邮箱账号登录；网站的“用户登录”总开关仍须开启。</p>
<form id="email-settings-form" class="form-horizontal" method="post" onsubmit="return saveEmailSettings(this)">
<input type="hidden" name="csrf_token" value="<?php echo emailSettingEscape($_SESSION['email_settings_csrf']); ?>">
<div class="form-group"><label class="col-sm-3 control-label">邮箱注册开关</label><div class="col-sm-9"><select name="registration_enabled" class="form-control"><option value="0">关闭</option><option value="1" <?php if($emailConfig['registration_enabled']) echo 'selected'; ?>>开启</option></select></div></div>
<?php foreach (['smtp_host'=>'SMTP服务器', 'smtp_port'=>'SMTP端口', 'smtp_username'=>'SMTP账号', 'from_email'=>'发件邮箱', 'from_name'=>'发件人名称'] as $key=>$label) { ?>
<div class="form-group"><label class="col-sm-3 control-label"><?php echo $label; ?></label><div class="col-sm-9"><input class="form-control" type="<?php echo $key==='smtp_port'?'number':(in_array($key,['smtp_username','from_email'])?'email':'text'); ?>" name="<?php echo $key; ?>" value="<?php echo emailSettingEscape($emailConfig[$key]); ?>" maxlength="255"></div></div>
<?php } ?>
<div class="form-group"><label class="col-sm-3 control-label">加密方式</label><div class="col-sm-9"><select name="smtp_encryption" class="form-control"><option value="ssl">SSL（通常465端口）</option><option value="tls" <?php if($emailConfig['smtp_encryption']==='tls') echo 'selected'; ?>>STARTTLS（通常587端口）</option></select></div></div>
<div class="form-group"><label class="col-sm-3 control-label">SMTP授权码</label><div class="col-sm-9"><input type="password" name="smtp_password" class="form-control" value="" autocomplete="new-password" maxlength="1024" placeholder="<?php echo $emailConfig['smtp_password']!==''?'已保存，留空保持不变':'填写邮箱SMTP授权码'; ?>"><span class="help-block">QQ邮箱填写SMTP授权码，不是登录密码；SMTP账号须与发件邮箱一致。授权码保存后不回显。</span><label><input type="checkbox" name="clear_password" value="1"> 清除已保存授权码（须先关闭注册）</label></div></div>
<div class="form-group"><div class="col-sm-offset-3 col-sm-9"><button type="submit" class="btn btn-primary form-control">保存邮箱设置</button></div></div>
<p id="email-settings-message" role="status"></p>
</form></div></div>
<script>
function saveEmailSettings(form){
 var button=$(form).find('button[type=submit]');button.prop('disabled',true);
 $.ajax({url:'ajax.php?act=emailSettings',type:'POST',data:$(form).serialize(),dataType:'json'})
 .done(function(data){$('#email-settings-message').text(data.msg||'保存失败');if(data.code===0){$(form).find('[name=smtp_password]').val('').attr('placeholder','已保存，留空保持不变');$(form).find('[name=clear_password]').prop('checked',false);}})
 .fail(function(){$('#email-settings-message').text('保存失败，请检查网络或重新登录后台');})
 .always(function(){button.prop('disabled',false);});return false;
}
</script>
