CREATE TABLE `training_job` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `job_id` VARCHAR(64) NOT NULL COMMENT 'UUID任务ID',
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING\/RUNNING\/COMPLETED\/FAILED',
  `trigger_type` VARCHAR(16) NOT NULL COMMENT 'AUTO\/MANUAL',
  `feedback_count` INT DEFAULT 0 COMMENT '训练所用反馈样本数',
  `arch` VARCHAR(32) DEFAULT 'resnet50' COMMENT '模型架构',
  `version` INT DEFAULT 1 COMMENT '训练版本号',
  `best_f1` DOUBLE DEFAULT NULL COMMENT '最优验证F1',
  `best_accuracy` DOUBLE DEFAULT NULL COMMENT '最优准确率',
  `precision_` DOUBLE DEFAULT NULL COMMENT '精确率',
  `recall_` DOUBLE DEFAULT NULL COMMENT '召回率',
  `model_path` VARCHAR(512) DEFAULT NULL COMMENT '新权重文件路径',
  `report_json` TEXT COMMENT '评估报告JSON',
  `started_at` DATETIME DEFAULT NULL COMMENT '开始时间',
  `completed_at` DATETIME DEFAULT NULL COMMENT '完成时间',
  `error_message` TEXT COMMENT '错误信息',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_job_id` (`job_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `feedback_trained_flag` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `last_trained_feedback_id` BIGINT NOT NULL DEFAULT 0 COMMENT '上次训练截止的feedback_id',
  `last_trained_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '上次训练时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
