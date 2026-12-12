<?php
/**
 * 阿里云 OSS 直传。
 *
 * act=oss_sign   取上传签名（GET）
 *   参数：name 文件名，hash 整文件 MD5，size 字节数
 *   返回：{code, url, key, post:{...}}  —— 用 post 里的字段 POST multipart 到 url
 *
 * act=oss_commit 直传完成后登记（POST JSON）
 *   参数：hash, name, size, show, ispwd, pwd
 *   校验 OSS 上 file/<hash> 存在且大小一致后写入 pre_file
 */
$nosession = true;
$nosecu = true;
include("./includes/common.php");
require_once SYSTEM_ROOT . 'file_library.php';

header('Content-Type: application/json; charset=UTF-8');
header('Cache-Control: no-store');

function resp($d)
{
    echo json_encode($d, JSON_UNESCAPED_UNICODE);
    exit;
}

if (($conf['storage'] ?? '') !== 'oss') {
    resp(['code' => -1, 'msg' => '未开启 OSS']);
}

$uid = libraryUid();
if (!$uid) {
    resp(['code' => 401, 'msg' => '请先登录']);
}

/** 构造 OSS 存储对象 */
function ossStor()
{
    global $conf;
    $cfg = [
        'accessKeyId' => $conf['oss_ak'],
        'accessKeySecret' => $conf['oss_sk'],
        'endpoint' => $conf['oss_endpoint'],
        'bucket' => $conf['oss_bucket'],
    ];
    return new \lib\Storage\Oss($cfg);
}

$act = $_GET['act'] ?? '';
if (empty($act)) {
    $act = $input_act = '';
}

// 允许 JSON 体
$json = [];
if (($_SERVER['REQUEST_METHOD'] ?? 'GET') === 'POST'
    && stripos($_SERVER['CONTENT_TYPE'] ?? '', 'application/json') === 0) {
    $raw = file_get_contents('php://input', false, null, 0, 8193);
    $json = json_decode($raw, true);
    if (!is_array($json)) {
        resp(['code' => -1, 'msg' => '请求格式错误']);
    }
    if (isset($json['act'])) {
        $act = $json['act'];
    }
}

// ───────── 取签名 ─────────
if ($act === 'oss_sign') {
    $name = isset($_GET['name']) ? trim($_GET['name']) : '';
    $hash = isset($_GET['hash']) ? trim($_GET['hash']) : '';
    $size = isset($_GET['size']) ? intval($_GET['size']) : 0;

    if ($name === '') {
        resp(['code' => -1, 'msg' => '缺少文件名']);
    }
    if (!preg_match('/^[0-9a-z]{32}$/i', $hash)) {
        resp(['code' => -1, 'msg' => '缺少有效的文件校验值']);
    }
    if ($size <= 0) {
        resp(['code' => -1, 'msg' => '缺少文件大小']);
    }

    $name = str_replace(['/', '\\', ':', '*', '?', '"', '<', '>', '|'], '', $name);
    $ext = get_file_ext($name);

    // 类型与文件名过滤
    if (!empty($conf['type_block'])) {
        if (in_array($ext, explode('|', $conf['type_block']))) {
            resp(['code' => -1, 'msg' => '不支持上传该格式文件']);
        }
    }
    if (!empty($conf['name_block'])) {
        foreach (explode('|', $conf['name_block']) as $w) {
            if ($w !== '' && strpos($name, $w) !== false) {
                resp(['code' => -1, 'msg' => '文件名包含被屏蔽的关键词']);
            }
        }
    }
    $limit = intval($conf['upload_size'] ?? 0);
    if ($limit > 0 && $size > $limit * 1024 * 1024) {
        resp(['code' => -1, 'msg' => '文件超过站点限制 ' . $limit . 'MB']);
    }

    // 秒传：OSS 上已有同 hash 对象
    $stor = ossStor();
    if ($stor->exists($hash)) {
        $info = $stor->getinfo($hash);
        if ($info && (int)$info['length'] === $size) {
            resp(['code' => 1, 'msg' => '文件已存在，可直接登记', 'hash' => $hash]);
        }
    }

    // key 用整文件 MD5，与分块上传保持一致的存储路径 file/<hash>
    $param = $stor->getUploadParam($hash, $name, max($size, 1));
    // 把签名表单字段平铺到顶层，App 端不必解析嵌套对象
    $out = [
        'code' => 0,
        'url' => $param['url'],
        'key' => $hash,
        'ext' => $ext,
        'fields' => array_keys($param['post']),
    ];
    foreach ($param['post'] as $k => $v) {
        $out['f_' . $k] = $v;
    }
    resp($out);
}

