<?php
require_once __DIR__.'/account_devices.php';
// Shared by cookie verification, OAuth/email issuance and account maintenance.
function accountSecurityVersion($uid) {
    global $DB;
    $stmt = $DB->query('SELECT token_version FROM pre_account_security WHERE uid=:uid', [':uid' => $uid]);
    if (!$stmt) return null; // Missing migration/database failure must fail closed.
    $row = $stmt->fetch(PDO::FETCH_ASSOC);
    return $row ? (string)$row['token_version'] : '0';
}

function accountSecuritySignature($uid, $type, $openid, $version) {
    global $password_hash;
    if ((string)$version === '0') return md5($type.$openid.$password_hash);
    return hash_hmac('sha256', json_encode([(string)$uid, (string)$type, (string)$openid, (string)$version]), SYS_KEY);
}

function accountSecurityCookie($token, $expires) {
    setcookie('user_token', $token, ['expires' => $expires, 'path' => '/',
        'secure' => is_https(), 'httponly' => true, 'samesite' => 'Lax']);
}

// Re-read the account under its common serialization lock. A password verified
// before this lock may have changed, so email login also passes its observed hash.
function accountSecurityIssueToken($uid, $type, $openid, $observedPasswordHash = null) {
    global $DB;
    if (!$DB->beginTransaction()) return false;
    $owner = $DB->getRow('SELECT uid,type,openid,enable FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid' => $uid]);
    $version = accountSecurityVersion($uid);
    $valid = $owner && (int)$owner['enable'] === 1 && $owner['type'] === $type && $owner['openid'] === $openid && $version !== null;
    if ($valid && $observedPasswordHash !== null) {
        $credential = $DB->getRow('SELECT password_hash FROM pre_email_accounts WHERE uid=:uid FOR UPDATE', [':uid' => $uid]);
        $valid = $credential && hash_equals($credential['password_hash'], $observedPasswordHash);
    }
    if (!$valid) { $DB->rollBack(); return false; }
    $now = time();
    $expires = $now + 2592000;
    $sid = accountSecuritySignature($uid, $type, $openid, $version);
    try {
        $deviceId = bin2hex(random_bytes(16));
        $token = authcode("{$uid}\t{$sid}\t{$expires}\t{$deviceId}", 'ENCODE', SYS_KEY);
        if (!$token || !accountDevicesCreate($uid, $deviceId, $token, $now)) { $DB->rollBack(); return false; }
        if (!$DB->commit()) {
            if ($DB->db->inTransaction()) $DB->rollBack();
            return false;
        }
    } catch (Throwable $e) {
        if ($DB->db->inTransaction()) $DB->rollBack();
        return false;
    }
    accountSecurityCookie($token, $expires);
    return $token;
}

// Caller holds pre_user's row lock and must commit this with the credential edit.
function accountSecurityRevoke($uid) {
    global $DB;
    return $DB->exec('INSERT INTO pre_account_security (uid,token_version) VALUES (:uid,1) ON DUPLICATE KEY UPDATE token_version=token_version+1', [':uid' => $uid]) !== false &&
        $DB->exec('DELETE FROM pre_account_security_codes WHERE uid=:uid', [':uid' => $uid]) !== false &&
        $DB->exec('UPDATE pre_account_devices SET revoked=1 WHERE uid=:uid AND revoked=0', [':uid' => $uid]) !== false;
}
