<?php
// Independent of the legacy signed release configuration.
function appReleaseSimpleVersion($version) {
    if (!is_string($version) || !preg_match('/^[0-9]{1,6}(\.[0-9]{1,6}){1,3}$/D', $version)) {
        throw new InvalidArgumentException('版本号须类似 7.5.2，仅可使用数字和点');
    }
    return $version;
}

function appReleaseSimpleManifest($manifest) {
    if (!is_array($manifest)) return null;
    try { appReleaseSimpleVersion($manifest['version'] ?? null); }
    catch (InvalidArgumentException $e) { return null; }
    if (!is_string($manifest['url'] ?? null) || !is_string($manifest['sha256'] ?? null) ||
        !is_string($manifest['notes'] ?? null)) return null;
    $url = parse_url($manifest['url']);
    if (!$url || ($url['scheme'] ?? '') !== 'https' || strtolower($url['host'] ?? '') !== 'p.ju0.cn' ||
        isset($url['user']) || isset($url['pass']) || isset($url['query']) || isset($url['fragment']) ||
        (isset($url['port']) && $url['port'] !== 443) || !preg_match('/\.apk$/D', $url['path'] ?? '') ||
        !preg_match('/^[a-fA-F0-9]{64}$/D', $manifest['sha256']) || strlen($manifest['notes']) > 12000) return null;
    $size = $manifest['size'] ?? 0; // Legacy releases did not record a size.
    if (!is_int($size) || $size < 0) return null;
    return ['version' => $manifest['version'], 'url' => $manifest['url'],
        'sha256' => strtolower($manifest['sha256']), 'size' => $size, 'notes' => $manifest['notes']];
}

function appReleaseSimpleResolve($settings) {
    // A configured pause (or invalid new configuration) must never revive the old release.
    $raw = $settings['app_release_simple'] ?? null;
    if ($raw === null || $raw === '') $raw = $settings['app_release'] ?? '';
    $release = is_string($raw) ? json_decode($raw, true) : null;
    $manifest = appReleaseSimpleManifest(is_array($release) ? ($release['manifest'] ?? null) : null);
    return ['enabled' => is_array($release) && !empty($release['enabled']) && $manifest !== null,
        'manifest' => $manifest ?? []];
}

function appReleaseSimplePublic($settings) {
    $release = appReleaseSimpleResolve($settings);
    return $release['enabled'] ? $release['manifest'] : ['version' => '0.0.0', 'notes' => '当前未发布更新'];
}

function appReleaseSimpleValidateUpload($file) {
    if (!is_array($file) || !is_int($file['error'] ?? null)) throw new InvalidArgumentException('APK 上传数据无效');
    if ($file['error'] !== UPLOAD_ERR_OK) {
        if (in_array($file['error'], [UPLOAD_ERR_INI_SIZE, UPLOAD_ERR_FORM_SIZE], true)) {
            throw new InvalidArgumentException('APK 超过上传大小限制（最大 100MB，同时受服务器上传限制）');
        }
        throw new InvalidArgumentException('APK 上传失败，请重新上传');
    }
    $tmp = $file['tmp_name'] ?? null;
    if (!is_string($tmp) || !is_uploaded_file($tmp)) throw new InvalidArgumentException('APK 必须通过文件上传提交');
    $size = filesize($tmp);
    if ($size === false || $size < 1 || $size > 100 * 1024 * 1024) throw new InvalidArgumentException('APK 大小须在 1 字节到 100MB 之间');
    if (!is_string($file['name'] ?? null) || strtolower(pathinfo($file['name'], PATHINFO_EXTENSION)) !== 'apk') {
        throw new InvalidArgumentException('请选择 APK 文件');
    }
    if (!class_exists('ZipArchive')) throw new InvalidArgumentException('服务器需要启用 PHP ZipArchive 扩展后才能上传 APK');
    $zip = new ZipArchive();
    if ($zip->open($tmp) !== true) throw new InvalidArgumentException('APK 不是有效的 ZIP 安装包');
    try {
        foreach (['AndroidManifest.xml', 'classes.dex'] as $entry) {
            $stat = $zip->statName($entry);
            if ($stat === false || ($stat['size'] ?? 0) < 1) throw new InvalidArgumentException('APK 缺少 AndroidManifest.xml 或 classes.dex');
        }
    } finally { $zip->close(); }
    $sha256 = hash_file('sha256', $tmp);
    if ($sha256 === false) throw new RuntimeException('无法读取上传的 APK');
    return ['tmp_name' => $tmp, 'size' => $size, 'sha256' => $sha256];
}

