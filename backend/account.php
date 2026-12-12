<?php
include __DIR__.'/includes/common.php';
$reset = isset($_GET['reset']);
if (!$reset && empty($islogin2)) { header('Location: ./login.php'); exit; }
$title = $reset ? '找回密码' : '账号管理';
$publicUI = true;
include SYSTEM_ROOT.'header.php';
?>
<div class="container pub-home ac-page">
  <nav class="fv-crumb" aria-label="位置">
    <a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 文件列表</a>
    <span aria-hidden="true">/</span>
    <b><?php echo $title; ?></b>
  </nav>

  <div class="ac-layout">
    <section class="pub-card ac-main">
      <div class="ac-head">
        <span class="ac-mark"><i class="fa <?php echo $reset ? 'fa-key' : 'fa-user-circle-o'; ?>" aria-hidden="true"></i></span>
        <span class="ac-title">
          <b><?php echo $title; ?></b>
          <small><?php echo $reset ? '验证绑定邮箱后设置新密码' : '维护密码、绑定邮箱与账号状态'; ?></small>
        </span>
      </div>

      <div class="ac-body">
        <p id="account-message" class="ac-msg" role="status">正在读取账号信息…</p>

        <?php if (!$reset) { ?>
        <div id="account-menu" class="hidden">
          <div class="ac-identity">
            <i class="fa fa-envelope-o" aria-hidden="true"></i>
            <span id="account-email"></span>
          </div>
          <div class="ac-menu">
            <button class="ac-menu-item" data-mode="change" type="button">
              <i class="fa fa-lock" aria-hidden="true"></i>
              <span><b>修改密码</b><small>需要当前密码</small></span>
              <i class="fa fa-angle-right ac-menu-go" aria-hidden="true"></i>
            </button>
            <button class="ac-menu-item" data-mode="rebind" type="button">
              <i class="fa fa-exchange" aria-hidden="true"></i>
              <span><b>换绑邮箱</b><small>验证原邮箱与新邮箱</small></span>
              <i class="fa fa-angle-right ac-menu-go" aria-hidden="true"></i>
            </button>
            <button class="ac-menu-item is-danger" data-mode="delete" type="button">
              <i class="fa fa-trash-o" aria-hidden="true"></i>
              <span><b>注销账号</b><small>停用账号并退出全部设备</small></span>
              <i class="fa fa-angle-right ac-menu-go" aria-hidden="true"></i>
            </button>
          </div>
        </div>
        <?php } ?>

        <form id="account-form" class="hidden" novalidate><fieldset id="account-fields">
          <div class="au-field" id="email-group">
            <label for="account-mail">QQ 邮箱</label>
            <input id="account-mail" type="email" class="form-control" autocomplete="email" maxlength="150">
          </div>
          <div id="old-code-group" class="au-field">
            <label for="old-code">原邮箱验证码</label>
            <div class="au-input-row">
              <input id="old-code" class="form-control" maxlength="6" inputmode="numeric" placeholder="6 位数字">
              <button id="send-old" type="button" class="btn btn-ghost">验证原邮箱</button>
            </div>
          </div>
          <div id="new-code-group" class="au-field">
            <label id="new-code-label" for="new-code">邮箱验证码</label>
            <div class="au-input-row">
              <input id="new-code" class="form-control" maxlength="6" inputmode="numeric" placeholder="6 位数字">
              <button id="send-new" type="button" class="btn btn-ghost">发送验证码</button>
            </div>
          </div>
          <div id="old-password-group" class="au-field">
            <label id="old-password-label" for="old-password">原密码</label>
            <input id="old-password" type="password" class="form-control" autocomplete="current-password">
          </div>
          <div id="new-password-group" class="au-field">
            <label for="new-password">新密码</label>
            <input id="new-password" type="password" class="form-control" autocomplete="new-password">
            <span class="au-help">8 至 72 个 UTF-8 字节；保留首尾空格。完成后所有设备需重新登录。</span>
          </div>
          <p id="delete-notice" class="au-msg is-warn hidden">注销会停用账号、撤销所有设备登录并解绑邮箱。已上传的文件会保留，这不是文件清除操作。</p>
          <button id="account-submit" class="btn btn-primary au-submit" type="submit">确认</button>
        </fieldset></form>

        <p class="ac-back"><a href="./login.php"><i class="fa fa-angle-left" aria-hidden="true"></i> 返回登录</a></p>
      </div>
    </section>
  </div>
