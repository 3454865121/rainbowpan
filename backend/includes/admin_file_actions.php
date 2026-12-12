<?php
function adminFileAction($action, $ids, $reason = '') {
    global $DB,$conf,$islogin;
    require_once SYSTEM_ROOT.'moderator_access.php';
    $moderatorUid=empty($islogin)?moderatorUserId():0;
    $ids=libraryParseIds($ids);
    if(!in_array($action,['block','unblock','pending','trash','restore','purge'],true))throw new InvalidArgumentException('操作无效');
    if(!is_string($reason)||strlen($reason)>1500||!preg_match('/^.{0,500}$/us',$reason))throw new InvalidArgumentException('原因最多500字符');
    if($action==='block' && trim($reason)==='')throw new InvalidArgumentException('封禁时请填写原因');
    if(!$DB->beginTransaction())throw new RuntimeException('服务暂不可用');
    try{
        if(empty($islogin)){
            if(!$moderatorUid)throw new InvalidArgumentException('无管理员权限');
            $authorization=libraryQuery("SELECT status FROM pre_moderator_applications WHERE uid=:uid FOR UPDATE",[':uid'=>$moderatorUid])->fetch(PDO::FETCH_ASSOC);
            if(!$authorization||$authorization['status']!=='approved')throw new InvalidArgumentException('文件管理员授权已失效');
        }
        // User-file locking follows the same order as normal library mutations.
        $marks=[];$params=[];foreach($ids as $i=>$id){$marks[]=':id'.$i;$params[':id'.$i]=$id;}
        $predicate=implode(',',$marks);
        $owners=libraryQuery('SELECT DISTINCT uid FROM pre_file WHERE id IN ('.$predicate.') ORDER BY uid',$params)->fetchAll(PDO::FETCH_ASSOC);
        foreach($owners as $owner)if((int)$owner['uid']>0)libraryQuery('SELECT uid FROM pre_user WHERE uid=:uid FOR UPDATE',[':uid'=>$owner['uid']]);
        $rows=libraryQuery('SELECT f.id,m.deleted_at,m.purged_at FROM pre_file f LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE f.id IN ('.$predicate.') ORDER BY f.id FOR UPDATE',$params)->fetchAll(PDO::FETCH_ASSOC);
        if(count($rows)!==count($ids))throw new InvalidArgumentException('部分文件不存在，全部操作已取消');
        foreach($rows as $row){
            if($row['purged_at'])throw new InvalidArgumentException('包含已永久移除的文件');
            if(in_array($action,['restore','purge'],true)&&!$row['deleted_at'])throw new InvalidArgumentException('请先将文件移入回收站');
            if(in_array($action,['block','unblock','pending'],true)&&$row['deleted_at'])throw new InvalidArgumentException('请先恢复回收站中的文件');
        }
        foreach($rows as $row){
            $id=$row['id'];libraryExec('INSERT IGNORE INTO pre_file_meta(file_id) VALUES (:id)',[':id'=>$id]);
            if(in_array($action,['block','unblock','pending'],true))libraryExec('UPDATE pre_file SET block=:status WHERE id=:id',[':id'=>$id,':status'=>$action==='block'?1:($action==='pending'?2:0)]);
            elseif($action==='trash')libraryExec('UPDATE pre_file_meta SET deleted_at=COALESCE(deleted_at,NOW()) WHERE file_id=:id',[':id'=>$id]);
            elseif($action==='restore')libraryExec('UPDATE pre_file_meta SET deleted_at=NULL WHERE file_id=:id',[':id'=>$id]);
            else libraryExec('UPDATE pre_file_meta SET purged_at=NOW() WHERE file_id=:id',[':id'=>$id]);
            if(in_array($action,['block','pending','trash','purge'],true))libraryExec('UPDATE pre_file_shares SET revoked=1 WHERE file_id=:id',[':id'=>$id]);
            libraryExec('INSERT INTO pre_admin_file_audit(file_id,action,reason,admin,created_at) VALUES (:id,:action,:reason,:admin,NOW())',[':id'=>$id,':action'=>$action,':reason'=>$reason,':admin'=>$moderatorUid?'user:'.$moderatorUid:substr('owner:'.(string)$conf['admin_user'],0,100)]);
        }
        if(!$DB->commit())throw new RuntimeException('提交失败');
        return count($rows);
    }catch(Throwable $e){if($DB->db->inTransaction())$DB->rollBack();throw $e;}
}
