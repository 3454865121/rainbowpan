<?php
include __DIR__.'/includes/common.php';
if(empty($islogin2)){header('Location: ./login.php');exit;}
$title='登录设备';
$publicUI = true;
include SYSTEM_ROOT.'header.php';
?>
<div class="container pub-home rp-page">
  <nav class="fv-crumb" aria-label="位置">
    <a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 文件列表</a>
    <span aria-hidden="true">/</span>
    <b>登录设备</b>
  </nav>

  <div class="rp-layout">
    <section class="pub-card rp-main">
      <div class="rp-head">
        <span class="pub-icon is-code"><i class="fa fa-desktop" aria-hidden="true"></i></span>
        <span class="rp-title">
          <b>登录设备</b>
          <small>这里列出最近登录过你账号的设备，可逐个退出</small>
        </span>
      </div>

      <p id="device-message" class="rp-msg" role="status"></p>
      <div id="devices" class="rp-list"></div>

      <div class="rp-actions">
        <button id="others" class="btn btn-ghost" type="button"><i class="fa fa-sign-out" aria-hidden="true"></i> 退出其他设备</button>
        <button id="all-devices" class="btn btn-danger" type="button"><i class="fa fa-power-off" aria-hidden="true"></i> 全部设备退出</button>
      </div>
    </section>

    <aside class="fv-side">
      <section class="pub-card fv-note">
        <div class="fv-side-head"><i class="fa fa-info-circle" aria-hidden="true"></i> 说明</div>
        <ul class="up-tips">
          <li>退出设备会立即撤销该设备的登录状态。</li>
          <li>「全部设备退出」也会撤销旧版会话。</li>
          <li>修改密码后所有设备都需要重新登录。</li>
        </ul>
      </section>

      <section class="pub-card fv-side-actions">
        <a class="btn btn-ghost" href="./account.php"><i class="fa fa-user-circle-o" aria-hidden="true"></i> 账号管理</a>
        <a class="btn btn-ghost" href="./library.php"><i class="fa fa-trash-o" aria-hidden="true"></i> 回收站</a>
      </section>
    </aside>
  </div>
</div>
<?php include SYSTEM_ROOT.'footer.php'; ?>
<script>(function($){'use strict';var busy=false;function message(s){$('#device-message').text(s||'').toggleClass('is-hidden',!s);}function post(action,data){if(busy)return;busy=true;$.ajax({url:'email_auth.php?action='+action,type:'POST',data:data,dataType:'json'}).done(function(r){message(r.msg||'操作完成');if(r.code===0){if(r.logout)location.replace('./login.php');else setTimeout(load,0);}}).fail(function(x){message(x.responseJSON&&x.responseJSON.msg?x.responseJSON.msg:'请求失败');}).always(function(){busy=false;});}function load(){$.getJSON('email_auth.php?action=devices',function(r){if(r.code!==0)return message(r.msg||'读取失败');message(r.legacy_sessions_note||'');var box=$('#devices').empty();(r.devices||[]).forEach(function(d){var row=$('<div>').addClass('rp-item is-static');row.append($('<span>').addClass('rp-item-icon').html('<i class="fa fa-'+(d.current?'desktop':'mobile')+'"></i>'));var meta=$('<span>').addClass('rp-item-body');meta.append($('<b>').text(d.current?'当前设备':d.user_agent));meta.append($('<small>').text(d.ip+' · 最近访问 '+new Date(d.last_seen*1000).toLocaleString()));row.append(meta);if(!d.current)row.append($('<button>').addClass('btn btn-ghost rp-item-act').text('退出').on('click',function(){if(confirm('确认退出此设备？'))post('revoke_device',{device_id:d.id});}));box.append(row);});});}$('#others').on('click',function(){if(confirm('退出其他已登记设备？旧版会话需通过全部退出撤销。'))post('revoke_other_devices',{});});$('#all-devices').on('click',function(){if(confirm('退出所有设备，包括当前设备和旧版会话？'))post('revoke_all_devices',{});});load();})(jQuery);</script></body></html>