<?php
$nosecu = true;
include("./includes/common.php");
require_once SYSTEM_ROOT.'file_library.php';
$act=isset($_GET['act'])?daddslashes($_GET['act']):null;

/* 文件列表接口允许无 Referer（App 直连）。其余动作仍要求同源 Referer。 */
$__readActs = array('filelist');
if(!in_array($act, $__readActs, true) && !checkRefererHost())exit('{"code":403}');

@header('Content-Type: application/json; charset=UTF-8');

if($islogin2 && $userrow['level']>0){
	$conf['upload_limit']=0;
	$conf['videoreview']=0;
	$conf['type_block']=null;
	$conf['name_block']=null;
}

switch($act){
case 'filelist':
	/* 供 RainbowPan App 使用：只读首页公开文件。 */
	$pagesize = isset($_GET['pagesize'])?intval($_GET['pagesize']):15;
	if($pagesize < 1 || $pagesize > 50) $pagesize = 15;
	$page = isset($_GET['page'])?intval($_GET['page']):1;
	if($page < 1) $page = 1;
	$offset = $pagesize * ($page - 1);
	$sql = " hide=0 AND NOT EXISTS (SELECT 1 FROM pre_file_meta lm WHERE lm.file_id=pre_file.id AND (lm.deleted_at IS NOT NULL OR lm.purged_at IS NOT NULL OR lm.private=1))";
	if(!empty($conf['filesearch']) && isset($_GET['kw']) && is_string($_GET['kw'])){
		$kw = trim(strip_tags($_GET['kw']));
		if($kw !== '') $sql .= " AND name LIKE '%".daddslashes($kw)."%'";
	}
	$total = intval($DB->getColumn("SELECT count(*) from pre_file WHERE{$sql}"));
	$rows = $DB->getAll("SELECT id,name,type,size,hash,addtime,ip,block,hide,pwd,count,uid FROM pre_file WHERE{$sql} ORDER BY id DESC LIMIT $offset,$pagesize");
	$list = array();
	if(is_array($rows)) foreach($rows as $r){
		$list[] = array(
			'id' => intval($r['id']),
			'name' => htmlspecialchars_decode((string)$r['name']),
			'type' => (string)$r['type'],
			'size' => intval($r['size']),
			'size_text' => size_format($r['size']),
			'hash' => (string)$r['hash'],
			'addtime' => (string)$r['addtime'],
			'ip' => preg_replace('/\d+$/','*',(string)$r['ip']),
			'block' => intval($r['block']),
			'hide' => intval($r['hide']),
			'count' => intval($r['count']),
			'url' => './down.php/'.$r['hash'].'.'.($r['type']?:'file'),
			'viewurl' => './file.php?hash='.$r['hash'],
		);
	}
	exit(json_encode(array(
		'code' => 0,
		'total' => $total,
		'page' => $page,
		'pagesize' => $pagesize,
		'pages' => intval(ceil($total / max(1,$pagesize))),
		'searchable' => !empty($conf['filesearch']) ? 1 : 0,
		'list' => $list,
		'files' => $list,
	), JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE));
break;

case 'pre_upload':
	if(!$_POST['csrf_token'] || $_POST['csrf_token']!=$_SESSION['csrf_token'])exit('{"code":-1,"msg":"CSRF TOKEN ERROR"}');
	if($conf['forcelogin']==1 && !$islogin2)exit('{"code":-1,"msg":"请先登录"}');
	$name = trim(htmlspecialchars($_POST['name']));
	$hash = trim($_POST['hash']);
	$size = intval($_POST['size']);
	$hide = $_POST['show']==1?0:1;
	$ispwd = intval($_POST['ispwd']);
	$pwd = $ispwd==1?trim(htmlspecialchars($_POST['pwd'])):null;
	$name = str_replace(['/','\\',':','*','"','<','>','|','?'],'',$name);
	if(empty($name))exit('{"code":-1,"msg":"文件名不能为空"}');
	if(!preg_match('/^[0-9a-z]{32}$/i', $hash))exit('{"code":-1,"msg":"hash error"}');
	if($ispwd==1 && !empty($pwd)){
		if (!preg_match('/^[a-zA-Z0-9]+$/', $pwd)) {
			exit('{"code":-1,"msg":"文件密码只能为字母和数字"}');
		}
	}
	try {
        $folder = libraryValidateFolder($_POST['folder'] ?? 0);
        $private = libraryInt($_POST['private'] ?? 0);
        if ($private > 1 || ($private && !libraryUid())) throw new InvalidArgumentException('私密上传需要登录');
    } catch (Throwable $e) { exit(json_encode(['code'=>-1,'msg'=>'上传目录或权限无效'],JSON_UNESCAPED_UNICODE)); }
	$ext=get_file_ext($name);
	if($conf['type_block']){
		$type_block = explode('|',$conf['type_block']);
		if(in_array($ext,$type_block)){
			exit('{"code":-1,"msg":"文件上传失败，不支持上传该格式文件","error":"block"}');
		}
	}
	if($conf['name_block']){
		$name_block = explode('|',$conf['name_block']);
		foreach($name_block as $row){
			if(strpos($name,$row)!==false){
				exit('{"code":-1,"msg":"文件上传失败","error":"block"}');
			}
		}
	}
	$limit_size = intval($conf['upload_size']);
	if($limit_size > 0 && $size > $limit_size * 1024 * 1024){
		exit('{"code":-1,"msg":"上传文件大小限制'.$limit_size.'MB"}');
	}
	if($conf['upload_limit']>0){
		$thisday = date("Y-m-d 00:00:00");
		if($islogin2){
			$ipcount=$DB->getColumn("SELECT count(*) from pre_file WHERE uid='$uid' AND addtime>='".$thisday."'");
		}else{
			$ipcount=$DB->getColumn("SELECT count(*) from pre_file WHERE ip='$clientip' AND addtime>='".$thisday."'");
		}
		if($ipcount>=$conf['upload_limit']){
			exit('{"code":-1,"msg":"你今天上传文件的数量已超过限制"}');
		}
	}
	$row = $DB->getRow("SELECT * FROM pre_file WHERE hash=:hash", [':hash'=>$hash]);
	if($row){
        $meta = libraryMeta($row['id']);
        if ($meta['deleted_at'] || $meta['purged_at'] || !libraryCanAccess($row) || (!empty($row['pwd']) && !(libraryUid()>0 && libraryUid()===(int)$row['uid']))) exit('{"code":-1,"msg":"相同内容已存在但当前不可用，请联系管理员"}');
		unset($_SESSION['csrf_token']);
		$result = ['code'=>1, 'msg'=>'重复文件，未新增记录或变更归属', 'exists'=>1, 'hash'=>$hash, 'name'=>$name, 'size'=>$size, 'type'=>$ext, 'id'=>$row['id']];
		exit(json_encode($result));
	}

	if(\lib\StorHelper::is_cloud() && $conf['uploadfile_type'] == 1){
		$param = $stor->getUploadParam($hash, $name, $limit_size * 1024 * 1024);
		if(!$param)exit('{"code":-1,"msg":"获取上传参数失败","errmsg":"'.$stor->errmsg().'"}');
		$_SESSION['upload'] = [
			'chunks' => 1,
			'name' => $name,
			'hash' => $hash,
			'size' => $size,
			'ext' => $ext,
			'hide' => $hide,
			'pwd' => $pwd,
            'folder' => $folder,
            'private' => $private
		];
		$result = ['code'=>0, 'third'=>true, 'hash'=>$hash, 'url'=>$param['url'], 'post'=>$param['post']];
		exit(json_encode($result));
	}else{
		$chunksize = 8 * 1024 * 1024; //分块上传，每块大小
		$chunks = ceil($size / $chunksize);
		$_SESSION['upload'] = [
			'chunks' => $chunks,
			'name' => $name,
			'hash' => $hash,
			'size' => $size,
			'ext' => $ext,
			'hide' => $hide,
			'pwd' => $pwd,
            'folder' => $folder,
            'private' => $private
		];
		$result = ['code'=>0, 'third'=>false, 'hash'=>$hash, 'chunksize'=>$chunksize, 'chunks'=>$chunks];
		exit(json_encode($result));
	}
break;

case 'upload_part':
	if(!isset($_FILES['file']))exit('{"code":-1,"msg":"请选择文件"}');
	if(!$_POST['csrf_token'] || $_POST['csrf_token']!=$_SESSION['csrf_token'])exit('{"code":-1,"msg":"CSRF TOKEN ERROR"}');
	if($conf['forcelogin']==1 && !$islogin2)exit('{"code":-1,"msg":"请先登录"}');
	if($_FILES['file']['error']!=UPLOAD_ERR_OK || !is_uploaded_file($_FILES['file']['tmp_name']))exit('{"code":-1,"msg":"文件上传失败，错误码：'.intval($_FILES['file']['error']).'"}');
	$chunk = intval($_POST['chunk']);
	$hash = trim($_POST['hash']);
	if(!$_SESSION['upload'] || !$_SESSION['upload']['hash'] || $_SESSION['upload']['hash']!=$hash){
		exit('{"code":-1,"msg":"参数校验失败，请刷新页面重试"}');
	}
	if(!preg_match('/^[0-9a-z]{32}$/i', $hash))exit('{"code":-1,"msg":"hash error"}');
	$chunks = intval($_SESSION['upload']['chunks']);
	$ext = $_SESSION['upload']['ext'];
	$size = $_SESSION['upload']['size'];
	if($chunks > 1){
		$tempFile = sys_get_temp_dir() . '/' . $hash. '.part'.$chunk;
		if(!move_uploaded_file($_FILES['file']['tmp_name'], $tempFile)){
			exit('{"code":-1,"msg":"文件第'.$chunk.'分块上传失败"}');
		}
		if($chunks == $chunk){
			$savePathTemp = file_part_merge($hash, $chunks);
			$real_hash = md5_file($savePathTemp);
			$real_size = filesize($savePathTemp);
			if($real_size != $size){
				unlink($savePathTemp);
				exit('{"code":-1,"msg":"文件大小校验失败"}');
			}
			if($real_hash != $hash){
				unlink($savePathTemp);
				exit('{"code":-1,"msg":"文件MD5校验失败"}');
			}
			$result = $stor->savefile($hash, $savePathTemp, minetype($ext));
			if(!$result)exit('{"code":-1,"msg":"文件上传失败","error":"stor","errmsg":"'.$stor->errmsg().'"}');
		}else{
			$result = ['code'=>0, 'chunk'=>$chunk];
			exit(json_encode($result));
		}
	}else{
		$real_hash = md5_file($_FILES['file']['tmp_name']);
		$real_size = filesize($_FILES['file']['tmp_name']);
		if($real_size != $size){
			exit('{"code":-1,"msg":"文件大小校验失败"}');
		}
		if($real_hash != $hash){
			exit('{"code":-1,"msg":"文件MD5校验失败"}');
		}
		$result = $stor->upload($hash, $_FILES['file']['tmp_name'], minetype($ext));
		if(!$result)exit('{"code":-1,"msg":"文件上传失败","error":"stor","errmsg":"'.$stor->errmsg().'"}');
	}

	$name = $_SESSION['upload']['name'];
	$hide = $_SESSION['upload']['hide'];
	$pwd = $_SESSION['upload']['pwd'];

	$row = $DB->getRow("SELECT * FROM pre_file WHERE hash=:hash", [':hash'=>$hash]);
	if($row){
        $meta = libraryMeta($row['id']);
        if ($meta['deleted_at'] || $meta['purged_at'] || !libraryCanAccess($row) || (!empty($row['pwd']) && !(libraryUid()>0 && libraryUid()===(int)$row['uid']))) exit('{"code":-1,"msg":"相同内容已存在但当前不可用，请联系管理员"}');
		unset($_SESSION['csrf_token']);
		unset($_SESSION['upload']);
		$result = ['code'=>1, 'msg'=>'重复文件，未新增记录或变更归属', 'exists'=>1, 'hash'=>$hash, 'name'=>$name, 'size'=>$size, 'type'=>$ext, 'id'=>$row['id']];
		exit(json_encode($result));
	}

    if (!$DB->beginTransaction()) exit('{"code":-1,"msg":"服务暂不可用"}');
    if (libraryUid()) libraryQuery('SELECT uid FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid'=>libraryUid()]);
	$sds = $DB->exec("INSERT INTO `pre_file` (`name`,`type`,`size`,`hash`,`addtime`,`ip`,`hide`,`pwd`,`uid`) values (:name,:type,:size,:hash,NOW(),:ip,:hide,:pwd,:uid)", [':name'=>$name, ':type'=>$ext, ':size'=>$size, ':hash'=>$hash, ':ip'=>$clientip, ':hide'=>$hide, ':pwd'=>$pwd, ':uid'=>($islogin2?$uid:0)]);
    if (!$sds) { $DB->rollBack(); exit('{"code":-1,"msg":"上传记录保存失败"}'); }
	$id = $DB->lastInsertId();
    try {
        libraryApplyUpload($id, libraryUid(), $_SESSION['upload']['folder'] ?? 0, $_SESSION['upload']['private'] ?? 0);
        if (!$DB->commit()) throw new RuntimeException('commit');
    } catch (Throwable $e) { if ($DB->db->inTransaction()) $DB->rollBack(); exit('{"code":-1,"msg":"上传目录或权限保存失败，请重试"}'); }

	$type_image = explode('|',$conf['type_image']);
	$type_video = explode('|',$conf['type_video']);
	if($conf['green_check']>0 && in_array($ext,$type_image)){
		if(checkImage($hash, $ext)){
			$DB->exec("UPDATE `pre_file` SET `block`=1 WHERE `id`='{$id}' LIMIT 1");
		}
	}
	if($conf['videoreview']==1 && in_array($ext,$type_video)){
		$DB->exec("UPDATE `pre_file` SET `block`=2 WHERE `id`='{$id}' LIMIT 1");
	}
	
	$_SESSION['fileids'][] = $id;
	unset($_SESSION['csrf_token']);
	unset($_SESSION['upload']);
	$result = ['code'=>1, 'msg'=>'文件上传成功！', 'exists'=>0, 'hash'=>$hash, 'name'=>$name, 'size'=>$size, 'type'=>$ext, 'id'=>$id];
	exit(json_encode($result));
