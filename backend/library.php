<?php
include __DIR__.'/includes/common.php';
if(empty($islogin2)){header('Location: ./login.php');exit;}
$title='回收站';
$publicUI = true;
include SYSTEM_ROOT.'header.php';
?>
<div class="container pub-home rp-page">
  <nav class="fv-crumb" aria-label="位置">
    <a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 文件列表</a>
    <span aria-hidden="true">/</span>
    <b>回收站</b>
  </nav>

  <div class="rp-layout">
    <section class="pub-card rp-main">
      <div class="rp-head">
        <span class="pub-icon is-archive"><i class="fa fa-trash-o" aria-hidden="true"></i></span>
        <span class="rp-title">
          <b>回收站</b>
          <small>删除后 30 天内可恢复，永久移除后不能恢复</small>
        </span>
      </div>

      <p id="message" class="rp-msg" role="status"></p>
      <div id="files" class="rp-list"></div>

      <div class="rp-actions">
        <button id="restore" class="btn btn-primary" type="button"><i class="fa fa-undo" aria-hidden="true"></i> 还原所选</button>
        <button id="purge" class="btn btn-danger" type="button"><i class="fa fa-times" aria-hidden="true"></i> 永久移除</button>
      </div>

      <div class="rp-foot">
        <button id="prev" class="btn btn-ghost" type="button">上一页</button>
        <span id="page" class="rp-pageno">第 1 页</span>
        <button id="next" class="btn btn-ghost" type="button">下一页</button>
        <button id="refresh" class="btn btn-ghost" type="button"><i class="fa fa-refresh" aria-hidden="true"></i> 刷新</button>
      </div>
    </section>

    <aside class="fv-side">
      <section class="pub-card fv-note">
        <div class="fv-side-head"><i class="fa fa-info-circle" aria-hidden="true"></i> 说明</div>
        <ul class="up-tips">
          <li>删除的文件会先进入回收站，保留 30 天。</li>
          <li>还原后会回到原来的文件夹。</li>
          <li>永久移除会同时清理物理存储，无法恢复。</li>
        </ul>
      </section>

      <section class="pub-card rp-share">
        <div class="fv-side-head"><i class="fa fa-share-alt" aria-hidden="true"></i> 分享记录</div>
        <div class="fv-side-body is-center">
          <button id="shares" class="btn btn-ghost" type="button"><i class="fa fa-list" aria-hidden="true"></i> 查看我的分享</button>
        </div>
        <div id="share-list" class="rp-shares"></div>
      </section>

      <section class="pub-card fv-side-actions">
        <a class="btn btn-ghost" href="./?m=mine"><i class="fa fa-folder-open-o" aria-hidden="true"></i> 我的文件</a>
        <a class="btn btn-ghost" href="./devices.php"><i class="fa fa-desktop" aria-hidden="true"></i> 登录设备</a>
      </section>
    </aside>
  </div>
</div>
<?php include SYSTEM_ROOT.'footer.php'; ?>
<script>(function($){'use strict';var page=1,busy=false;function message(s){$('#message').text(s||'').toggleClass('is-hidden',!s);}function api(action,data,done,get){if(busy)return;busy=true;$.ajax({url:'library_api.php?act='+action,type:get?'GET':'POST',data:get?data:JSON.stringify(data),contentType:get?'application/x-www-form-urlencoded':'application/json',dataType:'json'}).done(function(r){if(r.code!==0)return message(r.msg||'操作失败');done(r);}).fail(function(x){message(x.responseJSON&&x.responseJSON.msg?x.responseJSON.msg:'请求失败');}).always(function(){busy=false;});}function load(){api('list',{trash:1,all_folders:1,page:page},function(r){var box=$('#files').empty();(r.files||[]).forEach(function(f){var row=$('<label>').addClass('rp-item');row.append($('<input>',{type:'checkbox',value:f.id}));row.append($('<span>').addClass('rp-item-icon').html('<i class="fa fa-file-o"></i>'));var meta=$('<span>').addClass('rp-item-body');meta.append($('<b>').text($('<span>').html(f.name).text()));meta.append($('<small>').text('剩余 '+f.remaining_days+' 天可恢复'));row.append(meta);box.append(row);});$('#page').text('第 '+page+' 页');message(r.files&&r.files.length?'':'回收站是空的');},true);}function batch(action){var ids=$('#files input:checked').map(function(){return Number(this.value);}).get();if(!ids.length)return message('请先选择文件');if(!confirm(action==='restore'?'还原选中文件到原目录？':'永久移除所选文件？此操作不可恢复。'))return;api(action,{ids:ids},function(){setTimeout(load,0);});}$('#restore').on('click',function(){batch('restore');});$('#purge').on('click',function(){batch('purge');});$('#prev').on('click',function(){if(page>1){page--;load();}});$('#next').on('click',function(){page++;load();});$('#refresh').on('click',load);$('#shares').on('click',function(){api('shares_list',{},function(r){var box=$('#share-list').empty();(r.shares||[]).forEach(function(s){var on=s.revoked?'已撤销':s.expired?'已过期':'有效';var row=$('<div>').addClass('rp-share-item');row.append($('<b>').text(s.name));row.append($('<small>').text(on));if(!s.revoked&&!s.expired)row.append($('<button>').addClass('btn btn-ghost').text('撤销').on('click',function(){if(confirm('撤销此分享链接？'))api('shares_revoke',{token:s.token_id},function(){message('已撤销');$('#shares').click();});}));box.append(row);});},true);});load();})(jQuery);</script></body></html>