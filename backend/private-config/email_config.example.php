<?php
// 复制这个文件为 email_config.php，并放到站点目录之外的安全位置。
// 在 config.php 或环境变量里设置 EMAIL_AUTH_CONFIG 指向它的绝对路径。
// 站点目录内的路径会被拒绝，这是为了不让邮件配置被公网访问。
return [
    'enabled' => true,
    'smtp_host' => 'smtp.qq.com',
    'smtp_port' => 465,
    'smtp_encryption' => 'ssl',      // 465 用 ssl，587 用 tls
    'smtp_username' => 'your_mail@qq.com',   // 发信邮箱
    'smtp_password' => 'your_smtp_auth_code', // SMTP 授权码，不是邮箱登录密码
    'from_email' => 'your_mail@qq.com',       // 与 smtp_username 相同
    'from_name' => '云盘验证码',
];
