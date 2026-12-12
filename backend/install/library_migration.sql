-- Apply once before enabling library entry points. Back up first; no data is deleted.
-- Keep the existing physical hash/file strategy; do not merge legacy ownership.
-- No ALTER/UNIQUE is applied to pre_file: legacy hash reuse needs a separate audit.

CREATE TABLE IF NOT EXISTS `pre_file_folders` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `uid` int unsigned NOT NULL,
  `parent_id` int unsigned NOT NULL DEFAULT 0,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `owner_parent_name` (`uid`,`parent_id`,`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `pre_file_meta` (
  `file_id` int unsigned NOT NULL,
  `folder_id` int unsigned NOT NULL DEFAULT 0,
  `private` tinyint unsigned NOT NULL DEFAULT 0,
  `deleted_at` datetime DEFAULT NULL,
  `purged_at` datetime DEFAULT NULL,
  PRIMARY KEY (`file_id`),
  KEY `folder_id` (`folder_id`),
  KEY `deleted_at` (`deleted_at`),
  KEY `purged_at` (`purged_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `pre_file_shares` (
  -- SHA-256 of the random bearer token, never the plaintext token.
  `token` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `uid` int unsigned NOT NULL,
  `file_id` int unsigned NOT NULL,
  `expires_at` datetime DEFAULT NULL,
  `revoked` tinyint unsigned NOT NULL DEFAULT 0,
  `lastaccess` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL,
  PRIMARY KEY (`token`),
  KEY `owner_file` (`uid`,`file_id`),
  KEY `expires_at` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Missing meta rows mean legacy root/public files. Backfill for operational clarity.
INSERT IGNORE INTO `pre_file_meta` (`file_id`) SELECT `id` FROM `pre_file`;
-- Trash retention: restore is allowed for 30 days. purge marks purged_at and revokes
-- shares, retaining pre_file/hash/meta and physical storage as a permanent tombstone.
-- No HTTP request calls stor.delete. Future offline GC must select purged/expired
-- records, reconcile storage references, check stor.delete's return value, retry
-- failures, and only remove DB tombstones after confirmed storage deletion.