break;

case 'complete_upload':
	if(!$_POST['csrf_token'] || $_POST['csrf_token']!=$_SESSION['csrf_token'])exit('{"code":-1,"msg":"CSRF TOKEN ERROR"}');
	if($conf['forcelogin']==1 && !$islogin2)exit('{"code":-1,"msg":"请先登录"}');
	$hash = trim($_POST['hash']);
	if(!$_SESSION['upload'] || !$_SESSION['upload']['hash'] || $_SESSION['upload']['hash']!=$hash){
		exit('{"code":-1,"msg":"参数校验失败，请刷新页面重试"}');
	}
	if(!preg_match('/^[0-9a-z]{32}$/i', $hash))exit('{"code":-1,"msg":"hash error"}');
	
	if(!$stor->exists($hash)){
		exit('{"code":-1,"msg":"文件上传失败","error":"stor","errmsg":"'.$stor->errmsg().'"}');
	}

	$name = $_SESSION['upload']['name'];
	$size = $_SESSION['upload']['size'];
	$ext = $_SESSION['upload']['ext'];
	$hide = $_SESSION['upload']['hide'];
	$pwd = $_SESSION['upload']['pwd'];

	$row = $DB->getRow("SELECT * FROM pre_file WHERE hash=:hash", [':hash'=>$hash]);
	if($row){
        $meta = libraryMeta($row['id']);
        if ($meta['deleted_at'] || $meta['purged_at'] || !libraryCanAccess($row) || (!empty($row['pwd']) && !(libraryUid()>0 && libraryUid()===(int)$row['uid']))) exit('{"code":-1,"msg":"相同内容已存在但当前不可用，请联系管理员"}');
		unset($_SESSION['csrf_token']);
		unset($_SESSION['upload']);
		$result = ['code'=>1, 'msg'=>'重复文件，未新增记录或变更归属', 'exists'=>1, 'hash'=>$hash, 'name'=>$name, 'size'=>$size, 'type'=>$ext, 'id'=>$row['id']];
		exit(json_encode($result));
	}

    if (!$DB->beginTransaction()) exit('{"code":-1,"msg":"服务暂不可用"}');
    if (libraryUid()) libraryQuery('SELECT uid FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid'=>libraryUid()]);
	$sds = $DB->exec("INSERT INTO `pre_file` (`name`,`type`,`size`,`hash`,`addtime`,`ip`,`hide`,`pwd`,`uid`) values (:name,:type,:size,:hash,NOW(),:ip,:hide,:pwd,:uid)", [':name'=>$name, ':type'=>$ext, ':size'=>$size, ':hash'=>$hash, ':ip'=>$clientip, ':hide'=>$hide, ':pwd'=>$pwd, ':uid'=>($islogin2?$uid:0)]);
    if (!$sds) { $DB->rollBack(); exit('{"code":-1,"msg":"上传记录保存失败"}'); }
	$id = $DB->lastInsertId();
    try {
        libraryApplyUpload($id, libraryUid(), $_SESSION['upload']['folder'] ?? 0, $_SESSION['upload']['private'] ?? 0);
        if (!$DB->commit()) throw new RuntimeException('commit');
    } catch (Throwable $e) { if ($DB->db->inTransaction()) $DB->rollBack(); exit('{"code":-1,"msg":"上传目录或权限保存失败，请重试"}'); }

	$type_image = explode('|',$conf['type_image']);
	$type_video = explode('|',$conf['type_video']);
	if($conf['green_check']>0 && in_array($ext,$type_image)){
		if(checkImage($hash, $ext)){
			$DB->exec("UPDATE `pre_file` SET `block`=1 WHERE `id`='{$id}' LIMIT 1");
		}
	}
	if($conf['videoreview']==1 && in_array($ext,$type_video)){
		$DB->exec("UPDATE `pre_file` SET `block`=2 WHERE `id`='{$id}' LIMIT 1");
	}
	
	$_SESSION['fileids'][] = $id;
	unset($_SESSION['csrf_token']);
	unset($_SESSION['upload']);
	$result = ['code'=>1, 'msg'=>'文件上传成功！', 'exists'=>0, 'hash'=>$hash, 'name'=>$name, 'size'=>$size, 'type'=>$ext, 'id'=>$id];
	exit(json_encode($result));
