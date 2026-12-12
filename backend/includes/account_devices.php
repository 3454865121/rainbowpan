<?php
// All device writes except the throttled heartbeat serialize on pre_user first.
function accountDevicesVerify($uid, $deviceId, $token, $touch = false, $lock = false) {
    global $DB;
    if ($deviceId === null) return true; // Three-field cookies retain epoch compatibility.
    if (!is_string($deviceId) || !preg_match('/^[a-f0-9]{32}$/D', $deviceId) || !is_string($token)) return false;
    $row = $DB->getRow('SELECT token_hash,last_seen,revoked FROM pre_account_devices WHERE id=:id AND uid=:uid'.($lock ? ' FOR UPDATE' : ''), [':id' => $deviceId, ':uid' => $uid]);
    if (!$row || (int)$row['revoked'] !== 0 || !hash_equals($row['token_hash'], hash('sha256', $token))) return false;
    if ($touch && (int)$row['last_seen'] <= time() - 300) {
        // Conditional write also prevents concurrent requests from amplifying writes.
        $DB->exec('UPDATE pre_account_devices SET last_seen=:now WHERE id=:id AND uid=:uid AND revoked=0 AND last_seen<=:threshold', [':now' => time(), ':id' => $deviceId, ':uid' => $uid, ':threshold' => time() - 300]);
    }
    return true;
}

function accountDevicesCreate($uid, $id, $token, $now) {
    global $DB, $clientip;
    $ua = (string)($_SERVER['HTTP_USER_AGENT'] ?? '');
    // Truncate valid UTF-8 by characters; malformed agents remain safely displayable.
    $ua = htmlspecialchars_decode(htmlspecialchars($ua, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8'), ENT_QUOTES);
    preg_match('/^.{0,512}/us', $ua, $match);
    return $DB->exec('INSERT INTO pre_account_devices (id,uid,token_hash,user_agent,ip,created,last_seen,revoked) VALUES (:id,:uid,:hash,:ua,:ip,:created,:seen,0)', [
        ':id' => $id, ':uid' => $uid, ':hash' => hash('sha256', $token), ':ua' => $match[0] ?? '',
        ':ip' => substr((string)($clientip ?? ($_SERVER['REMOTE_ADDR'] ?? '')), 0, 45), ':created' => $now, ':seen' => $now,
    ]) !== false;
}

function accountDevicesDispatch($action, $data = []) {
    global $DB, $userrow, $islogin2, $accountTokenVersion, $accountDeviceId, $accountDeviceToken;
    if (!in_array($action, ['devices', 'revoke_device', 'revoke_other_devices', 'revoke_all_devices'], true)) return;
    $method = $action === 'devices' ? 'GET' : 'POST';
    if (($_SERVER['REQUEST_METHOD'] ?? '') !== $method) {
        http_response_code(405); emailAuthRespond(-1, '请求方法无效');
    }
    if (empty($islogin2) || empty($userrow)) {
        http_response_code(401); emailAuthRespond(-1, '请先登录');
    }
    $transaction = false;
    try {
        if (!$DB->beginTransaction()) throw new RuntimeException('服务暂不可用，请稍后重试');
        $transaction = true;
        $uid = (int)$userrow['uid'];
        $owner = $DB->getRow('SELECT uid,type,openid,enable FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid' => $uid]);
        $version = accountSecurityVersion($uid);
        if (!$owner || (int)$owner['enable'] !== 1 || $version === null || (string)$version !== (string)$accountTokenVersion ||
            $owner['type'] !== $userrow['type'] || $owner['openid'] !== $userrow['openid'] ||
            !accountDevicesVerify($uid, $accountDeviceId, $accountDeviceToken, false, true)) {
            http_response_code(401);
            throw new InvalidArgumentException('登录状态已失效，请重新登录');
        }
        $extra = ['logout' => false];
        $message = 'ok';
        if ($action === 'devices') {
            $rows = $DB->getAll('SELECT id,user_agent,ip,created,last_seen,revoked FROM pre_account_devices WHERE uid=:uid AND revoked=0 ORDER BY last_seen DESC,id', [':uid' => $uid]);
            if ($rows === false) throw new RuntimeException('设备迁移尚未完成或服务不可用');
            foreach ($rows as &$row) {
                $row['current'] = $accountDeviceId !== null && $row['id'] === $accountDeviceId;
                $row['created'] = (int)$row['created'];
                $row['last_seen'] = (int)$row['last_seen'];
                $row['revoked'] = (bool)$row['revoked'];
            }
            unset($row);
            $extra = ['devices' => $rows, 'legacy_current' => $accountDeviceId === null,
                'legacy_sessions_require_revoke_all' => true, 'legacy_sessions_note' => '旧会话无法逐个列出或撤销，请使用退出全部设备撤销旧会话'];
        } elseif ($action === 'revoke_all_devices') {
            if (!accountSecurityRevoke($uid)) throw new RuntimeException('会话撤销失败，请稍后重试');
            $extra['logout'] = true;
            $message = '已退出全部设备和旧会话';
        } else {
            $params = [':uid' => $uid];
            $sql = 'UPDATE pre_account_devices SET revoked=1 WHERE uid=:uid AND revoked=0';
            if ($action === 'revoke_device') {
                $target = $data['device_id'] ?? null;
                if (!is_string($target) || !preg_match('/^[a-f0-9]{32}$/D', $target)) throw new InvalidArgumentException('设备编号无效');
                // Scope both lookup and mutation to the authenticated UID; never trust input UID.
                if (!$DB->getRow('SELECT id FROM pre_account_devices WHERE id=:id AND uid=:uid FOR UPDATE', [':id' => $target, ':uid' => $uid])) throw new InvalidArgumentException('设备不存在');
                $sql .= ' AND id=:id'; $params[':id'] = $target;
                $extra['logout'] = $target === $accountDeviceId;
                $message = '设备已退出';
            } else {
                if ($accountDeviceId !== null) { $sql .= ' AND id<>:id'; $params[':id'] = $accountDeviceId; }
                $extra['legacy_sessions_require_revoke_all'] = true;
                $message = '其他已登记设备已退出；旧会话请使用退出全部设备撤销';
            }
            if ($DB->exec($sql, $params) === false) throw new RuntimeException('设备撤销失败，请稍后重试');
        }
        if (!$DB->commit()) throw new RuntimeException('服务暂不可用，请稍后重试');
        $transaction = false;
        if (!empty($extra['logout'])) {
            accountSecurityCookie('', time() - 3600);
            unset($_COOKIE['user_token']);
        }
        emailAuthRespond(0, $message, $extra);
    } catch (Throwable $e) {
        if ($transaction && $DB->db->inTransaction()) $DB->rollBack();
        emailAuthRespond(-1, $e instanceof InvalidArgumentException || $e instanceof RuntimeException ? $e->getMessage() : '服务暂不可用，请稍后重试');
    }
}
