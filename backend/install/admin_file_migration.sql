CREATE TABLE IF NOT EXISTS `pre_admin_file_audit` (
 `id` bigint unsigned NOT NULL AUTO_INCREMENT,
 `file_id` int unsigned NOT NULL,
 `action` varchar(20) NOT NULL,
 `reason` varchar(500) NOT NULL DEFAULT '',
 `admin` varchar(100) NOT NULL,
 `created_at` datetime NOT NULL,
 PRIMARY KEY (`id`), KEY `file_time` (`file_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
