-- =============================================
-- 检测结果用户反馈表
-- 用户可以对 AI 检测结果点赞（准确）或点叉（不准确）
-- 这些反馈数据可用于增量学习微调模型
-- =============================================
DROP TABLE IF EXISTS `detection_feedback`;

CREATE TABLE `detection_feedback` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `detection_id` BIGINT NOT NULL COMMENT '关联的检测记录ID',
  `user_id` BIGINT NOT NULL COMMENT '提交反馈的用户ID',
  `vote` INT NOT NULL COMMENT '1=点赞(准确) 0=点叉(不准确)',
  `comment` TEXT DEFAULT NULL COMMENT '用户可选的文字补充说明',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_df_detection` (`detection_id`),
  KEY `idx_df_user` (`user_id`),
  KEY `idx_df_vote` (`vote`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='检测结果用户反馈表';
