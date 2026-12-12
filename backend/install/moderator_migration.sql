CREATE TABLE IF NOT EXISTS pre_moderator_applications (
 id int unsigned NOT NULL AUTO_INCREMENT,
 uid int unsigned NOT NULL,
 status varchar(20) NOT NULL DEFAULT 'pending',
 reason varchar(500) NOT NULL,
 review_reason varchar(500) NOT NULL DEFAULT '',
 created_at datetime NOT NULL,
 reviewed_at datetime DEFAULT NULL,
 PRIMARY KEY(id), UNIQUE KEY applicant(uid), KEY status_created(status,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS pre_moderator_reviews (
 id bigint unsigned NOT NULL AUTO_INCREMENT,
 application_id int unsigned NOT NULL,
 uid int unsigned NOT NULL,
 decision varchar(20) NOT NULL,
 reason varchar(500) NOT NULL,
 actor varchar(150) NOT NULL,
 created_at datetime NOT NULL,
 PRIMARY KEY(id),KEY application_history(application_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