function appReleaseSimpleStoreUpload($upload, $version) {
    appReleaseSimpleVersion($version);
    $directory = ROOT.'releases';
    if (is_link($directory) || (!is_dir($directory) && !mkdir($directory, 0755, true) && !is_dir($directory))) {
        throw new RuntimeException('无法创建 APK 发布目录');
    }
    // Exclusive reservation prevents move_uploaded_file from replacing another APK.
    $name = 'RainbowPan-'.$version.'-'.bin2hex(random_bytes(16)).'.apk';
    $path = $directory.'/'.$name;
    $reservation = @fopen($path, 'x+b');
    if ($reservation === false) throw new RuntimeException('无法创建 APK 文件，请重试');
    try {
        if (!move_uploaded_file($upload['tmp_name'], $path)) throw new RuntimeException('APK 保存失败，请重新上传');
        if (!chmod($path, 0644)) throw new RuntimeException('APK 文件权限设置失败');
    } finally { fclose($reservation); }
    return ['version' => $version, 'url' => 'https://p.ju0.cn/releases/'.$name,
        'sha256' => $upload['sha256'], 'size' => $upload['size'], 'notes' => ''];
}

function appReleaseSimpleSave($action, $version, $notes, $file = null) {
    global $DB;
    if (!in_array($action, ['publish', 'pause'], true)) throw new InvalidArgumentException('请选择发布或暂停');
    if (!is_string($notes) || strlen($notes) > 12000) throw new InvalidArgumentException('更新公告不能超过 12000 字节');
    $upload = null;
    if ($action === 'publish') {
        appReleaseSimpleVersion($version);
        if ($file !== null && (!is_array($file) || ($file['error'] ?? null) !== UPLOAD_ERR_NO_FILE)) {
            $upload = appReleaseSimpleValidateUpload($file);
        }
    }
    if (!$DB->beginTransaction()) throw new RuntimeException('无法开始保存');
    try {
        if ($DB->exec("INSERT IGNORE INTO pre_config(k,v) VALUES ('app_release_simple','')") === false) throw new RuntimeException('无法锁定发布设置');
        $stmt = $DB->query("SELECT v FROM pre_config WHERE k='app_release_simple' FOR UPDATE");
        if (!$stmt) throw new RuntimeException('无法锁定发布设置');
        $raw = $stmt->fetchColumn();
        if ($raw === false) throw new RuntimeException('无法读取发布设置');
        $settings = ['app_release_simple' => $raw];
        if ($raw === '') {
            $legacy = $DB->query("SELECT v FROM pre_config WHERE k='app_release' FOR UPDATE");
            if (!$legacy) throw new RuntimeException('无法读取原发布设置');
            $settings['app_release'] = $legacy->fetchColumn();
        }
        $release = appReleaseSimpleResolve($settings);
        if ($action === 'pause') {
            $release['enabled'] = false;
        } else {
            if ($upload !== null) {
                $manifest = appReleaseSimpleStoreUpload($upload, $version);
            } else {
                $manifest = appReleaseSimpleManifest($release['manifest']);
                if ($manifest === null || $manifest['version'] !== $version) {
                    throw new InvalidArgumentException('首次发布或更改版本号时必须上传 APK');
                }
            }
            $manifest['notes'] = $notes;
            $release = ['enabled' => true, 'manifest' => $manifest];
        }
        $stored = json_encode($release, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
        if ($stored === false) throw new InvalidArgumentException('更新公告编码无效');
        if ($DB->exec("UPDATE pre_config SET v=:v WHERE k='app_release_simple'", [':v' => $stored]) === false) throw new RuntimeException('发布设置保存失败');
        if (!$DB->commit()) throw new RuntimeException('发布设置提交失败');
        return $release;
    } catch (Throwable $e) {
        $DB->rollBack();
        throw $e;
    }
}
