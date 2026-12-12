<?php
include("./includes/common.php");

$title = '上传文件 - '.$conf['title'];
$publicUI = true;
include SYSTEM_ROOT.'header.php';

$csrf_token = md5(mt_rand(0,999).time());
$_SESSION['csrf_token'] = $csrf_token;
$needLogin = ($conf['forcelogin']==1 && !$islogin2);
/* The upload result flow lives in uploadnew.js; keep the PHP side user-agnostic. */
?>
<div class="container pub-home up-page" id="app">
  <nav class="fv-crumb" aria-label="位置">
    <a href="./"><i class="fa fa-angle-left" aria-hidden="true"></i> 文件列表</a>
    <span aria-hidden="true">/</span>
    <b>上传文件</b>
  </nav>

  <div class="fv-layout up-layout">
    <section class="pub-card up-main">
      <div class="up-drop" id="fileInput" :class="{'is-drag': background==='#ccc'}" tabindex="0" role="button" aria-label="上传区域">
        <input type="hidden" id="csrf_token" name="csrf_token" value="<?php echo $csrf_token?>">
        <input type="file" id="file" name="myfile" @change="selectFile" style="display:none"/>

        <!-- Idle -->
        <div class="up-idle" v-if="showtype==0">
          <span class="up-mark"><i class="fa fa-cloud-upload" aria-hidden="true"></i></span>
          <b id="uploadTitle">{{uploadTitle}}</b>
          <small>支持任意格式，单个文件最大 <?php echo $conf['upload_size']>0 ? (int)$conf['upload_size'].' MB' : '不限'; ?></small>
          <div class="up-choose">
          <?php if($needLogin){ ?>
            <a class="btn btn-primary" href="./login.php"><i class="fa fa-sign-in" aria-hidden="true"></i> 请先登录</a>
            <script>var forbid = true;</script>
          <?php }else{ ?>
            <button class="btn btn-primary" id="uploadFile" type="button" @click="clickUpload"><i class="fa fa-folder-open" aria-hidden="true"></i> 选择文件</button>
          <?php } ?>
          </div>
          <small class="up-paste">也可以直接拖到这里，或按 Ctrl + V 粘贴</small>
        </div>

        <!-- Uploading -->
        <div class="up-progress" v-if="showtype==1">
          <span class="up-mark is-busy"><i class="fa fa-circle-o-notch fa-spin" aria-hidden="true"></i></span>
          <b class="up-filename">{{filename}}</b>
          <div class="up-bar"><span :style="{width: progress + '%'}"></span></div>
          <div class="up-meta">
            <span id="percentage">{{progress}}%</span>
            <span id="uploadspeed">{{uploadspeed}}</span>
          </div>
        </div>

        <!-- Result -->
        <div class="up-result" v-if="showtype==2">
          <span class="up-mark" :class="'is-'+alert.type"><i :class="'fa '+(alert.type==='success'?'fa-check':'fa-exclamation')" aria-hidden="true"></i></span>
          <b>{{alert.msg}}</b>
          <small v-if="alert.type==='success'">文件已上传，可在文件列表或我的文件中找到</small>
          <div class="up-choose">
            <button class="btn btn-primary" type="button" @click="clickUpload"><i class="fa fa-plus" aria-hidden="true"></i> 继续上传</button>
            <a class="btn btn-ghost" href="./?m=mine">我的文件</a>
          </div>
        </div>
      </div>

      <div class="up-options">
        <?php if(!empty($islogin2)){ ?>
        <div class="up-opt">
          <label for="upload-folder">目标文件夹</label>
          <select id="upload-folder" class="form-control" v-model="input.folder"><option value="0">根目录</option></select>
        </div>
        <label class="up-check">
          <input type="checkbox" v-model="input.private">
          <span><b>私密文件</b><small>仅本人及有效分享链接可访问</small></span>
        </label>
        <?php } ?>
        <label class="up-check">
          <input type="checkbox" id="show" v-model="input.show">
          <span><b>在首页显示</b><small>不勾选则只出现在你的文件列表</small></span>
        </label>
        <label class="up-check">
          <input type="checkbox" id="ispwd" v-model="input.ispwd">
          <span><b>设定下载密码</b><small>别人下载前需输入密码</small></span>
        </label>
        <div class="up-opt up-opt--pwd" id="pwd_frame" v-if="input.ispwd">
          <label for="pwd">下载密码</label>
          <input type="text" class="form-control" id="pwd" placeholder="字母或数字" autocomplete="off" v-model="input.pwd">
        </div>
      </div>
    </section>

    <aside class="fv-side">
      <section class="pub-card fv-note">
        <div class="fv-side-head"><i class="fa fa-exclamation-circle" aria-hidden="true"></i> 上传提示</div>
        <ul class="up-tips">
          <li>您的 IP 是 <b><?php echo htmlspecialchars((string)$clientip, ENT_QUOTES, 'UTF-8') ?></b>，请不要上传违规文件。</li>
          <?php if($conf['upload_size']>0){?>
          <li>上传无格式限制，单个文件最大 <b><?php echo (int)$conf['upload_size'] ?> MB</b>。</li>
          <?php }else{?>
          <li>上传无格式限制，也没有大小限制。</li>
          <?php }?>
          <?php if($conf['videoreview']==1){?>
          <li>视频文件需要审核通过后才能下载和播放。</li>
          <?php }?>
          <li>上传完成后会自动生成下载链接，可在文件详情里复制。</li>
        </ul>
      </section>

      <section class="pub-card fv-side-actions">
        <a class="btn btn-ghost" href="./"><i class="fa fa-list" aria-hidden="true"></i> 返回文件列表</a>
        <a class="btn btn-ghost" href="./?m=mine"><i class="fa fa-folder-open-o" aria-hidden="true"></i> 我的文件</a>
      </section>
    </aside>
  </div>
</div>
<div class="colorful_loading_frame">
  <div class="colorful_loading"><i class="rect1"></i><i class="rect2"></i><i class="rect3"></i><i class="rect4"></i><i class="rect5"></i></div>
</div>
<?php include SYSTEM_ROOT.'footer.php';?>
<script src="<?php echo $cdnpublic?>vue/2.7.16/vue.min.js"></script>
<script src="<?php echo $cdnpublic?>layer/3.1.1/layer.js"></script>
<script src="<?php echo $cdnpublic?>spark-md5/3.0.2/spark-md5.min.js"></script>
<script>var upload_max_filesize = '<?php echo $conf['upload_size']?>';</script>
<script src="./assets/js/uploadnew.js?v=<?php echo VERSION?>"></script>
</body>
</html>