-- Run after email_auth_migration.sql, BEFORE deploying account_security.php/common.php.
-- Additive / repeatable. Existing accounts keep token_version=0 until maintenance.
CREATE TABLE IF NOT EXISTS `pre_account_security` (
  `uid` int(11) NOT NULL,
  `token_version` bigint(20) unsigned NOT NULL DEFAULT '0',
  PRIMARY KEY (`uid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `pre_account_security_codes` (
  `purpose` varchar(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `uid` int(11) NOT NULL,
  `email` varchar(150) NOT NULL,
  `code_hash` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `expires_at` int(10) unsigned NOT NULL,
  `attempts` tinyint(3) unsigned NOT NULL DEFAULT '0',
  PRIMARY KEY (`purpose`,`uid`,`email`),
  KEY `expires_at` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
