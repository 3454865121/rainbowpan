<?php
function appReleaseValidate($data) {
    foreach(['version','url','sha256','notes','sig'] as $key) if(!isset($data[$key])||!is_string($data[$key])) throw new InvalidArgumentException('更新清单缺少字段：'.$key);
    $data=array_intersect_key($data,array_flip(['version','url','sha256','notes','sig']));
    $data['version']=trim($data['version']);$data['url']=trim($data['url']);$data['sha256']=strtolower(trim($data['sha256']));$data['sig']=trim($data['sig']);
    if(!preg_match('/^[0-9]{1,6}(\.[0-9]{1,6}){1,3}$/D',$data['version']))throw new InvalidArgumentException('版本号须类似7.5.2');
    $url=parse_url($data['url']);
    if(!$url||($url['scheme']??'')!=='https'||strtolower($url['host']??'')!=='p.ju0.cn'||isset($url['user'])||isset($url['pass'])||isset($url['query'])||isset($url['fragment'])||(isset($url['port'])&&$url['port']!==443)||!preg_match('/\.apk$/D',$url['path']??''))throw new InvalidArgumentException('安装包地址须为本站HTTPS .apk直链，不能带查询参数');
    if(!preg_match('/^[a-f0-9]{64}$/D',$data['sha256']))throw new InvalidArgumentException('SHA-256必须为64位十六进制');
    if(strlen($data['notes'])>12000)throw new InvalidArgumentException('更新说明过长');
    $signature=base64_decode($data['sig'],true);if($signature===false)throw new InvalidArgumentException('签名格式无效');
    $pub=file_get_contents(__DIR__.'/app_update_public.pem');
    if(openssl_verify($data['version'].'|'.$data['url'].'|'.$data['sha256'],$signature,$pub,OPENSSL_ALGO_SHA256)!==1)throw new InvalidArgumentException('更新签名校验失败，请导入原签名工具生成的清单；修改版本、地址或校验值后需重新签名');
    return $data;
}
function appReleaseSave($enabled,$data) {
    global $DB;
    if($enabled)$data=appReleaseValidate($data);
    else {$data=is_array($data)?$data:[];}
    $stored=json_encode(['enabled'=>$enabled,'manifest'=>$data],JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);
    if(!$DB->beginTransaction())throw new RuntimeException('保存失败，请重试');
    try{
        if($DB->exec("INSERT IGNORE INTO pre_config(k,v) VALUES ('app_release','')")===false)throw new RuntimeException('保存失败');
        if(!$DB->query("SELECT v FROM pre_config WHERE k='app_release' FOR UPDATE"))throw new RuntimeException('保存失败');
        if(saveSetting('app_release',$stored)===false)throw new RuntimeException('保存失败');
        if(!$DB->commit())throw new RuntimeException('保存失败');
    }catch(Throwable $e){if($DB->db->inTransaction())$DB->rollBack();throw $e;}
}
