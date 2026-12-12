-- Run AFTER account_security_migration.sql and BEFORE deploying device-aware PHP.
-- Additive / repeatable; legacy cookies remain valid until an epoch revocation.
CREATE TABLE IF NOT EXISTS `pre_account_devices` (
  `id` char(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `uid` int(11) NOT NULL,
  `token_hash` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `user_agent` varchar(512) NOT NULL DEFAULT '',
  `ip` varchar(45) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT '',
  `created` int(10) unsigned NOT NULL,
  `last_seen` int(10) unsigned NOT NULL,
  `revoked` tinyint(1) unsigned NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `token_hash` (`token_hash`),
  KEY `uid_revoked_seen` (`uid`,`revoked`,`last_seen`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
