<?php
// Claim only this session's recent anonymous uploads, without touching other users.
function accountClaimSessionFiles($uid) {
    global $DB;
    $raw = $_SESSION['fileids'] ?? [];
    if (!is_array($raw) || !$raw) return true;
    $ids = [];
    foreach (array_reverse($raw) as $id) {
        if ((!is_string($id) && !is_int($id)) || !preg_match('/^[1-9][0-9]{0,9}$/D', (string)$id)) continue;
        $ids[(string)$id] = (int)$id;
        if (count($ids) >= 60) break;
    }
    if (!$ids) return true;
    $params = [':uid' => (int)$uid];
    $marks = [];
    foreach (array_values($ids) as $i => $id) {
        $marks[] = ':file'.$i;
        $params[':file'.$i] = $id;
    }
    return $DB->exec('UPDATE pre_file SET uid=:uid WHERE uid=0 AND id IN ('.implode(',', $marks).')', $params) !== false;
}
