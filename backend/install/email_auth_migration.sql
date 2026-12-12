CREATE TABLE `pre_email_accounts` (
  `email` varchar(150) NOT NULL,
  `uid` int(11) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  PRIMARY KEY (`email`),
  UNIQUE KEY `uid` (`uid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `pre_email_auth_codes` (
  `email` varchar(150) NOT NULL,
  `code_hash` char(64) NOT NULL,
  `expires_at` int(10) unsigned NOT NULL,
  `created_at` int(10) unsigned NOT NULL,
  `attempts` tinyint(3) unsigned NOT NULL DEFAULT '0',
  PRIMARY KEY (`email`),
  KEY `expires_at` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `pre_email_auth_limits` (
  `bucket` char(64) NOT NULL,
  `window_start` int(10) unsigned NOT NULL,
  `send_count` smallint(5) unsigned NOT NULL DEFAULT '0',
  `last_sent` int(10) unsigned NOT NULL DEFAULT '0',
  PRIMARY KEY (`bucket`),
  KEY `window_start` (`window_start`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