break;

case 'deleteFile':
	$hash = isset($_POST['hash'])?trim($_POST['hash']):exit('{"code":-1,"msg":"no hash"}');
	if(!$_POST['csrf_token'] || $_POST['csrf_token']!=$_SESSION['csrf_token'])exit('{"code":-1,"msg":"CSRF TOKEN ERROR"}');
	if(!preg_match('/^[0-9a-z]{32}$/i', $hash))exit('{"code":-1,"msg":"hash error"}');
	$row = $DB->getRow("SELECT * FROM `pre_file` WHERE `hash`=:hash", [':hash'=>$hash]);
	if(!$row)exit('{"code":-1,"msg":"文件不存在"}');
	// 站长或 admin_uids 绑定的管理员可以删除任意文件
	$__isAdmin = !empty($islogin);
	if(!$__isAdmin && !empty($islogin2) && !empty($userrow['uid'])) {
		$__adminUids = array_filter(array_map('intval', explode('|', (string)($conf['admin_uids'] ?? ''))));
		$__isAdmin = in_array((int)$userrow['uid'], $__adminUids, true);
	}
	if(!$__isAdmin && ($islogin2 && $row['uid']!=$uid || !$islogin2 && (!isset($_SESSION['fileids']) || !in_array($row['id'], $_SESSION['fileids']))))exit('{"code":-1,"msg":"无权限"}');
	if($row['block']==1)exit('{"code":-1,"msg":"文件已被冻结，无法删除"}');
	if(!$islogin2 && strtotime($row['addtime'])<strtotime("-7 days"))exit('{"code":-1,"msg":"无法删除7天前的文件"}');
    if (empty($islogin2)) exit('{"code":-1,"msg":"请登录后使用回收站管理文件"}');
    try {
        if (!$DB->beginTransaction()) throw new RuntimeException('transaction');
        libraryQuery('SELECT uid FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid'=>libraryUid()]);
        // 管理员删除他人文件时，文件所有者不是自己，不能按 uid 加锁
        if ($__isAdmin) {
            libraryQuery('SELECT id FROM pre_file WHERE id=:id FOR UPDATE', [':id'=>$row['id']]);
        } else {
            libraryQuery('SELECT id FROM pre_file WHERE id=:id AND uid=:uid FOR UPDATE', [':id'=>$row['id'], ':uid'=>libraryUid()]);
        }
        libraryExec('INSERT INTO pre_file_meta (file_id,folder_id,private,deleted_at) VALUES (:id,0,0,NOW()) ON DUPLICATE KEY UPDATE deleted_at=COALESCE(deleted_at,NOW())', [':id'=>$row['id']]);
        libraryExec('UPDATE pre_file_shares SET revoked=1 WHERE file_id=:id', [':id'=>$row['id']]);
        if (!$DB->commit()) throw new RuntimeException('commit');
        exit('{"code":0,"msg":"文件已移入回收站，30天内可恢复"}');
    } catch (Throwable $e) { if ($DB->db->inTransaction()) $DB->rollBack(); exit('{"code":-1,"msg":"删除失败，请稍后重试"}'); }

