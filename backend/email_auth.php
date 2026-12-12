<?php
include __DIR__.'/includes/common.php';
require_once __DIR__.'/includes/email_settings.php';
require_once __DIR__.'/includes/account_avatar.php';
require_once __DIR__.'/includes/account_files.php';

header('Content-Type: application/json; charset=UTF-8');
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');

function emailAuthRespond($code, $msg, $extra = []) {
    echo json_encode(array_merge(['code' => $code, 'msg' => $msg], $extra), JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function emailAuthSameOrigin() {
    if (!empty($_SERVER['HTTP_SEC_FETCH_SITE']) && $_SERVER['HTTP_SEC_FETCH_SITE'] === 'cross-site') return false;
    if (empty($_SERVER['HTTP_ORIGIN']) && empty($_SERVER['HTTP_REFERER'])) return true;
    $expectedHost = parse_url('http://'.($_SERVER['HTTP_HOST'] ?? ''), PHP_URL_HOST);
    $expectedScheme = is_https() ? 'https' : 'http';
    $expectedPort = parse_url('http://'.($_SERVER['HTTP_HOST'] ?? ''), PHP_URL_PORT) ?: ($expectedScheme === 'https' ? 443 : 80);
    if (!$expectedHost) return false;
    foreach (['HTTP_ORIGIN', 'HTTP_REFERER'] as $header) {
        if (empty($_SERVER[$header])) continue;
        $parts = parse_url($_SERVER[$header]);
        $requestPort = $parts['port'] ?? (strtolower($parts['scheme'] ?? '') === 'https' ? 443 : 80);
        if (empty($parts['host']) || empty($parts['scheme']) ||
            strtolower($parts['host']) !== strtolower($expectedHost) ||
            strtolower($parts['scheme']) !== $expectedScheme || $requestPort !== $expectedPort) return false;
    }
    return true;
}

function emailAuthValidEmail($email) {
    return is_string($email) && strlen($email) <= 150 &&
        filter_var($email, FILTER_VALIDATE_EMAIL) !== false &&
        preg_match('/@qq\.com$/i', $email) === 1;
}

function emailAuthSmtpRead($stream, $expectedCodes) {
    $responseCode = null;
    while (($line = fgets($stream, 515)) !== false) {
        if (!preg_match('/^(\d{3})([ -])/', $line, $matches)) return false;
        if ($responseCode === null) $responseCode = (int)$matches[1];
        if ($matches[2] === ' ') return in_array($responseCode, $expectedCodes, true);
    }
    return false;
}

function emailAuthSmtpWrite($stream, $text) {
    $length = strlen($text);
    $written = 0;
    while ($written < $length) {
        $result = fwrite($stream, substr($text, $written));
        if ($result === false || $result === 0) return false;
        $written += $result;
    }
    return true;
}

function emailAuthSmtpCommand($stream, $command, $expectedCodes) {
    return emailAuthSmtpWrite($stream, $command."\r\n") && emailAuthSmtpRead($stream, $expectedCodes);
}

function emailAuthSendCode($smtp, $recipient, $code, $alreadyRegistered = false) {
    $host = trim((string)($smtp['smtp_host'] ?? ''));
    $port = (int)($smtp['smtp_port'] ?? 0);
    $encryption = strtolower((string)($smtp['smtp_encryption'] ?? ''));
    $username = (string)($smtp['smtp_username'] ?? '');
    $password = (string)($smtp['smtp_password'] ?? '');
    $fromEmail = trim((string)($smtp['from_email'] ?? ''));
    $fromName = trim(str_replace(["\r", "\n"], ' ', (string)($smtp['from_name'] ?? '')));

    if (empty($smtp['enabled']) || !preg_match('/^[a-zA-Z0-9.-]+$/D', $host) ||
        $port < 1 || $port > 65535 || !in_array($encryption, ['ssl', 'tls'], true) ||
        $username === '' || $password === '' || strpos($username, "\r") !== false ||
        strpos($username, "\n") !== false || !filter_var($fromEmail, FILTER_VALIDATE_EMAIL) ||
        !filter_var($username, FILTER_VALIDATE_EMAIL) || strtolower($username) !== strtolower($fromEmail)) return false;

    $target = ($encryption === 'ssl' ? 'ssl://' : 'tcp://').$host.':'.$port;
    $context = stream_context_create(['ssl' => [
        'verify_peer' => true,
        'verify_peer_name' => true,
        'peer_name' => $host,
    ]]);
    $stream = @stream_socket_client($target, $errno, $errstr, 15, STREAM_CLIENT_CONNECT, $context);
    if (!$stream) return false;
    stream_set_timeout($stream, 15);

    $ok = emailAuthSmtpRead($stream, [220]) &&
        emailAuthSmtpCommand($stream, 'EHLO localhost', [250]);
    if ($ok && $encryption === 'tls') {
        $ok = emailAuthSmtpCommand($stream, 'STARTTLS', [220]) &&
            @stream_socket_enable_crypto($stream, true, STREAM_CRYPTO_METHOD_TLS_CLIENT) === true &&
            emailAuthSmtpCommand($stream, 'EHLO localhost', [250]);
    }
    if ($ok) {
        $ok = emailAuthSmtpCommand($stream, 'AUTH LOGIN', [334]) &&
            emailAuthSmtpCommand($stream, base64_encode($username), [334]) &&
            emailAuthSmtpCommand($stream, base64_encode($password), [235]);
    }
    if ($ok) $ok = emailAuthSmtpCommand($stream, 'MAIL FROM:<'.$fromEmail.'>', [250]);
    if ($ok) $ok = emailAuthSmtpCommand($stream, 'RCPT TO:<'.$recipient.'>', [250, 251]);
    if ($ok) $ok = emailAuthSmtpCommand($stream, 'DATA', [354]);
    if ($ok) {
        $subject = '=?UTF-8?B?'.base64_encode('邮箱验证码').'?=';
        $from = $fromName === '' ? $fromEmail : '=?UTF-8?B?'.base64_encode($fromName).'?= <'.$fromEmail.'>';
        $body = $alreadyRegistered
            ? "有人尝试使用此邮箱注册。该邮箱已注册，请直接登录；如果不是你本人操作，可忽略此邮件。\r\n"
            : "验证码：{$code}\r\n验证码有效期为10分钟，请勿向他人泄露。\r\n";
        $body = preg_replace('/(^|\r\n)\./', '$1..', $body);
        $message = 'From: '.$from."\r\n".
            'To: '.$recipient."\r\n".
            'Subject: '.$subject."\r\n".
            'Date: '.date(DATE_RFC2822)."\r\n".
            'Message-ID: <'.bin2hex(random_bytes(16)).'@localhost>' ."\r\n".
            "MIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: 8bit\r\n\r\n".
            $body;
        $ok = emailAuthSmtpWrite($stream, $message."\r\n.\r\n") && emailAuthSmtpRead($stream, [250]);
    }
    if ($ok) emailAuthSmtpCommand($stream, 'QUIT', [221]);
    fclose($stream);
    return $ok;
}

function emailAuthLoginAllowed($scope, $identity, $maximum) {
    global $DB;
    $now = time();
    $bucket = hash_hmac('sha256', 'login|'.$scope.'|'.$identity, SYS_KEY);
    if (!$DB->beginTransaction()) return null;
    $inserted = $DB->exec('INSERT IGNORE INTO pre_email_auth_limits (bucket,window_start,send_count,last_sent) VALUES (:bucket,:now,0,0)', [':bucket' => $bucket, ':now' => $now]);
    if ($inserted === false) { $DB->rollBack(); return null; }
    $row = $DB->getRow('SELECT window_start,send_count FROM pre_email_auth_limits WHERE bucket=:bucket FOR UPDATE', [':bucket' => $bucket]);
    if (!$row) { $DB->rollBack(); return null; }
    $window = (int)$row['window_start'];
    $count = (int)$row['send_count'];
    if ($now - $window >= 3600 || $window > $now) { $window = $now; $count = 0; }
    if ($count >= $maximum) { return $DB->commit() ? false : null; }
    $ok = $DB->exec('UPDATE pre_email_auth_limits SET window_start=:window_start,send_count=:send_count,last_sent=:now WHERE bucket=:bucket', [
        ':window_start' => $window, ':send_count' => $count + 1, ':now' => $now, ':bucket' => $bucket,
    ]);
    if ($ok === false) { $DB->rollBack(); return null; }
    return $DB->commit() ? true : null;
}

function emailAuthIssueToken($uid, $type, $openid, $observedPasswordHash = null) {
    $token = accountSecurityIssueToken($uid, $type, $openid, $observedPasswordHash);
    if ($token === false) emailAuthRespond(-1, '账号状态已变化，请重新登录');
    return $token;
}

// Device GET dispatch precedes the general POST gate; mutations use the shared origin gate below.
if ($_SERVER['REQUEST_METHOD'] === 'GET' && ($_GET['action'] ?? '') === 'devices') {
    accountDevicesDispatch('devices');
}

if ($_SERVER['REQUEST_METHOD'] === 'GET' && ($_GET['action'] ?? '') === 'profile') {
    if (empty($islogin2) || empty($userrow)) {
        http_response_code(401);
        emailAuthRespond(-1, '请先登录');
    }
    $boundAccount = $DB->getRow('SELECT email FROM pre_email_accounts WHERE uid=:uid LIMIT 1', [':uid' => $userrow['uid']]);
    emailAuthRespond(0, 'ok', [
        'can_bind_email' => $userrow['type'] === 'qq' && !$boundAccount,
        'bound_email' => $boundAccount ? $boundAccount['email'] : '',
        'uid' => (int)$userrow['uid'],
        'nickname' => html_entity_decode($userrow['nickname'], ENT_QUOTES | ENT_HTML5, 'UTF-8'),
        'avatar' => accountAvatar($userrow),
    ]);
}
$emailSettings = emailSettingsLoad($conf);
if ($_SERVER['REQUEST_METHOD'] === 'GET' && ($_GET['action'] ?? '') === 'status') {
    emailAuthRespond(0, 'ok', [
        'registration_enabled' => !empty($conf['userlogin']) && $emailSettings['registration_enabled'] && emailSettingsReady($emailSettings),
        'email_login_enabled' => !empty($conf['userlogin']),
    ]);
}
if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    http_response_code(405);
    emailAuthRespond(-1, '仅支持POST请求');
}
if (!emailAuthSameOrigin()) {
    http_response_code(403);
    emailAuthRespond(-1, '请求来源无效');
}
if (empty($conf['userlogin'])) emailAuthRespond(-1, '用户登录功能未开启');

$requestData = $_POST;
if (stripos($_SERVER['CONTENT_TYPE'] ?? '', 'application/json') === 0) {
    $jsonData = json_decode(file_get_contents('php://input'), true);
    if (!is_array($jsonData)) emailAuthRespond(-1, '请求数据格式错误');
    $requestData = $jsonData;
}
$action = $_GET['action'] ?? ($requestData['action'] ?? '');
accountDevicesDispatch($action, $requestData);
require_once __DIR__.'/includes/account_manage.php';
accountManageDispatch($action, $requestData, $emailSettings);
$binding = in_array($action, ['send_bind_code', 'bind'], true);
if ($binding && (empty($islogin2) || empty($userrow) || $userrow['type'] !== 'qq')) {
    http_response_code(403);
    emailAuthRespond(-1, '请先使用QQ授权登录后再绑定邮箱');
}
if ($binding && $DB->getRow('SELECT email FROM pre_email_accounts WHERE uid=:uid LIMIT 1', [':uid' => $userrow['uid']])) emailAuthRespond(-1, '当前账号已绑定邮箱');
if (in_array($action, ['send_code', 'register', 'send_bind_code', 'bind'], true)) {
    if (!$emailSettings['registration_enabled']) emailAuthRespond(-1, '邮箱注册暂未开放');
    if (!emailSettingsReady($emailSettings)) emailAuthRespond(-1, '邮箱服务尚未配置完成，请联系管理员');
}
$email = strtolower(trim((string)($requestData['email'] ?? '')));
if (!emailAuthValidEmail($email)) emailAuthRespond(-1, '仅支持有效的@qq.com邮箱地址');

// Separate verification-code identities prevent registration codes or another
// account's binding codes from authorizing a bind. No schema migration needed.
$codeEmail = $binding ? hash_hmac('sha256', 'bind|'.$userrow['uid'].'|'.$email, SYS_KEY).'@bind.invalid' : $email;
if ($action === 'send_code' || $action === 'send_bind_code') {
    $smtp = $emailSettings;
    $smtp['enabled'] = true;

    $now = time();
    // 限流只使用 TCP 对端地址。不要直接信任用户可伪造的 X-Forwarded-For；
    // 若反代在 REMOTE_ADDR 层不可见，应在可信代理处先规范化。
    $ip = (string)($_SERVER['REMOTE_ADDR'] ?? 'unknown');
    $buckets = [
        ['key' => hash_hmac('sha256', 'email|'.$email, SYS_KEY), 'cooldown' => 60, 'maximum' => 5],
        ['key' => hash_hmac('sha256', 'ip|'.$ip, SYS_KEY), 'cooldown' => 0, 'maximum' => 10],
    ];
    usort($buckets, function($a, $b) { return strcmp($a['key'], $b['key']); });
    $code = (string)random_int(0, 999999);
    $code = str_pad($code, 6, '0', STR_PAD_LEFT);
    $codeHash = hash_hmac('sha256', $codeEmail."\0".$code, SYS_KEY);

    $DB->exec('DELETE FROM pre_email_auth_codes WHERE expires_at<:expired', [':expired' => $now - 86400]);
    $DB->exec('DELETE FROM pre_email_auth_limits WHERE window_start<:expired', [':expired' => $now - 86400]);
    if (!$DB->beginTransaction()) emailAuthRespond(-1, '服务暂不可用，请稍后重试');
    $rateLimited = false;
    $databaseError = false;
    foreach ($buckets as $bucket) {
        if ($DB->exec('INSERT IGNORE INTO pre_email_auth_limits (bucket,window_start,send_count,last_sent) VALUES (:bucket,:now,0,0)', [':bucket' => $bucket['key'], ':now' => $now]) === false) {
            $databaseError = true;
            break;
        }
        $limitRow = $DB->getRow('SELECT window_start,send_count,last_sent FROM pre_email_auth_limits WHERE bucket=:bucket FOR UPDATE', [':bucket' => $bucket['key']]);
        if (!$limitRow) {
            $databaseError = true;
            break;
        }
        $windowStart = (int)$limitRow['window_start'];
        $sendCount = (int)$limitRow['send_count'];
        $lastSent = (int)$limitRow['last_sent'];
        if ($now - $windowStart >= 3600 || $windowStart > $now) {
            $windowStart = $now;
            $sendCount = 0;
            $lastSent = 0;
        }
        if ($sendCount >= $bucket['maximum'] || ($bucket['cooldown'] && $lastSent > $now - $bucket['cooldown'])) {
            $rateLimited = true;
            break;
        }
        if ($DB->exec('UPDATE pre_email_auth_limits SET window_start=:window_start,send_count=:send_count,last_sent=:last_sent WHERE bucket=:bucket', [
            ':window_start' => $windowStart,
            ':send_count' => $sendCount + 1,
            ':last_sent' => $now,
            ':bucket' => $bucket['key'],
        ]) === false) {
            $databaseError = true;
            break;
        }
    }
    if (!$rateLimited && !$databaseError) {
        $stored = $DB->exec('INSERT INTO pre_email_auth_codes (email,code_hash,expires_at,created_at,attempts) VALUES (:email,:code_hash,:expires_at,:created_at,0) ON DUPLICATE KEY UPDATE code_hash=VALUES(code_hash),expires_at=VALUES(expires_at),created_at=VALUES(created_at),attempts=0', [
            ':email' => $codeEmail,
            ':code_hash' => $codeHash,
            ':expires_at' => $now + 600,
            ':created_at' => $now,
        ]);
        if ($stored === false) $databaseError = true;
    }
    if ($databaseError) {
        $DB->rollBack();
        emailAuthRespond(-1, '服务暂不可用，请稍后重试');
    }
    if ($rateLimited) {
        $DB->rollBack();
        emailAuthRespond(-1, '请求过于频繁，请稍后重试');
    }
    if (!$DB->commit()) emailAuthRespond(-1, '验证码生成失败，请稍后重试');

    $registered = $DB->getRow('SELECT uid FROM pre_email_accounts WHERE email=:email LIMIT 1', [':email' => $email]);
    if ($registered) {
        // 外部响应不泄漏邮箱是否注册；邮件只提醒直接登录，不发可注册验证码。
        $DB->delete('email_auth_codes', ['email' => $codeEmail]);
        if ($binding) emailAuthRespond(-1, '此邮箱已被使用，无法绑定，请使用其他邮箱');
        if (!emailAuthSendCode($smtp, $email, '', true)) emailAuthRespond(-1, '邮件发送失败，请稍后重试');
        emailAuthRespond(0, '如果该邮箱可注册，验证码邮件已发送');
    }

    if (!emailAuthSendCode($smtp, $email, $code, false)) {
        $DB->delete('email_auth_codes', ['email' => $codeEmail, 'code_hash' => $codeHash]);
        emailAuthRespond(-1, '邮件发送失败，请稍后重试');
    }
    emailAuthRespond(0, $binding ? '绑定验证码已发送，请查收QQ邮箱' : '如果该邮箱可注册，验证码邮件已发送');
}

if ($action === 'register' || $action === 'bind') {
    $verifyCode = trim((string)($requestData['verify_code'] ?? ''));
    $password = (string)($requestData['password'] ?? '');
    $nickname = $binding ? '绑定邮箱' : trim((string)($requestData['nickname'] ?? ''));
    if (!preg_match('/^\d{6}$/D', $verifyCode)) emailAuthRespond(-1, '验证码无效或已过期');
    if (strpos($password, "\0") !== false) emailAuthRespond(-1, '密码包含无效字符');
    if (strlen($password) < 8 || strlen($password) > 72) emailAuthRespond(-1, '密码长度须为8至72个字节');
    if ($nickname === '' || strlen($nickname) > 750 || preg_match('/[\x00-\x1F\x7F]/u', $nickname)) emailAuthRespond(-1, '昵称无效');
    if (preg_match_all('/./us', $nickname, $matches) === false || count($matches[0]) > 255) emailAuthRespond(-1, '昵称长度不能超过255个字符');
    $nickname = htmlspecialchars($nickname, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
    if (strlen($nickname) > 255) emailAuthRespond(-1, '昵称长度不能超过255字节');
    $now = time();
    $codeHash = hash_hmac('sha256', $codeEmail."\0".$verifyCode, SYS_KEY);

    if (!$DB->beginTransaction()) emailAuthRespond(-1, '服务暂不可用，请稍后重试');
    $challenge = $DB->getRow('SELECT code_hash,expires_at,attempts FROM pre_email_auth_codes WHERE email=:email FOR UPDATE', [':email' => $codeEmail]);
    if (!$challenge || (int)$challenge['expires_at'] <= $now) {
        if ($challenge) $DB->delete('email_auth_codes', ['email' => $codeEmail]);
        $DB->commit();
        emailAuthRespond(-1, '验证码无效或已过期');
    }
    if ((int)$challenge['attempts'] >= 5 || !hash_equals($challenge['code_hash'], $codeHash)) {
        if ((int)$challenge['attempts'] + 1 >= 5) {
            $DB->delete('email_auth_codes', ['email' => $codeEmail]);
        } else {
            $DB->exec('UPDATE pre_email_auth_codes SET attempts=attempts+1 WHERE email=:email', [':email' => $codeEmail]);
        }
        $DB->commit();
        emailAuthRespond(-1, '验证码无效或已过期');
    }

    $existing = $DB->getRow('SELECT uid FROM pre_email_accounts WHERE email=:email LIMIT 1', [':email' => $email]);
    if ($existing) {
        $DB->delete('email_auth_codes', ['email' => $codeEmail]);
        $DB->commit();
        emailAuthRespond(-1, '邮箱验证码无效或邮箱已注册');
    }

    $passwordHash = password_hash($password, PASSWORD_DEFAULT);
    if ($binding) {
        // Lock the original account; never change its OAuth identity or UID.
        $owner = $DB->getRow('SELECT uid,type,enable FROM pre_user WHERE uid=:uid FOR UPDATE', [':uid' => $userrow['uid']]);
        if (!$owner || $owner['type'] !== 'qq' || (int)$owner['enable'] !== 1 ||
            $DB->getRow('SELECT email FROM pre_email_accounts WHERE uid=:uid LIMIT 1', [':uid' => $userrow['uid']])) {
            $DB->rollBack();
            emailAuthRespond(-1, '当前账号无法绑定或已绑定邮箱');
        }
        if ($DB->exec('INSERT INTO pre_email_accounts (email,uid,password_hash) VALUES (:email,:uid,:password_hash)', [
            ':email' => $email, ':uid' => $owner['uid'], ':password_hash' => $passwordHash,
        ]) === false || $DB->delete('email_auth_codes', ['email' => $codeEmail]) === false) {
            $DB->rollBack();
            emailAuthRespond(-1, '绑定失败，邮箱可能已被使用，请刷新后重试');
        }
        if (!$DB->commit()) emailAuthRespond(-1, '绑定失败，请稍后重试');
        emailAuthRespond(0, '邮箱绑定成功');
    }
    $uid = $DB->insert('user', [
        'type' => 'email',
        'openid' => $email,
        'nickname' => $nickname,
        'faceimg' => emailQqAvatar($email) ?: null,
        'enable' => 1,
        'regip' => substr((string)$clientip, 0, 20),
        'loginip' => substr((string)$clientip, 0, 20),
        'addtime' => 'NOW()',
        'lasttime' => 'NOW()',
    ]);
    // email_accounts has no AUTO_INCREMENT: PdoHelper::insert() may return "0"
    // after a successful insert. Check SQL execution success instead of an ID.
    if (!$uid || $DB->exec('INSERT INTO pre_email_accounts (email,uid,password_hash) VALUES (:email,:uid,:password_hash)', [
        ':email' => $email, ':uid' => $uid, ':password_hash' => $passwordHash,
    ]) === false) {
        $DB->rollBack();
        emailAuthRespond(-1, '注册失败，请稍后重试');
    }
    if ($DB->delete('email_auth_codes', ['email' => $codeEmail]) === false || !accountClaimSessionFiles($uid)) {
        $DB->rollBack();
        emailAuthRespond(-1, '注册失败，请稍后重试');
    }
    if (!$DB->commit()) emailAuthRespond(-1, '注册失败，请稍后重试');

    $token = emailAuthIssueToken($uid, 'email', $email, $passwordHash);
    emailAuthRespond(0, '注册成功', ['user_token' => $token]);
}

if ($action === 'login') {
    $password = (string)($requestData['password'] ?? '');
    if ($password === '' || strlen($password) > 4096 || strpos($password, "\0") !== false) emailAuthRespond(-1, '邮箱或密码错误');
    $remoteIp = (string)($_SERVER['REMOTE_ADDR'] ?? 'unknown');
    foreach ([['email', $email, 10], ['ip', $remoteIp, 30]] as $limit) {
        $allowed = emailAuthLoginAllowed($limit[0], $limit[1], $limit[2]);
        if ($allowed === null) emailAuthRespond(-1, '服务暂不可用，请稍后重试');
        if (!$allowed) emailAuthRespond(-1, '尝试次数过多，请一小时后重试');
    }
    $userrow = $DB->getRow("SELECT u.*,e.password_hash FROM pre_user u INNER JOIN pre_email_accounts e ON e.uid=u.uid WHERE e.email=:email AND (u.type='qq' OR (u.type='email' AND u.openid=e.email)) LIMIT 1", [':email' => $email]);
    if (!$userrow || empty($userrow['password_hash']) || !password_verify($password, $userrow['password_hash'])) {
        emailAuthRespond(-1, '邮箱或密码错误');
    }
    if ((int)$userrow['enable'] !== 1) emailAuthRespond(-1, '邮箱或密码错误');
    $DB->update('user', ['loginip' => substr((string)$clientip, 0, 20), 'lasttime' => 'NOW()'], ['uid' => $userrow['uid']]);
    if (!accountClaimSessionFiles($userrow['uid'])) emailAuthRespond(-1, '文件归属同步失败，请稍后重新登录');
    $token = emailAuthIssueToken($userrow['uid'], $userrow['type'], $userrow['openid'], $userrow['password_hash']);
    emailAuthRespond(0, '登录成功', ['user_token' => $token]);
}

emailAuthRespond(-1, '不支持的操作');
