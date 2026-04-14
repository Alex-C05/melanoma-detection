# -*- coding: utf-8 -*-
import subprocess
import sys

sql = """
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
"""

sql_file = r"d:\ZFile\melanoma-detection-backend\sql\_tmp_create_feedback.sql"
with open(sql_file, "w", encoding="utf-8") as f:
    f.write(sql)

cmd = [
    r"mysql",
    "--default-character-set=utf8mb4",
    "-u", "root",
    "-p507024",
    "melanin"
]

try:
    with open(sql_file, "rb") as fin:
        result = subprocess.run(
            cmd,
            stdin=fin,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            shell=False
        )
    print("STDOUT:", result.stdout.decode("utf-8", errors="replace"))
    print("STDERR:", result.stderr.decode("utf-8", errors="replace"))
    print("Return code:", result.returncode)
except Exception as e:
    print("Error:", e)
