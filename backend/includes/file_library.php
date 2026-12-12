<?php
/** File library helpers. Load after common.php; never trust the decoded cookie $uid alone. */
function libraryUid()
{
    global $islogin2, $userrow;
    return !empty($islogin2) && !empty($userrow['uid']) ? (int)$userrow['uid'] : 0;
}
function libraryInt($value, $allowZero = true)
{
    if (!is_scalar($value) || !preg_match('/^\d+$/D', (string)$value) || strlen((string)$value) > 10 || (float)$value > 4294967295) {
        throw new InvalidArgumentException('无效编号');
    }
    $id = (int)$value;
    if (!$allowZero && $id < 1) throw new InvalidArgumentException('无效编号');
    return $id;
}
function libraryQuery($sql, $params = array())
{
    global $DB;
    $stmt = $DB->query($sql, $params);
    if ($stmt === false) throw new RuntimeException('文件库数据库操作失败，请确认已运行迁移');
    return $stmt;
}
function libraryExec($sql, $params = array())
{
    global $DB;
    if ($DB->exec($sql, $params) === false) throw new RuntimeException('文件库数据库操作失败');
}
function libraryMeta($fileId)
{
    $row = libraryQuery('SELECT * FROM pre_file_meta WHERE file_id=:id', array(':id'=>(int)$fileId))->fetch(PDO::FETCH_ASSOC);
    return $row ?: array('folder_id'=>0, 'private'=>0, 'deleted_at'=>null, 'purged_at'=>null);
}
/** false on any database error: migration absence must never expose private data. */
function libraryCanAccess($row, $shareToken = null)
{
    if (!$row || empty($row['id']) || !empty($row['block'])) return false;
    try {
        $meta = libraryMeta($row['id']);
        if (!empty($meta['deleted_at']) || !empty($meta['purged_at'])) return false;
        // Supplying an invalid token always fails, including for public files/owners.
        if ($shareToken !== null) {
            if (!is_string($shareToken) || !preg_match('/^[a-f0-9]{64}$/D', $shareToken)) return false;
            $share = libraryQuery('SELECT token FROM pre_file_shares WHERE token=:token AND file_id=:id AND uid=:uid AND revoked=0 AND (expires_at IS NULL OR expires_at>NOW())', array(':token'=>hash('sha256', $shareToken), ':id'=>(int)$row['id'], ':uid'=>(int)$row['uid']))->fetch(PDO::FETCH_ASSOC);
            if (!$share) return false;
            // Access accounting is best effort and is not an authorization condition.
            global $DB;
            $DB->exec('UPDATE pre_file_shares SET lastaccess=NOW() WHERE token=:token', array(':token'=>$share['token']));
            return true;
        }
        return empty($meta['private']) || (libraryUid() > 0 && libraryUid() === (int)$row['uid']);
    } catch (Exception $e) { return false; }
}
/** SQL predicate, no JOIN required. $alias is a trusted table alias, never user input. */
function libraryWhereVisible($mine = false, $alias = '')
{
    if ($alias !== '' && !preg_match('/^[a-zA-Z_][a-zA-Z0-9_]*$/D', $alias)) throw new InvalidArgumentException('无效表别名');
    $f = $alias === '' ? 'pre_file' : $alias;
    $base = "NOT EXISTS (SELECT 1 FROM pre_file_meta lm WHERE lm.file_id={$f}.id AND (lm.deleted_at IS NOT NULL OR lm.purged_at IS NOT NULL";
    if (!$mine) $base .= ' OR lm.private=1';
    $base .= '))';
    if ($mine) return libraryUid() ? $base.' AND '.$f.'.uid='.libraryUid() : '1=0';
    return $base.' AND '.$f.'.hide=0 AND '.$f.'.block=0';
}
function libraryValidateFolder($folder, $uid = null)
{
    $folder = libraryInt($folder);
    $owner = libraryUid();
    if ($uid !== null && (int)$uid !== $owner) throw new RuntimeException('用户认证不匹配');
    if (!$folder) return 0;
    if (!$owner || !libraryQuery('SELECT id FROM pre_file_folders WHERE id=:id AND uid=:uid', array(':id'=>$folder, ':uid'=>$owner))->fetch(PDO::FETCH_ASSOC)) throw new InvalidArgumentException('文件夹不存在');
    return $folder;
}
/** Call inside upload's transaction, after pre_file INSERT and before commit.
 * Anonymous uploads may only use uid=0, folder=0, private=0. Never use on dedup hits.
 */