break;

case 'fileEdit':
	if(!$_POST['csrf_token'] || $_POST['csrf_token']!=$_SESSION['csrf_token'])exit('{"code":-1,"msg":"CSRF TOKEN ERROR"}');
	$hash = isset($_POST['hash'])?trim($_POST['hash']):'';
	if(!preg_match('/^[0-9a-z]{32}$/i', $hash))exit('{"code":-1,"msg":"hash error"}');
	$row = $DB->getRow("SELECT * FROM `pre_file` WHERE `hash`=:hash", [':hash'=>$hash]);
	if(!$row)exit('{"code":-1,"msg":"文件不存在"}');
	$__isAdmin2 = !empty($islogin);
	if(!$__isAdmin2 && !empty($islogin2) && !empty($userrow['uid'])) {
		$__au = array_filter(array_map('intval', explode('|', (string)($conf['admin_uids'] ?? ''))));
		$__isAdmin2 = in_array((int)$userrow['uid'], $__au, true);
	}
	if(!$__isAdmin2 && (!$islogin2 || $row['uid']!=$uid))exit('{"code":-1,"msg":"无权限"}');
	if($row['block']==1)exit('{"code":-1,"msg":"文件已被冻结，无法修改"}');

	$hide = isset($_POST['show']) && $_POST['show']==1 ? 0 : 1;
	$ispwd = isset($_POST['ispwd']) && $_POST['ispwd']==1;
	$pwd = $ispwd && isset($_POST['pwd']) && is_string($_POST['pwd'])?trim($_POST['pwd']):'';
	if($ispwd){
		if($pwd==='')exit('{"code":-1,"msg":"请填写文件密码"}');
		if(!preg_match('/^[a-zA-Z0-9]{1,32}$/', $pwd))exit('{"code":-1,"msg":"文件密码只能为字母和数字，最多32位"}');
	}
	if($DB->exec("UPDATE `pre_file` SET `hide`=:hide,`pwd`=:pwd WHERE `id`=:id", [':id'=>$row['id'], ':hide'=>$hide, ':pwd'=>$ispwd?$pwd:null])===false){
		exit('{"code":-1,"msg":"保存失败"}');
	}
	unset($_SESSION['csrf_token']);
	exit(json_encode(['code'=>0, 'msg'=>'已保存', 'hide'=>$hide, 'haspwd'=>$ispwd?1:0]));
	break;
case 'fileAccess':
	if(!$islogin2)exit('{"code":-1,"msg":"请先登录"}');
	$hash = isset($_GET['hash'])?trim($_GET['hash']):'';
	if(!preg_match('/^[0-9a-z]{32}$/i', $hash))exit('{"code":-1,"msg":"hash error"}');
	$row = $DB->getRow("SELECT * FROM `pre_file` WHERE `hash`=:hash", [':hash'=>$hash]);
	if(!$row)exit('{"code":-1,"msg":"文件不存在"}');
	$__admA = !empty($islogin);
	if(!$__admA && !empty($userrow['uid'])) {
		$__auA = array_filter(array_map('intval', explode('|', (string)($conf['admin_uids'] ?? ''))));
		$__admA = in_array((int)$userrow['uid'], $__auA, true);
	}
	if(!$__admA && $row['uid']!=$uid)exit('{"code":-1,"msg":"无权限"}');
	exit(json_encode(['code'=>0, 'id'=>(int)$row['id'], 'hide'=>(int)$row['hide'], 'pwd'=>(string)$row['pwd'], 'haspwd'=>empty($row['pwd'])?0:1]));
break;
default:
	exit('{"code":-4,"msg":"No Act"}');
break;
}