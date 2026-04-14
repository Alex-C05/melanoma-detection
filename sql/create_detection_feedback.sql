-- detection_feedback 表结构（单独执行）
CREATE TABLE IF NOT EXISTS `detection_feedback` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `detection_id` BIGINT NOT NULL COMMENT '对应的检测记录ID',
  `user_id` BIGINT NOT NULL COMMENT '反馈用户ID',
  `vote` INT DEFAULT NULL COMMENT '1=点赞(准确) 0=点叉(不准确)',
  `comment` TEXT COMMENT '用户可选文字说明',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_fb_detection` (`detection_id`),
  KEY `idx_fb_user` (`user_id`),
  KEY `idx_fb_detection_user` (`detection_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