function libraryApplyUpload($fileId, $uid, $folder = 0, $private = 0)
{
    $uid = libraryInt($uid);
    $private = libraryInt($private);
    if ($uid !== libraryUid() || $private > 1 || (!$uid && $private)) throw new InvalidArgumentException('无效上传归属或权限');
    if ($uid) libraryQuery('SELECT uid FROM pre_user WHERE uid=:uid FOR UPDATE', array(':uid'=>$uid));
    $folder = libraryValidateFolder($folder, $uid);
    $row = libraryQuery('SELECT id FROM pre_file WHERE id=:id AND uid=:uid FOR UPDATE', array(':id'=>libraryInt($fileId, false), ':uid'=>$uid))->fetch(PDO::FETCH_ASSOC);
    if (!$row) throw new RuntimeException('文件不存在或无权修改');
    $meta = libraryMeta($fileId);
    if ($meta['deleted_at'] || $meta['purged_at']) throw new RuntimeException('不能重新激活已删除文件');
    libraryExec('INSERT INTO pre_file_meta (file_id,folder_id,private) VALUES (:id,:folder,:private) ON DUPLICATE KEY UPDATE folder_id=VALUES(folder_id),private=VALUES(private)', array(':id'=>(int)$fileId, ':folder'=>$folder, ':private'=>$private));
    return true;
}
function libraryParseIds($value)
{
    if (is_string($value)) {
        $trim = trim($value);
        $value = substr($trim, 0, 1) === '[' ? json_decode($trim, true) : explode(',', $trim);
    }
    if (!is_array($value) || count($value) < 1 || count($value) > 100 || array_keys($value) !== range(0, count($value)-1)) throw new InvalidArgumentException('请选择1至100个文件');
    $ids = array();
    foreach ($value as $id) $ids[] = libraryInt($id, false);
    $ids = array_values(array_unique($ids));
    sort($ids, SORT_NUMERIC);
    return $ids;
}
/** Origin includes scheme and effective port. Missing provenance requires a session CSRF token. */
function librarySameOrigin($source, $target)
{
    if (!is_string($source) || !is_string($target)) return false;
    $a = parse_url($source); $b = parse_url($target);
    if (!$a || !$b || isset($a['user']) || isset($a['pass'])) return false;
    foreach (array($a, $b) as $p) if (empty($p['host']) || empty($p['scheme']) || !in_array(strtolower($p['scheme']), array('http','https'), true)) return false;
    $ap = isset($a['port']) ? $a['port'] : (strtolower($a['scheme']) === 'https' ? 443 : 80);
    $bp = isset($b['port']) ? $b['port'] : (strtolower($b['scheme']) === 'https' ? 443 : 80);
    return strtolower($a['scheme']) === strtolower($b['scheme']) && strtolower($a['host']) === strtolower($b['host']) && $ap === $bp;
}
function libraryMutationAllowed($input)
{
    global $siteurl;
    if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') return false;
    if (isset($_SERVER['HTTP_ORIGIN'])) return librarySameOrigin($_SERVER['HTTP_ORIGIN'], $siteurl);
    if (isset($_SERVER['HTTP_REFERER'])) return librarySameOrigin($_SERVER['HTTP_REFERER'], $siteurl);
    $token = $_SERVER['HTTP_X_CSRF_TOKEN'] ?? ($input['csrf_token'] ?? null);
    return is_string($token) && !empty($_SESSION['csrf_token']) && hash_equals((string)$_SESSION['csrf_token'], $token);
}
function libraryFileData($row)
{
    $deleted = $row['deleted_at'] ?? null;
    $remaining = $deleted ? max(0, (int)ceil((strtotime($deleted) + 30*86400 - time()) / 86400)) : null;
    $hash = rawurlencode($row['hash']); $type = rawurlencode($row['type']);
    $down = 'down.php/'.$hash.'.'.$type;
    if (!empty($row['pwd'])) $down .= '&'.rawurlencode($row['pwd']);
    return array('id'=>(int)$row['id'], 'hash'=>$row['hash'], 'name'=>$row['name'], 'type'=>$row['type'], 'size'=>(int)$row['size'], 'folder_id'=>(int)($row['folder_id'] ?? 0), 'deleted_at'=>$deleted, 'private'=>(int)($row['private'] ?? 0), 'remaining_days'=>$remaining, 'down'=>$down, 'view'=>'view.php/'.$hash.'.'.$type);
}