// ───────── 直传完成登记 ─────────
if ($act === 'oss_commit') {
    $hash = isset($json['hash']) ? trim((string)$json['hash']) : '';
    $name = isset($json['name']) ? trim((string)$json['name']) : '';
    $size = isset($json['size']) ? intval($json['size']) : 0;
    $hide = (isset($json['show']) && (int)$json['show'] === 1) ? 0 : 1;
    $ispwd = isset($json['ispwd']) && (int)$json['ispwd'] === 1;
    $pwd = $ispwd && isset($json['pwd']) ? trim((string)$json['pwd']) : '';

    if (!preg_match('/^[0-9a-z]{32}$/i', $hash)) {
        resp(['code' => -1, 'msg' => '无效的文件校验值']);
    }
    if ($name === '' || $size <= 0) {
        resp(['code' => -1, 'msg' => '缺少文件名或大小']);
    }
    if ($ispwd) {
        if ($pwd === '' || !preg_match('/^[a-zA-Z0-9]{1,32}$/', $pwd)) {
            resp(['code' => -1, 'msg' => '密码只能为字母和数字，最多32位']);
        }
    }

    $name = str_replace(['/', '\\', ':', '*', '?', '"', '<', '>', '|'], '', $name);
    $ext = get_file_ext($name);

    // 确认 OSS 上真的有这个对象，且大小一致
    $stor = ossStor();
    if (!$stor->exists($hash)) {
        resp(['code' => -1, 'msg' => '服务器上未找到已上传的文件，请重试']);
    }
    $info = $stor->getinfo($hash);
    if (!$info || (int)$info['length'] !== $size) {
        resp(['code' => -1, 'msg' => '文件大小校验失败']);
    }

    // 已有记录 → 秒传
    $row = $DB->getRow("SELECT * FROM `pre_file` WHERE `hash`=:hash", [':hash' => $hash]);
    if ($row) {
        $meta = libraryMeta($row['id']);
        if ($meta['deleted_at'] || $meta['purged_at'] || !libraryCanAccess($row)
            || (!empty($row['pwd']) && !(libraryUid() > 0 && libraryUid() === (int)$row['uid']))) {
            resp(['code' => -1, 'msg' => '相同内容已存在但当前不可用']);
        }
        resp([
            'code' => 1,
            'msg' => '文件已存在',
            'exists' => 1,
            'hash' => $hash,
            'name' => $name,
            'size' => $size,
            'type' => $ext,
            'id' => (int)$row['id'],
        ]);
    }

    if (!$DB->beginTransaction()) {
        resp(['code' => -1, 'msg' => '服务暂不可用']);
    }
    if (libraryUid()) {
        libraryQuery('SELECT uid FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid' => libraryUid()]);
    }
    $ok = $DB->exec(
        "INSERT INTO `pre_file` (`name`,`type`,`size`,`hash`,`addtime`,`ip`,`hide`,`pwd`,`uid`)
         VALUES (:name,:type,:size,:hash,NOW(),:ip,:hide,:pwd,:uid)",
        [
            ':name' => $name,
            ':type' => $ext,
            ':size' => $size,
            ':hash' => $hash,
            ':ip' => $clientip,
            ':hide' => $hide,
            ':pwd' => $ispwd ? $pwd : null,
            ':uid' => $uid,
        ]
    );
    if (!$ok) {
        $DB->rollBack();
        resp(['code' => -1, 'msg' => '上传记录保存失败']);
    }
    $id = (int)$DB->lastInsertId();

    try {
        libraryApplyUpload($id, libraryUid(), 0, 0);
        if (!$DB->commit()) {
            throw new RuntimeException('commit');
        }
    } catch (Throwable $e) {
        if ($DB->db->inTransaction()) {
            $DB->rollBack();
        }
        resp(['code' => -1, 'msg' => '上传记录保存失败，请重试']);
    }

    $type_image = explode('|', (string)($conf['type_image'] ?? ''));
    $type_video = explode('|', (string)($conf['type_video'] ?? ''));
    if (!empty($conf['green_check']) && $conf['green_check'] > 0 && in_array($ext, $type_image)) {
        if (function_exists('checkImage') && checkImage($hash, $ext)) {
            $DB->exec("UPDATE `pre_file` SET `block`=1 WHERE `id`=" . $id);
        }
    }
    if (!empty($conf['videoreview']) && (int)$conf['videoreview'] === 1 && in_array($ext, $type_video)) {
        $DB->exec("UPDATE `pre_file` SET `block`=2 WHERE `id`=" . $id);
    }

    resp([
        'code' => 1,
        'msg' => '文件上传成功！',
        'exists' => 0,
        'hash' => $hash,
        'name' => $name,
        'size' => $size,
        'type' => $ext,
        'id' => $id,
    ]);
}

resp(['code' => -4, 'msg' => 'No Act']);