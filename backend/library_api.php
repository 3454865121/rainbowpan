<?php
$nosecu = true;
require __DIR__.'/includes/common.php';
require_once __DIR__.'/includes/file_library.php';
header('Content-Type: application/json; charset=UTF-8');
header('Cache-Control: no-store');
function libraryRespond($data) { echo json_encode(array_merge(array('code'=>0,'msg'=>'ok'), $data), JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; }
$inTransaction = false;
try {
    $owner = libraryUid();
    if (!$owner) { http_response_code(401); libraryRespond(array('code'=>401,'msg'=>'请先登录')); }
    $method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
    $input = $_POST;
    if ($method === 'POST' && stripos($_SERVER['CONTENT_TYPE'] ?? '', 'application/json') === 0) {
        $raw = file_get_contents('php://input', false, null, 0, 65537);
        if (strlen($raw) > 65536) throw new InvalidArgumentException('请求过大');
        $input = json_decode($raw, true);
        if (!is_array($input)) throw new InvalidArgumentException('无效JSON');
    }
    $act = $_GET['act'] ?? ($input['act'] ?? 'list');
    if (!is_string($act)) throw new InvalidArgumentException('无效操作');
    $reads = array('list','duplicate','shares_list','online','comments_list','folder_share_list');
    if (in_array($act, $reads, true)) {
        if ($method !== 'GET') { http_response_code(405); libraryRespond(array('code'=>405,'msg'=>'请使用GET')); }
    } else {
        if ($method !== 'POST') { http_response_code(405); libraryRespond(array('code'=>405,'msg'=>'修改操作仅支持POST')); }
        if (!libraryMutationAllowed($input)) { http_response_code(403); libraryRespond(array('code'=>403,'msg'=>'请求来源或CSRF校验失败')); }
        if (!$DB->beginTransaction()) throw new RuntimeException('无法开始事务');
        $inTransaction = true;
        // Serialize this owner's folder/file/share mutations, including empty-folder checks.
        if (!libraryQuery('SELECT uid FROM pre_user WHERE uid=:uid FOR UPDATE', array(':uid'=>$owner))->fetch(PDO::FETCH_ASSOC)) throw new RuntimeException('用户不存在');
    }
    $result = array();
    switch ($act) {

    case 'comments_list':
        // 评论列表：按文件 hash 查（App 详情页只有 hash，没有 file_id）
        $hash = isset($_GET['hash']) ? (string)$_GET['hash'] : (isset($input['hash']) ? (string)$input['hash'] : '');
        if (!preg_match('/^[0-9a-fA-F]{32}$/', $hash)) throw new InvalidArgumentException('无效的文件标识');
        $file = libraryQuery('SELECT f.id, f.uid, COALESCE(m.private,0) AS private FROM pre_file f LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE f.hash=:h LIMIT 1', array(':h'=>$hash))->fetch(PDO::FETCH_ASSOC);
        if (!$file) throw new InvalidArgumentException('文件不存在');
        if ((int)$file['private'] === 1 && (int)$file['uid'] !== $owner) throw new RuntimeException('无权查看该文件的评论');
        $rows = libraryQuery(
            'SELECT c.id, c.uid, c.content, c.created_at, u.nickname
               FROM pre_file_comment c LEFT JOIN pre_user u ON u.uid=c.uid
              WHERE c.file_id=:f ORDER BY c.id DESC LIMIT 200',
            array(':f'=>(int)$file['id'])
        )->fetchAll(PDO::FETCH_ASSOC);
        $list = array();
        foreach ($rows as $r) {
            $name = trim((string)($r['nickname'] ?? ''));
            if ($name === '') $name = '用户' . (int)$r['uid'];
            $list[] = array(
                'id' => (int)$r['id'],
                'uid' => (int)$r['uid'],
                'name' => $name,
                'content' => $r['content'],
                'created_at' => $r['created_at'],
                'mine' => (int)$r['uid'] === $owner,
                'can_delete' => ((int)$r['uid'] === $owner) || ((int)$file['uid'] === $owner),
            );
        }
        $result = array('comments'=>$list, 'count'=>count($list), 'file_owner'=>(int)$file['uid'] === $owner);
        break;

    case 'comment_add':
        $hash = isset($input['hash']) ? (string)$input['hash'] : '';
        if (!preg_match('/^[0-9a-fA-F]{32}$/', $hash)) throw new InvalidArgumentException('无效的文件标识');
        $content = trim((string)($input['content'] ?? ''));
        if ($content === '') throw new InvalidArgumentException('评论不能为空');
        if (mb_strlen($content, 'UTF-8') > 500) throw new InvalidArgumentException('评论最多 500 字');
        $file = libraryQuery('SELECT f.id, f.uid, COALESCE(m.private,0) AS private FROM pre_file f LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE f.hash=:h LIMIT 1', array(':h'=>$hash))->fetch(PDO::FETCH_ASSOC);
        if (!$file) throw new InvalidArgumentException('文件不存在');
        if ((int)$file['private'] === 1 && (int)$file['uid'] !== $owner) throw new RuntimeException('无权评论该文件');
        $recent = libraryQuery(
            'SELECT id FROM pre_file_comment WHERE file_id=:f AND uid=:u AND created_at > DATE_SUB(NOW(), INTERVAL 3 SECOND) LIMIT 1',
            array(':f'=>(int)$file['id'], ':u'=>$owner)
        )->fetch(PDO::FETCH_ASSOC);
        if ($recent) throw new RuntimeException('发得太快了，稍等一下');
        libraryExec(
            'INSERT INTO pre_file_comment (file_id, uid, content, created_at) VALUES (:f,:u,:c,NOW())',
            array(':f'=>(int)$file['id'], ':u'=>$owner, ':c'=>$content)
        );
        $id = (int)$DB->lastInsertId();
        $row = libraryQuery('SELECT id, uid, content, created_at FROM pre_file_comment WHERE id=:id', array(':id'=>$id))->fetch(PDO::FETCH_ASSOC);
        $u = libraryQuery('SELECT nickname FROM pre_user WHERE uid=:u LIMIT 1', array(':u'=>$owner))->fetch(PDO::FETCH_ASSOC);
        $name = trim((string)($u['nickname'] ?? ''));
        if ($name === '') $name = '用户' . $owner;
        $result = array('comment'=>array(
            'id'=>(int)$row['id'], 'uid'=>$owner, 'name'=>$name, 'content'=>$row['content'],
            'created_at'=>$row['created_at'], 'mine'=>true, 'can_delete'=>true,
        ));
        break;

    case 'comment_delete':
        $cid = isset($input['id']) ? (int)$input['id'] : 0;
        if ($cid <= 0) throw new InvalidArgumentException('无效的评论 id');
        $row = libraryQuery(
            'SELECT c.id, c.uid, f.uid AS file_owner FROM pre_file_comment c JOIN pre_file f ON f.id=c.file_id WHERE c.id=:id LIMIT 1',
            array(':id'=>$cid)
        )->fetch(PDO::FETCH_ASSOC);
        if (!$row) throw new InvalidArgumentException('评论不存在');
        if ((int)$row['uid'] !== $owner && (int)$row['file_owner'] !== $owner) throw new RuntimeException('无权删除这条评论');
        libraryExec('DELETE FROM pre_file_comment WHERE id=:id', array(':id'=>$cid));
        $result = array('deleted'=>true);
        break;

    case 'online':
        // 在线人数。统计口径（避免把空 session / 后台管理员算成用户）：
        //   - 空 session（0 字节）不算：爬虫和探测也会生成 session
        //   - 只有 admin_file_csrf、没有 uid 的算后台，不计入
        //   - uid>0 的算「登录在线」，其余非空且非后台的算「游客」
        $online = 0; $logged = 0; $guest = 0;
        $window = 300;
        $cutoff = time() - $window;
        $dir = session_save_path();
        if (!$dir) $dir = sys_get_temp_dir();
        if (is_dir($dir)) {
            foreach ((array)@glob($dir.'/sess_*') as $f) {
                $mtime = @filemtime($f);
                if ($mtime === false || $mtime < $cutoff) continue;
                $raw = @file_get_contents($f);
                if (!is_string($raw) || $raw === '') continue;   // 空 session 不算
                $uid = (preg_match('/uid\|i:(\d+)/', $raw, $m) && (int)$m[1] > 0) ? (int)$m[1] : 0;
                if ($uid > 0) {
                    $logged++;
                    $online++;
                    continue;
                }
                // 后台管理员的 session 只有 admin_file_csrf，不当作普通在线
                if (strpos($raw, 'admin_file_csrf') !== false) continue;
                $guest++;
                $online++;
            }
        }
        $result = array('online'=>$online, 'logged'=>$logged, 'guest'=>$guest, 'window'=>$window, 'ts'=>time());
        break;
    case 'list':
        $folder = libraryValidateFolder($_GET['folder'] ?? 0);
        $trash = libraryInt($_GET['trash'] ?? 0); $images = libraryInt($_GET['images'] ?? 0);
        if ($trash > 1 || $images > 1) throw new InvalidArgumentException('无效筛选');
        $page = libraryInt($_GET['page'] ?? 1, false);
        if ($page > 1000000) throw new InvalidArgumentException('页码过大');
        $q = $_GET['q'] ?? '';
        if (!is_string($q) || strlen($q) > 300) throw new InvalidArgumentException('搜索词过长');
        // 站长 / admin_uids 绑定的管理员在回收站里可以看到全部已删除文件（包括他人上传的）
        $adminUids = array_filter(array_map('intval', explode('|', (string)($conf['admin_uids'] ?? ''))));
        $isAdmin = !empty($islogin) || in_array((int)$owner, $adminUids, true);

        if ($trash && $isAdmin) {
            $where = 'm.purged_at IS NULL AND m.deleted_at IS NOT NULL AND COALESCE(m.folder_id,0)=:folder';
            $params = array(':folder'=>$folder);
        } else {
            $where = 'f.uid=:uid AND m.purged_at IS NULL AND '.($trash ? 'm.deleted_at IS NOT NULL' : 'm.deleted_at IS NULL').' AND COALESCE(m.folder_id,0)=:folder';
            $params = array(':uid'=>$owner, ':folder'=>$folder);
        }
        if ($trash && ($_GET['all_folders'] ?? '') === '1') { $where = str_replace(' AND COALESCE(m.folder_id,0)=:folder', '', $where); unset($params[':folder']); }
        if ($q !== '') { $where .= ' AND f.name LIKE :q'; $params[':q'] = '%'.str_replace(array('!','%','_'), array('!!','!%','!_'), $q).'%'; $where .= " ESCAPE '!'"; }
        if ($images) {
            $types = explode('|', $conf['type_image'] ?? 'jpg|jpeg|png|gif|webp');
            $marks = array();
            foreach ($types as $i=>$type) { $marks[] = ':image'.$i; $params[':image'.$i] = $type; }
            $where .= ' AND f.type IN ('.implode(',', $marks).')';
        }
        $from = ' FROM pre_file f LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE '.$where;
        $count = libraryQuery('SELECT COUNT(*)'.$from, $params)->fetchColumn();
        $rows = libraryQuery('SELECT f.*,m.folder_id,m.private,m.deleted_at'.$from.' ORDER BY f.id DESC LIMIT 50 OFFSET '.(($page-1)*50), $params)->fetchAll(PDO::FETCH_ASSOC);
        $folders = libraryQuery('SELECT id,parent_id,name FROM pre_file_folders WHERE uid=:uid ORDER BY name,id', array(':uid'=>$owner))->fetchAll(PDO::FETCH_ASSOC);
        foreach ($folders as &$f) { $f['id']=(int)$f['id']; $f['parent_id']=(int)$f['parent_id']; } unset($f);
        $result = array('files'=>array_map('libraryFileData',$rows), 'folders'=>$folders, 'page'=>$page, 'page_size'=>50, 'total'=>(int)$count);
        break;
    case 'duplicate':
        $hash = $_GET['hash'] ?? '';
        if (!is_string($hash) || !preg_match('/^[a-f0-9]{32}$/iD',$hash)) throw new InvalidArgumentException('无效hash');
        $rows = libraryQuery('SELECT f.*,m.folder_id,m.private,m.deleted_at FROM pre_file f LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE f.hash=:hash AND m.deleted_at IS NULL AND m.purged_at IS NULL AND (f.uid=:uid OR (COALESCE(m.private,0)=0 AND f.hide=0 AND f.block=0)) ORDER BY f.id LIMIT 1', array(':hash'=>$hash, ':uid'=>$owner))->fetchAll(PDO::FETCH_ASSOC);
        // Public duplicate hints must never disclose another owner's download password.
        if ($rows && (int)$rows[0]['uid'] !== $owner) unset($rows[0]['pwd']);
        $result = array('exists'=>(bool)$rows, 'file'=>$rows ? libraryFileData($rows[0]) : null);
        break;
    case 'folder_create':
    case 'folder_rename':
        $name = $input['name'] ?? '';
        if (!is_string($name) || trim($name)==='' || strlen($name)>300 || preg_match('/[\x00-\x1f\x7f\/\\\\]/u',$name) || !preg_match('/^.{1,100}$/us', trim($name))) throw new InvalidArgumentException('文件夹名需为1至100字符，不能含斜线或控制字符');
        $name = trim($name);
        if ($act === 'folder_create') {
            $parent = libraryValidateFolder($input['parent_id'] ?? ($input['folder'] ?? 0));
            libraryExec('INSERT INTO pre_file_folders(uid,parent_id,name) VALUES (:uid,:parent,:name)', array(':uid'=>$owner, ':parent'=>$parent, ':name'=>$name));
            $result = array('id'=>(int)$DB->lastInsertId(), 'parent_id'=>$parent,'name'=>$name);
        } else {
            $id = libraryValidateFolder($input['id'] ?? 0);
            if (!$id) throw new InvalidArgumentException('不能重命名根目录');
            libraryExec('UPDATE pre_file_folders SET name=:name WHERE id=:id AND uid=:uid',array(':name'=>$name,':id'=>$id,':uid'=>$owner));
            $result = array('id'=>$id,'name'=>$name);
        }
        break;
    case 'folder_delete':
        $id = libraryValidateFolder($input['id'] ?? 0);
        if (!$id) throw new InvalidArgumentException('不能删除根目录');
        $children = libraryQuery('SELECT id FROM pre_file_folders WHERE parent_id=:id AND uid=:uid LIMIT 1',array(':id'=>$id, ':uid'=>$owner))->fetch(PDO::FETCH_ASSOC);
        $files = libraryQuery('SELECT m.file_id FROM pre_file_meta m JOIN pre_file f ON f.id=m.file_id WHERE m.folder_id=:id AND f.uid=:uid AND m.purged_at IS NULL LIMIT 1',array(':id'=>$id,':uid'=>$owner))->fetch(PDO::FETCH_ASSOC);
        if ($children || $files) throw new InvalidArgumentException('文件夹非空（含回收站文件），不能删除');
        libraryExec('DELETE FROM pre_file_folders WHERE id=:id AND uid=:uid',array(':id'=>$id, ':uid'=>$owner));
        break;
    case 'move': case 'trash': case 'restore': case 'purge':
        $ids = libraryParseIds($input['ids'] ?? null);
        $marks = array(); $params=array(':uid'=>$owner);
        foreach ($ids as $i=>$id) { $marks[]=':id'.$i; $params[':id'.$i]=$id; }
        $auIds = array_filter(array_map('intval', explode('|', (string)($conf['admin_uids'] ?? ''))));
        $isAdm = !empty($islogin) || in_array((int)$owner, $auIds, true);
        if ($isAdm) {
            $rows = libraryQuery('SELECT f.id,m.deleted_at,m.purged_at FROM pre_file f LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE f.id IN ('.implode(',',$marks).') ORDER BY f.id FOR UPDATE', array_diff_key($params, [':uid'=>1]))->fetchAll(PDO::FETCH_ASSOC);
        } else {
            $rows = libraryQuery('SELECT f.id,m.deleted_at,m.purged_at FROM pre_file f LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE f.uid=:uid AND f.id IN ('.implode(',',$marks).') ORDER BY f.id FOR UPDATE', $params)->fetchAll(PDO::FETCH_ASSOC);
        }
        if (count($rows)!==count($ids)) throw new InvalidArgumentException('部分文件不存在或不属于当前用户，全部操作已取消');
        $folder = $act==='move' ? libraryValidateFolder($input['folder'] ?? 0) : 0;
        foreach ($rows as $row) {
            if ($row['purged_at']) throw new InvalidArgumentException('包含已永久删除的文件');
            if (($act==='move' || $act==='trash') && $row['deleted_at']) throw new InvalidArgumentException('请先恢复回收站文件');
            if (($act==='restore' || $act==='purge') && !$row['deleted_at']) throw new InvalidArgumentException('请先移入回收站');
            if ($act==='restore' && strtotime($row['deleted_at']) <= time()-30*86400) throw new InvalidArgumentException('超过30天恢复期限');
        }
        foreach ($rows as $row) {
            libraryExec('INSERT IGNORE INTO pre_file_meta(file_id) VALUES (:id)',array(':id'=>$row['id']));
            $set = $act==='move' ? 'folder_id=:folder' : ($act==='trash' ? 'deleted_at=NOW()' : ($act==='restore' ? 'deleted_at=NULL' : 'purged_at=NOW()'));
            $bind=array(':id'=>$row['id']); if ($act==='move') $bind[':folder']=$folder;
            libraryExec('UPDATE pre_file_meta SET '.$set.' WHERE file_id=:id', $bind);
            if ($act==='trash' || $act==='purge') libraryExec('UPDATE pre_file_shares SET revoked=1 WHERE file_id=:id',array(':id'=>$row['id']));
        }
        $result=array('affected'=>count($ids));
        if ($act==='purge') $result['msg']='永久移出列表，不能恢复；物理文件由后台清理';
        break;
    case 'settings':
        $id=libraryInt($input['id'] ?? 0,false);
        if (!array_key_exists('private',$input)) throw new InvalidArgumentException('请指定私密设置');
        $private=libraryInt($input['private']);
        if ($private>1) throw new InvalidArgumentException('无效私密设置');
        $file=libraryQuery('SELECT id FROM pre_file WHERE id=:id AND uid=:uid FOR UPDATE',array(':id'=>$id,':uid'=>$owner))->fetch(PDO::FETCH_ASSOC);
        if (!$file) throw new InvalidArgumentException('文件不存在或无权修改');
        $meta=libraryMeta($id);
        if ($meta['deleted_at'] || $meta['purged_at']) throw new InvalidArgumentException('已删除文件不能修改设置');
        $folder=libraryValidateFolder($input['folder'] ?? $meta['folder_id']);
        libraryApplyUpload($id,$owner,$folder,$private);
        $result=array('id'=>$id,'private'=>$private,'folder_id'=>$folder);
        break;
    case 'shares_create':
        $id = libraryInt($input['id'] ?? 0,false); $days = libraryInt($input['days'] ?? 7);
        if (!in_array($days,array(0,1,7,30),true)) throw new InvalidArgumentException('有效期仅支持0、1、7、30天');
        $file = libraryQuery('SELECT * FROM pre_file WHERE id=:id AND uid=:uid FOR UPDATE',array(':id'=>$id,':uid'=>$owner))->fetch(PDO::FETCH_ASSOC);
        if (!$file || !libraryCanAccess($file)) throw new InvalidArgumentException('文件不存在或不可分享');
        $token = bin2hex(random_bytes(32)); $expires=$days ? date('Y-m-d H:i:s',time()+$days*86400) : null;
        libraryExec('INSERT INTO pre_file_shares(token,uid,file_id,expires_at,created_at) VALUES (:token,:uid,:id,:expires,NOW())',array(':token'=>hash('sha256',$token), ':uid'=>$owner, ':id'=>$id, ':expires'=>$expires));
        $result = array('token'=>$token,'token_id'=>hash('sha256',$token),'expires_at'=>$expires,'url'=>'file.php?hash='.rawurlencode($file['hash']).'&share='.$token,'down'=>'down.php/'.rawurlencode($file['hash']).'.'.rawurlencode($file['type']).'?share='.$token,'view'=>'view.php/'.rawurlencode($file['hash']).'.'.rawurlencode($file['type']).'?share='.$token);
        break;
    case 'shares_revoke':
        $token = $input['token'] ?? '';
        if (!is_string($token) || !preg_match('/^[a-f0-9]{64}$/D',$token)) throw new InvalidArgumentException('无效分享编号');
        // Accept either original bearer token or the non-authorizing token_id from shares_list.
        libraryExec('UPDATE pre_file_shares SET revoked=1 WHERE uid=:uid AND (token=:id OR token=:hash)',array(':uid'=>$owner,':id'=>$token,':hash'=>hash('sha256',$token)));
        break;
    case 'shares_list':
        $page=libraryInt($_GET['page'] ?? 1,false);
        if ($page>1000000) throw new InvalidArgumentException('页码过大');
        $rows=libraryQuery('SELECT s.token AS token_id,s.file_id,s.expires_at,s.revoked,s.lastaccess,s.created_at,f.name,f.hash,m.deleted_at,m.purged_at FROM pre_file_shares s JOIN pre_file f ON f.id=s.file_id LEFT JOIN pre_file_meta m ON m.file_id=f.id WHERE s.uid=:uid ORDER BY s.created_at DESC,s.token LIMIT 50 OFFSET '.(($page-1)*50),array(':uid'=>$owner))->fetchAll(PDO::FETCH_ASSOC);
        foreach ($rows as &$row) { $row['file_id']=(int)$row['file_id']; $row['revoked']=(int)$row['revoked']; $row['expired']=!empty($row['expires_at']) && strtotime($row['expires_at'])<=time(); } unset($row);
        $total=libraryQuery('SELECT COUNT(*) FROM pre_file_shares WHERE uid=:uid',array(':uid'=>$owner))->fetchColumn();
        $result=array('shares'=>$rows,'page'=>$page,'page_size'=>50,'total'=>(int)$total);
        break;

    case 'folder_share_create':
        $id = libraryInt($input['id'] ?? 0, false);
        $days = libraryInt($input['days'] ?? 7);
        if (!in_array($days, array(0, 1, 7, 30), true)) throw new InvalidArgumentException('有效期仅支持0、1、7、30天');
        $folder = libraryQuery('SELECT * FROM pre_file_folders WHERE id=:id AND uid=:uid FOR UPDATE', array(':id'=>$id, ':uid'=>$owner))->fetch(PDO::FETCH_ASSOC);
        if (!$folder) throw new InvalidArgumentException('文件夹不存在或不属于你');
        $token = bin2hex(random_bytes(32));
        $expires = $days ? date('Y-m-d H:i:s', time() + $days * 86400) : null;
        libraryExec('INSERT INTO pre_folder_shares(token,uid,folder_id,expires_at,revoked,created_at) VALUES (:token,:uid,:fid,:expires,0,NOW())', array(':token'=>hash('sha256',$token), ':uid'=>$owner, ':fid'=>$id, ':expires'=>$expires));
        $result = array('token'=>$token, 'token_id'=>hash('sha256',$token), 'expires_at'=>$expires, 'url'=>'folder_share.php?t='.$token);
        break;
    case 'folder_share_list':
        $page = libraryInt($_GET['page'] ?? 1, false);
        if ($page > 1000000) throw new InvalidArgumentException('页码过大');
        $rows = libraryQuery('SELECT s.token AS token_id, s.folder_id, s.expires_at, s.revoked, s.lastaccess, s.created_at, f.name FROM pre_folder_shares s JOIN pre_file_folders f ON f.id=s.folder_id WHERE s.uid=:uid ORDER BY s.created_at DESC, s.token LIMIT 50 OFFSET '.((($page-1)*50)), array(':uid'=>$owner))->fetchAll(PDO::FETCH_ASSOC);
        foreach ($rows as &$row) {
            $row['folder_id'] = (int)$row['folder_id'];
            $row['revoked'] = (int)$row['revoked'];
            $row['expired'] = !empty($row['expires_at']) && strtotime($row['expires_at']) <= time();
        }
        unset($row);
        $total = libraryQuery('SELECT COUNT(*) FROM pre_folder_shares WHERE uid=:uid', array(':uid'=>$owner))->fetchColumn();
        $result = array('shares'=>$rows, 'page'=>$page, 'page_size'=>50, 'total'=>(int)$total);
        break;
    case 'folder_share_revoke':
        $token = $input['token'] ?? '';
        if (!is_string($token) || !preg_match('/^[a-f0-9]{64}$/D', $token)) throw new InvalidArgumentException('无效分享编号');
        libraryExec('UPDATE pre_folder_shares SET revoked=1 WHERE uid=:uid AND token=:t', array(':uid'=>$owner, ':t'=>$token));
        $result = array('affected'=>1);
        break;
    default: throw new InvalidArgumentException('未知操作');
    }
    if ($inTransaction) { if (!$DB->commit()) throw new RuntimeException('提交失败'); $inTransaction=false; }
    libraryRespond($result);
} catch (Exception $e) {
    if ($inTransaction) { try { $DB->rollBack(); } catch (Exception $ignored) {} }
    $invalid = $e instanceof InvalidArgumentException;
    http_response_code($invalid ? 400 : 500);
    libraryRespond(array('code'=>$invalid ? 400 : 500,'msg'=>$invalid ? $e->getMessage() : '文件库操作失败，请检查迁移、重名或数据库状态'));
}