</div>
<?php include SYSTEM_ROOT.'footer.php'; ?>
<script>
(function($){
'use strict';
var reset=<?php echo $reset?'true':'false'; ?>,mode=reset?'reset':'change',busy=false,ready=reset,bound='',until={old:0,new:0};
function message(s){$('#account-message').text(s).removeClass('hidden is-warn');if(mode==='delete')$('#account-message').addClass('is-warn');}
function mail(){return $.trim($('#account-mail').val());}
function validMail(){return /^[^\s@]+@qq\.com$/i.test(mail())&&mail().length<=150;}
function code(id){return /^\d{6}$/.test($.trim($(id).val()));}
function validPassword(s){try{var n=encodeURIComponent(s).replace(/%[0-9A-F]{2}/gi,'x').length;return s.indexOf('\0')<0&&n>=8&&n<=72;}catch(e){return false;}}
function controls(){
 $('#account-fields').prop('disabled',busy||!ready);$('#account-menu button').prop('disabled',busy);
 ['old','new'].forEach(function(k){var n=Math.max(0,Math.ceil((until[k]-Date.now())/1000));$('#send-'+k).prop('disabled',busy||!ready||n>0).text(n>0?n+'秒后重发':k==='old'?'验证原邮箱':'发送验证码');});
}
setInterval(controls,1000);
function render(){
 $('#account-form').toggleClass('hidden',!ready);$('#email-group').toggle(mode==='reset'||mode==='rebind');
 $('#old-code-group').toggle(mode==='rebind');$('#new-code-group').toggle(mode==='reset'||mode==='rebind');
 $('#old-password-group').toggle(mode==='change'||mode==='delete');$('#new-password-group').toggle(mode!=='delete');
 $('#old-password-label').text(mode==='delete'?'邮箱登录密码':'原密码');$('#new-code-label').text(mode==='rebind'?'新邮箱验证码':'邮箱验证码');
 $('#delete-notice').toggleClass('hidden',mode!=='delete');
 $('#account-submit').text({reset:'重置密码',change:'修改密码',rebind:'确认换绑',delete:'注销账号'}[mode])
   .toggleClass('btn-danger',mode==='delete').toggleClass('btn-primary',mode!=='delete');
 $('#account-form input[type=password],#old-code,#new-code').val('');controls();
}
function post(action,data,done){busy=true;controls();$.ajax({url:'email_auth.php?action='+action,type:'POST',data:data,dataType:'json',timeout:60000})
.done(function(r){if(!r||r.code!==0){message(r&&r.msg?r.msg:'操作失败');return;}done(r);})
.fail(function(x){message(x.responseJSON&&x.responseJSON.msg?x.responseJSON.msg:'请求失败，请稍后重试');})
.always(function(){busy=false;controls();});}
$('#account-menu').on('click','button',function(){if(busy)return;mode=$(this).data('mode');render();message('完成验证后确认操作。');});
$('#send-old').on('click',function(){if(busy||Date.now()<until.old)return;post('send_rebind_old_code',{},function(r){until.old=Date.now()+60000;message(r.msg||'验证码请求已处理');});});
$('#send-new').on('click',function(){if(busy||Date.now()<until.new)return;if(!validMail())return message('请输入有效的@qq.com邮箱');if(mode==='rebind'&&!code('#old-code'))return message('请先填写原邮箱6位验证码');post(mode==='reset'?'send_reset_code':'send_rebind_new_code',{email:mail(),old_code:$.trim($('#old-code').val())},function(r){until.new=Date.now()+60000;message(r.msg||'验证码请求已处理');});});
$('#account-form').on('submit',function(e){e.preventDefault();if(busy||!ready)return;var data={},action;
 if(mode==='reset'||mode==='rebind'){if(!validMail()||!code('#new-code'))return message('请填写有效邮箱及6位验证码');data.email=mail();data.verify_code=$.trim($('#new-code').val());}
 if(mode!=='delete'){data.password=$('#new-password').val();if(!validPassword(data.password))return message('新密码须为8至72个UTF-8字节且不含无效字符');}
 if(mode==='change'){data.old_password=$('#old-password').val();if(!data.old_password)return message('请输入原密码');}
 if(mode==='rebind'){if(!code('#old-code'))return message('请输入原邮箱6位验证码');data.old_code=$.trim($('#old-code').val());}
 if(mode==='delete'){data.password=$('#old-password').val();if(!data.password)return message('请输入邮箱登录密码');if(!window.confirm('确认注销账号？账号将停用、所有设备退出、邮箱解绑；上传文件保留。'))return;data.confirm='注销账号';}
 action={reset:'reset_password',change:'change_password',rebind:'rebind_email',delete:'delete_account'}[mode];
 post(action,data,function(r){ready=false;$('#account-form input').val('');message(r.msg||'操作成功，请重新登录');$('#account-menu').addClass('hidden');$('#account-fields').prop('disabled',true);});
});
if(reset){message('验证邮箱后设置新密码。');render();}else{
 $.ajax({url:'email_auth.php?action=profile',dataType:'json',cache:false}).done(function(r){if(!r||r.code!==0)return message('登录已失效，请重新登录');bound=r.bound_email||'';$('#account-email').text(bound?'绑定邮箱：'+bound:'当前账号尚未绑定邮箱');if(!bound){message('请先绑定QQ邮箱，再使用账号维护功能。');return;}ready=true;$('#account-menu').removeClass('hidden');message('选择需要的账号操作。');render();}).fail(function(){message('无法获取账号资料，请刷新重试');});
}
})(jQuery);
</script>
</body></html>