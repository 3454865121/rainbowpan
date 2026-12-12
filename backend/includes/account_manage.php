<?php
// Account maintenance is deliberately independent of the registration switch.
function accountManageString($data, $key) {
    $value = $data[$key] ?? '';
    if (!is_string($value) || strpos($value, "\0") !== false) throw new InvalidArgumentException('请求字段格式无效');
    return $value;
}
function accountManagePassword($password) {
    if (strlen($password) < 8 || strlen($password) > 72) throw new InvalidArgumentException('密码长度须为8至72个字节');
}
function accountManageExec($sql, $params) {
    global $DB;
    if ($DB->exec($sql, $params) === false) throw new RuntimeException('服务暂不可用，邮箱也可能已被使用，请稍后重试');
}
// All actions have independent IP and identity limits. Sends share a destination
// bucket across purposes, so resetting/rebinding cannot bypass mail cooldowns.
function accountManageLimit($action, $identity, $destination = null) {
    global $DB;
    $now = time();
    $buckets = [
        ['manage-ip|'.($_SERVER['REMOTE_ADDR'] ?? 'unknown'), 60, 0],
        ['manage|'.$action.'|'.$identity, 12, 0],
    ];
    if ($destination !== null) $buckets[] = ['manage-mail|'.$destination, 5, 60];
    foreach ($buckets as &$bucket) $bucket[0] = hash_hmac('sha256', $bucket[0], SYS_KEY);
    unset($bucket);
    usort($buckets, function($a, $b) { return strcmp($a[0], $b[0]); });
    if (!$DB->beginTransaction()) throw new RuntimeException('服务暂不可用，请稍后重试');
    try {
        foreach ($buckets as $bucket) {
            accountManageExec('INSERT IGNORE INTO pre_email_auth_limits (bucket,window_start,send_count,last_sent) VALUES (:bucket,:now,0,0)', [':bucket' => $bucket[0], ':now' => $now]);
            $row = $DB->getRow('SELECT window_start,send_count,last_sent FROM pre_email_auth_limits WHERE bucket=:bucket FOR UPDATE', [':bucket' => $bucket[0]]);
            if (!$row) throw new RuntimeException('服务暂不可用，请稍后重试');
            $fresh = $now - (int)$row['window_start'] >= 3600 || (int)$row['window_start'] > $now;
            $count = $fresh ? 0 : (int)$row['send_count'];
            $last = $fresh ? 0 : (int)$row['last_sent'];
            if ($count >= $bucket[1] || ($bucket[2] && $last > $now - $bucket[2])) throw new InvalidArgumentException('请求过于频繁，请稍后重试');
            accountManageExec('UPDATE pre_email_auth_limits SET window_start=:window,send_count=:count,last_sent=:now WHERE bucket=:bucket', [':window' => $fresh ? $now : $row['window_start'], ':count' => $count + 1, ':now' => $now, ':bucket' => $bucket[0]]);
        }
        if (!$DB->commit()) throw new RuntimeException('服务暂不可用，请稍后重试');
    } catch (Throwable $e) {
        if ($DB->db->inTransaction()) $DB->rollBack();
        throw $e;
    }
}
function accountManageCodeHash($purpose, $uid, $email, $code) {
    return hash_hmac('sha256', json_encode([$purpose, (string)$uid, $email, $code]), SYS_KEY);
}
// Caller locks owner first. A failed check is committed (never rolled back), so
// code attempts survive errors and simultaneous guesses are serialized.
function accountManageCheckCode($purpose, $uid, $email, $code) {
    global $DB;
    $params = [':purpose' => $purpose, ':uid' => $uid, ':email' => $email];
    $stmt = $DB->query('SELECT code_hash,expires_at,attempts FROM pre_account_security_codes WHERE purpose=:purpose AND uid=:uid AND email=:email FOR UPDATE', $params);
    if (!$stmt) throw new RuntimeException('服务暂不可用，请稍后重试');
    $row = $stmt->fetch(PDO::FETCH_ASSOC);
    $valid = $row && (int)$row['expires_at'] > time() && (int)$row['attempts'] < 5 && preg_match('/^\d{6}$/D', $code) && hash_equals($row['code_hash'], accountManageCodeHash($purpose, $uid, $email, $code));
    if ($valid) return true;
    if ($row) accountManageExec('UPDATE pre_account_security_codes SET attempts=LEAST(attempts+1,5) WHERE purpose=:purpose AND uid=:uid AND email=:email', $params);
    if (!$DB->commit()) throw new RuntimeException('服务暂不可用，请稍后重试');
    emailAuthRespond(-1, '验证码无效或已过期');
}
function accountManageStoreCode($purpose, $uid, $email, $code) {
    $hash = accountManageCodeHash($purpose, $uid, $email, $code);
    accountManageExec('INSERT INTO pre_account_security_codes (purpose,uid,email,code_hash,expires_at,attempts) VALUES (:purpose,:uid,:email,:hash,:expires,0) ON DUPLICATE KEY UPDATE code_hash=VALUES(code_hash),expires_at=VALUES(expires_at),attempts=0', [':purpose' => $purpose, ':uid' => $uid, ':email' => $email, ':hash' => $hash, ':expires' => time() + 600]);
    return $hash;
}
function accountManageDispatch($action, $data, $smtp) {
    global $DB, $userrow, $islogin2, $accountTokenVersion, $accountDeviceId, $accountDeviceToken;
    $actions = ['send_reset_code', 'reset_password', 'change_password', 'send_rebind_old_code', 'send_rebind_new_code', 'rebind_email', 'delete_account'];
    if (!in_array($action, $actions, true)) return;
    $transaction = false;
    try {
        $reset = in_array($action, ['send_reset_code', 'reset_password'], true);
        $send = in_array($action, ['send_reset_code', 'send_rebind_old_code', 'send_rebind_new_code'], true);
        if (!$reset && (empty($islogin2) || empty($userrow))) { http_response_code(401); emailAuthRespond(-1, '请先登录'); }
        if ($reset || strpos($action, 'rebind') !== false) {
            if (!emailSettingsReady($smtp)) throw new InvalidArgumentException('邮箱服务尚未配置完成，请联系管理员');
        }
        $email = '';
        if ($reset || in_array($action, ['send_rebind_new_code', 'rebind_email'], true)) {
            $email = strtolower(trim(accountManageString($data, 'email')));
            if (!emailAuthValidEmail($email)) throw new InvalidArgumentException('仅支持有效的@qq.com邮箱地址');
        }
        $uid = $reset ? 0 : (int)$userrow['uid'];
        $destination = $send && $email !== '' ? $email : null;
        // Bound destination is looked up for old-code sending; revalidated under lock.
        if ($action === 'send_rebind_old_code') {
            $bound = $DB->getRow('SELECT email FROM pre_email_accounts WHERE uid=:uid', [':uid' => $uid]);
            $destination = $bound ? $bound['email'] : null;
        }
        accountManageLimit($action, $reset ? $email : (string)$uid, $destination);
        if ($reset) {
            $bound = $DB->getRow('SELECT uid FROM pre_email_accounts WHERE email=:email', [':email' => $email]);
            $uid = $bound ? (int)$bound['uid'] : 0;
        }
        if (!$DB->beginTransaction()) throw new RuntimeException('服务暂不可用，请稍后重试');
        $transaction = true;
        $owner = $DB->getRow('SELECT uid,type,openid,enable FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid' => $uid]);
        $version = accountSecurityVersion($uid);
        if ($version === null) throw new RuntimeException('账号安全迁移尚未完成或服务不可用');
        $credential = $DB->getRow('SELECT email,password_hash FROM pre_email_accounts WHERE uid=:uid FOR UPDATE', [':uid' => $uid]);
        $active = $owner && (int)$owner['enable'] === 1 && $credential && (!$reset || $credential['email'] === $email);
        if (!$active) {
            $DB->rollBack(); $transaction = false;
            if ($action === 'send_reset_code') emailAuthRespond(0, '如果该邮箱可找回，验证码邮件已发送');
            throw new InvalidArgumentException($reset ? '验证码无效或已过期' : (!$credential ? '请先绑定邮箱后再操作' : '当前账号不可用'));
        }
        if (!$reset && ((string)$version !== (string)$accountTokenVersion || !accountDevicesVerify($uid, $accountDeviceId, $accountDeviceToken, false, true))) throw new InvalidArgumentException('登录状态已失效，请重新登录');
        $oldEmail = $credential['email'];
        if ($action === 'send_reset_code' || $action === 'send_rebind_old_code' || $action === 'send_rebind_new_code') {
            $purpose = $action === 'send_reset_code' ? 'reset' : ($action === 'send_rebind_old_code' ? 'rebind_old' : 'rebind_new');
            if ($action === 'send_rebind_new_code') accountManageCheckCode('rebind_old', $uid, $oldEmail, accountManageString($data, 'old_code'));
            $recipient = $action === 'send_rebind_old_code' ? $oldEmail : $email;
            if ($purpose === 'rebind_new') {
                if ($recipient === $oldEmail) throw new InvalidArgumentException('新邮箱不能与当前邮箱相同');
                if ($DB->getRow('SELECT uid FROM pre_email_accounts WHERE email=:email', [':email' => $recipient])) throw new InvalidArgumentException('此邮箱已被使用');
            }
            $code = str_pad((string)random_int(0, 999999), 6, '0', STR_PAD_LEFT);
            $hash = accountManageStoreCode($purpose, $uid, $recipient, $code);
            if (!$DB->commit()) throw new RuntimeException('服务暂不可用，请稍后重试');
            $transaction = false;
            $smtp['enabled'] = true;
            if (!emailAuthSendCode($smtp, $recipient, $code, false)) {
                $DB->exec('DELETE FROM pre_account_security_codes WHERE purpose=:purpose AND uid=:uid AND email=:email AND code_hash=:hash', [':purpose' => $purpose, ':uid' => $uid, ':email' => $recipient, ':hash' => $hash]);
                if (!$reset) throw new RuntimeException('邮件发送失败，请稍后重试');
                // Reset responses never disclose whether an active mailbox exists.
            }
            emailAuthRespond(0, $reset ? '如果该邮箱可找回，验证码邮件已发送' : '验证码已发送，请查收QQ邮箱');
        }
        $password = accountManageString($data, 'password');
        if ($action === 'change_password' || $action === 'delete_account') {
            $oldPassword = $action === 'delete_account' ? $password : accountManageString($data, 'old_password');
            if ($oldPassword === '' || strlen($oldPassword) > 4096 || !password_verify($oldPassword, $credential['password_hash'])) throw new InvalidArgumentException('当前密码错误');
        }
        if ($action === 'delete_account') {
            if (accountManageString($data, 'confirm') !== '注销账号') throw new InvalidArgumentException('请输入“注销账号”明确确认');
            accountManageExec('UPDATE pre_user SET enable=0 WHERE uid=:uid', [':uid' => $uid]);
            accountManageExec('DELETE FROM pre_email_accounts WHERE uid=:uid', [':uid' => $uid]);
        } else {
            accountManagePassword($password);
            if ($action === 'reset_password') accountManageCheckCode('reset', $uid, $email, accountManageString($data, 'verify_code'));
            if ($action === 'rebind_email') {
                accountManageCheckCode('rebind_old', $uid, $oldEmail, accountManageString($data, 'old_code'));
                accountManageCheckCode('rebind_new', $uid, $email, accountManageString($data, 'verify_code'));
                if ($email === $oldEmail || $DB->getRow('SELECT uid FROM pre_email_accounts WHERE email=:email', [':email' => $email])) throw new InvalidArgumentException('新邮箱与当前邮箱相同或已被使用');
                accountManageExec('UPDATE pre_email_accounts SET email=:email WHERE uid=:uid', [':email' => $email, ':uid' => $uid]);
                if ($owner['type'] === 'email') accountManageExec('UPDATE pre_user SET openid=:email WHERE uid=:uid', [':email' => $email, ':uid' => $uid]);
            }
            $passwordHash = password_hash($password, PASSWORD_DEFAULT);
            if (!$passwordHash) throw new RuntimeException('密码设置失败');
            accountManageExec('UPDATE pre_email_accounts SET password_hash=:hash WHERE uid=:uid', [':hash' => $passwordHash, ':uid' => $uid]);
        }
        if (!accountSecurityRevoke($uid)) throw new RuntimeException('会话撤销失败，请稍后重试');
        if (!$DB->commit()) throw new RuntimeException('服务暂不可用，请稍后重试');
        $transaction = false;
        accountSecurityCookie('', time() - 3600);
        unset($_COOKIE['user_token']);
        $messages = ['reset_password' => '密码已重置，请重新登录', 'change_password' => '密码已修改，请重新登录', 'rebind_email' => '邮箱已换绑并设置新密码，请重新登录', 'delete_account' => '账号已注销停用，原有文件及归属保留'];
        emailAuthRespond(0, $messages[$action], ['logout' => true]);
    } catch (Throwable $e) {
        if ($transaction && $DB->db->inTransaction()) $DB->rollBack();
        emailAuthRespond(-1, $e instanceof InvalidArgumentException || $e instanceof RuntimeException ? $e->getMessage() : '服务暂不可用，请稍后重试');
    }
}
