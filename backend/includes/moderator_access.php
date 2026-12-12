<?php
/**
 * 管理权限（已移除「文件管理员申请/审批」体系，只保留站长自身的文件管理能力）
 * 原 moderator_* 系列函数已删除，这里只保留后台仍在使用的三个辅助函数。
 */
function moderatorUserId(){
    global $islogin2,$userrow;
    return !empty($islogin2)&&!empty($userrow['uid'])?(int)$userrow['uid']:0;
}
function moderatorAllowed(){
    global $islogin;
    return !empty($islogin);   // 仅站长可执行文件管理操作
}
function moderatorCsrf(){
    if(empty($_SESSION['admin_file_csrf']))$_SESSION['admin_file_csrf']=bin2hex(random_bytes(32));
    return $_SESSION['admin_file_csrf'];
}
