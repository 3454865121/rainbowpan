<?php
define('IN_ADMIN', true);
include("../includes/common.php");
require_once SYSTEM_ROOT.'file_library.php';
require_once SYSTEM_ROOT.'admin_file_actions.php';
if($islogin==1){}else exit("<script language='javascript'>window.location.href='./login.php';</script>");
$act=isset($_GET['act'])?daddslashes($_GET['act']):null;

if(!checkRefererHost())exit('{"code":403}');

@header('Content-Type: application/json; charset=UTF-8');

if (in_array($act,['setBlock','delFile','restoreFile','purgeFile','operation','saveFileInfo'],true)) {
 if (($_SERVER['REQUEST_METHOD']??'')!=='POST' || !is_string($_POST['csrf_token']??null) || empty($_SESSION['admin_file_csrf']) || !hash_equals($_SESSION['admin_file_csrf'],$_POST['csrf_token'])) {http_response_code(403);exit('{"code":-1,"msg":"页面已过期，请刷新后重试"}');}
}
switch($act){
case 'fileList':
	$sql=" 1=1";
    $life=(int)($_POST['lifecycle']??-1);
    if($life===0)$sql.=' AND NOT EXISTS (SELECT 1 FROM pre_file_meta m WHERE m.file_id=pre_file.id AND (m.deleted_at IS NOT NULL OR m.purged_at IS NOT NULL))';
    elseif($life===1)$sql.=' AND EXISTS (SELECT 1 FROM pre_file_meta m WHERE m.file_id=pre_file.id AND m.deleted_at IS NOT NULL AND m.purged_at IS NULL)';
    elseif($life===2)$sql.=' AND EXISTS (SELECT 1 FROM pre_file_meta m WHERE m.file_id=pre_file.id AND m.purged_at IS NOT NULL)';
	if(isset($_POST['uid']) && !empty($_POST['uid'])) {
		$uid = intval($_POST['uid']);
		$sql.=" AND `uid`='$uid'";
	}
	if(isset($_POST['dstatus']) && $_POST['dstatus']>-1) {
		$dstatus = intval($_POST['dstatus']);
		$sql.=" AND `block`={$dstatus}";
	}
	if(isset($_POST['kw']) && !empty($_POST['kw'])) {
		$type = intval($_POST['type']);
		$kw = trim(daddslashes($_POST['kw']));
		if($type == 1){
			$sql.=" AND `name` LIKE '%{$kw}%'";
		}elseif($type == 2){
			$sql.=" AND `hash`='{$kw}'";
		}elseif($type == 3){
			$sql.=" AND `type`='{$kw}'";
		}elseif($type == 4){
			$sql.=" AND `ip`='{$kw}'";
		}
	}
	if($_POST['orderby'] == 1){
		$orderby = 'count desc';
	}else{
		$orderby = 'id desc';
	}
	$offset = max(0,intval($_POST['offset']??0));
	$limit = min(100,max(1,intval($_POST['limit']??50)));
	$total = $DB->getColumn("SELECT count(*) from pre_file WHERE{$sql}");
	$list = $DB->getAll("SELECT * FROM pre_file WHERE{$sql} order by {$orderby} limit $offset,$limit");
	$list2 = [];
	foreach($list as $row){
        $meta=libraryMeta($row['id']);$row=array_merge($row,['private'=>(int)$meta['private'],'deleted_at'=>$meta['deleted_at'],'purged_at'=>$meta['purged_at']]);
        $row['name']=html_entity_decode($row['name'],ENT_QUOTES|ENT_HTML5,'UTF-8');
        $audit=libraryQuery('SELECT reason FROM pre_admin_file_audit WHERE file_id=:id ORDER BY id DESC LIMIT 1',[':id'=>$row['id']])->fetch(PDO::FETCH_ASSOC);
        $row['moderation_reason']=$audit?$audit['reason']:'';
		$row['icon'] = type_to_icon($row['type']);
		$row['view'] = is_view($row['type']);
		$row['view_type'] = get_view_type($row['type']);
		$row['size'] = size_format($row['size']);

		$pwd_ext2='';
		if(!empty($row['pwd'])){
			$pwd_ext2='&pwd='.$row['pwd'];
		}
		$row['fileurl'] = './down.php/'.$row['hash'].'.'.($row['type']?$row['type']:'file');
		$row['viewurl'] = './view.php/'.$row['hash'].'.'.($row['type']?$row['type']:'file');
		$row['pageurl'] = '../file.php?hash='.$row['hash'].$pwd_ext2;

		$list2[] = $row;
	}

	exit(json_encode(['total'=>$total, 'rows'=>$list2]));
break;
case 'auditList':
    try {$id=libraryInt($_GET['id']??0,false);$logs=libraryQuery('SELECT action,reason,admin,created_at FROM pre_admin_file_audit WHERE file_id=:id ORDER BY id DESC LIMIT 100',[':id'=>$id])->fetchAll(PDO::FETCH_ASSOC);exit(json_encode(['code'=>0,'logs'=>$logs],JSON_UNESCAPED_UNICODE));}catch(Throwable $e){exit('{"code":-1,"msg":"操作记录读取失败"}');}
case 'setBlock':case 'delFile':case 'restoreFile':case 'purgeFile':case 'operation':
    try {
        $ids=$act==='operation'?($_POST['checkbox']??[]):[$_POST['id']??0];
        if($act==='operation')$operation=[0=>'trash',1=>'block',2=>'unblock',3=>'restore',4=>'purge'][(int)($_POST['status']??-1)]??'';
        elseif($act==='setBlock')$operation=[0=>'unblock',1=>'block',2=>'pending'][(int)($_POST['status']??-1)]??'';
        else $operation=['delFile'=>'trash','restoreFile'=>'restore','purgeFile'=>'purge'][$act];
        if($operation==='purge'&&($_POST['confirm']??'')!=='永久移除')throw new InvalidArgumentException('请明确确认永久移除');
        $n=adminFileAction($operation,$ids,$_POST['reason']??'');
        exit(json_encode(['code'=>0,'msg'=>'操作完成，共'.$n.'个文件'],JSON_UNESCAPED_UNICODE));
    }catch(Throwable $e){exit(json_encode(['code'=>-1,'msg'=>$e instanceof InvalidArgumentException?$e->getMessage():'操作失败，请检查迁移或稍后重试'],JSON_UNESCAPED_UNICODE));}
case 'getFileInfo':
	$id=intval($_GET['id']);
	$row=$DB->getRow("select * from pre_file where id='$id' limit 1");
	if(!$row)
		exit('{"code":-1,"msg":"当前文件不存在！"}');
	$row['code'] = 0;
	$row['size2'] = size_format($row['size']);
	exit(json_encode($row));
break;
case 'saveFileInfo':
	$id = intval($_POST['id']);
	$name = trim(htmlspecialchars($_POST['name']));
	$type = trim(htmlspecialchars($_POST['type']));
	$hide = intval($_POST['hide']);
	$ispwd = intval($_POST['ispwd']);
	$pwd = $ispwd==1?trim(htmlspecialchars($_POST['pwd'])):null;
	if(empty($name))exit('{"code":-1,"msg":"文件名称不能为空"}');
	if($ispwd==1 && !empty($pwd)){
        if (!preg_match('/^[a-zA-Z0-9]+$/', $pwd)) {
			exit('{"code":-1,"msg":"下载密码只能为字母和数字"}');
        }
	}
	$data = [':id'=>$id, ':name'=>$name, ':type'=>$type, ':hide'=>$hide, ':pwd'=>$pwd];
	$sql = "UPDATE `pre_file` SET `name`=:name,`type`=:type,`hide`=:hide,`pwd`=:pwd WHERE `id`=:id";
	if($DB->exec($sql, $data)!==false)exit('{"code":0,"msg":"修改文件信息成功！"}');
	else exit('{"code":-1,"msg":"修改文件信息失败['.$DB->error().']"}');
break;
default:
	exit('{"code":-4,"msg":"No Act"}');
break;
}