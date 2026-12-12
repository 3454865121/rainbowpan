<?php
function emailQqAvatar($email) {
    if (!is_string($email) || !preg_match('/^([1-9][0-9]{4,11})@qq\.com$/iD', $email, $match)) return '';
    return 'https://q1.qlogo.cn/g?b=qq&nk='.$match[1].'&s=100';
}
function accountAvatar($user) {
    if (($user['type'] ?? '') === 'email') {
        $qq = emailQqAvatar($user['openid'] ?? '');
        if ($qq !== '') return $qq;
    }
    $url = $user['faceimg'] ?? '';
    return is_string($url) && filter_var($url, FILTER_VALIDATE_URL) && strtolower(parse_url($url, PHP_URL_SCHEME) ?? '') === 'https' ? $url : '';
}
