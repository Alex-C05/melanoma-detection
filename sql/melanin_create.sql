SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `chat_message`;
DROP TABLE IF EXISTS `chat_session`;
DROP TABLE IF EXISTS `detection_record`;
DROP TABLE IF EXISTS `medical_record`;
DROP TABLE IF EXISTS `feedback`;
DROP TABLE IF EXISTS `knowledge`;
DROP TABLE IF EXISTS `message`;
DROP TABLE IF EXISTS `user`;

CREATE TABLE `user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_name` VARCHAR(64) DEFAULT NULL COMMENT '濮撳悕',
  `user_account` VARCHAR(255) NOT NULL COMMENT '鐧诲綍璐﹀彿',
  `user_password` VARCHAR(255) DEFAULT NULL COMMENT '瀵嗙爜(BCrypt)',
  `user_phone` VARCHAR(32) DEFAULT NULL,
  `user_avatar` VARCHAR(512) DEFAULT NULL,
  `user_role` VARCHAR(32) DEFAULT 'ROLE_USER' COMMENT 'ROLE_USER / ROLE_DOCTOR / ROLE_ADMIN',
  `user_status` BIGINT DEFAULT 1 COMMENT '1姝ｅ父 0绂佺敤',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_account` (`user_account`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `user` (`user_name`, `user_account`, `user_password`, `user_role`, `user_status`) VALUES
('绯荤粺绠＄悊鍛?, 'admin', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_ADMIN', 1),
('寮犲尰鐢?, 'doctor1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_DOCTOR', 1),
('鏉庢偅鑰?, 'patient1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_USER', 1);

CREATE TABLE `detection_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `image_url` VARCHAR(1024) DEFAULT NULL,
  `ai_result` TEXT,
  `doctor_advice` VARCHAR(2000) DEFAULT NULL,
  `status` INT DEFAULT 0 COMMENT '0鏈鐞?1宸茶瘖鏂?,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_detection_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `medical_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `detection_id` BIGINT DEFAULT NULL,
  `doctor_advice` VARCHAR(2000) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_medical_user` (`user_id`),
  KEY `idx_medical_detection` (`detection_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `chat_session` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `patient_id` BIGINT NOT NULL,
  `doctor_id` BIGINT DEFAULT NULL,
  `status` INT DEFAULT 0 COMMENT '0杩涜涓?1宸茬粨鏉?,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_chat_patient` (`patient_id`),
  KEY `idx_chat_doctor` (`doctor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `chat_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `session_id` BIGINT NOT NULL,
  `sender_id` BIGINT NOT NULL,
  `sender_role` VARCHAR(16) NOT NULL COMMENT 'PATIENT / DOCTOR',
  `content` TEXT NOT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_msg_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `feedback` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `content` TEXT NOT NULL,
  `image_url` VARCHAR(1024) DEFAULT NULL,
  `reply` TEXT,
  `status` INT DEFAULT 0 COMMENT '0寰呭洖澶?1宸插洖澶?,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_feedback_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `knowledge` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `title` VARCHAR(255) NOT NULL,
  `content` TEXT,
  `author` VARCHAR(64) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

