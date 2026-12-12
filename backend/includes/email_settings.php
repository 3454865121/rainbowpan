<?php
// SMTP credentials are encrypted at rest and never returned to public clients.
function emailSettingsDefaults() {
    return ['registration_enabled' => false, 'smtp_host' => 'smtp.qq.com', 'smtp_port' => 465,
        'smtp_encryption' => 'ssl', 'smtp_username' => '', 'smtp_password' => '',
        'from_email' => '', 'from_name' => '彩虹云盘'];
}
function emailSettingsEncrypt($password) {
    $iv = random_bytes(12);
    $tag = '';
    $cipher = openssl_encrypt($password, 'aes-256-gcm', hash('sha256', SYS_KEY, true), OPENSSL_RAW_DATA, $iv, $tag, 'rainbow-email-v1');
    if ($cipher === false) throw new RuntimeException('邮箱配置加密失败');
    return base64_encode($iv.$tag.$cipher);
}
function emailSettingsLoad($conf) {
    $settings = emailSettingsDefaults();
    $stored = json_decode($conf['email_settings'] ?? '', true);
    if (!is_array($stored)) return $settings;
    foreach ($settings as $key => $default) {
        if ($key !== 'smtp_password' && isset($stored[$key])) $settings[$key] = $stored[$key];
    }
    if (!empty($stored['password_encrypted'])) {
        $raw = base64_decode($stored['password_encrypted'], true);
        if ($raw !== false && strlen($raw) >= 28) {
            $password = openssl_decrypt(substr($raw, 28), 'aes-256-gcm', hash('sha256', SYS_KEY, true), OPENSSL_RAW_DATA, substr($raw, 0, 12), substr($raw, 12, 16), 'rainbow-email-v1');
            if ($password !== false) $settings['smtp_password'] = $password;
        }
    }
    $settings['registration_enabled'] = !empty($settings['registration_enabled']);
    return $settings;
}
function emailSettingsReady($settings) {
    return preg_match('/^[a-zA-Z0-9.-]+$/D', $settings['smtp_host']) &&
        (int)$settings['smtp_port'] >= 1 && (int)$settings['smtp_port'] <= 65535 &&
        in_array($settings['smtp_encryption'], ['ssl', 'tls'], true) &&
        filter_var($settings['smtp_username'], FILTER_VALIDATE_EMAIL) &&
        filter_var($settings['from_email'], FILTER_VALIDATE_EMAIL) &&
        strcasecmp($settings['smtp_username'], $settings['from_email']) === 0 &&
        $settings['smtp_password'] !== '';
}
function emailSettingsSave($input, $conf) {
    $settings = emailSettingsLoad($conf);
    foreach (['smtp_host', 'smtp_port', 'smtp_encryption', 'smtp_username', 'from_email', 'from_name'] as $key) {
        if (!isset($input[$key]) || !is_scalar($input[$key])) throw new InvalidArgumentException('邮箱配置格式无效');
        $settings[$key] = trim((string)$input[$key]);
        if (strlen($settings[$key]) > 255 || preg_match('/[\r\n\x00]/', $settings[$key])) throw new InvalidArgumentException('邮箱配置包含无效字符');
    }
    if (!ctype_digit($settings['smtp_port'])) throw new InvalidArgumentException('SMTP端口无效');
    $settings['smtp_port'] = (int)$settings['smtp_port'];
    $settings['registration_enabled'] = ($input['registration_enabled'] ?? '0') === '1';
    if (isset($input['smtp_password']) && !is_string($input['smtp_password'])) throw new InvalidArgumentException('授权码格式无效');
    $password = $input['smtp_password'] ?? '';
    if (strlen($password) > 1024 || preg_match('/[\r\n\x00]/', $password)) throw new InvalidArgumentException('授权码格式无效');
    if (!empty($input['clear_password'])) $settings['smtp_password'] = '';
    if ($password !== '') $settings['smtp_password'] = $password;
    if ($settings['registration_enabled'] && !emailSettingsReady($settings)) throw new InvalidArgumentException('请完整填写有效的SMTP配置；账号与发件邮箱须一致');
    $settings['password_encrypted'] = $settings['smtp_password'] === '' ? '' : emailSettingsEncrypt($settings['smtp_password']);
    unset($settings['smtp_password']);
    if (saveSetting('email_settings', json_encode($settings, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES)) === false) throw new RuntimeException('保存失败，请重试');
}
