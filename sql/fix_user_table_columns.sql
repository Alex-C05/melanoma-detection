-- 当登录报错 Unknown column 'user_name' in 'field list' 时执行本脚本。
-- 若某列已存在，对应语句会报错 Duplicate column，跳过该行即可。

ALTER TABLE `user` ADD COLUMN `user_name` VARCHAR(64) DEFAULT NULL COMMENT '姓名' AFTER `id`;
ALTER TABLE `user` ADD COLUMN `user_account` VARCHAR(255) NOT NULL COMMENT '登录账号';
ALTER TABLE `user` ADD COLUMN `user_password` VARCHAR(255) DEFAULT NULL COMMENT '密码(BCrypt)';
ALTER TABLE `user` ADD COLUMN `user_phone` VARCHAR(32) DEFAULT NULL;
ALTER TABLE `user` ADD COLUMN `user_avatar` VARCHAR(512) DEFAULT NULL;
ALTER TABLE `user` ADD COLUMN `user_role` VARCHAR(32) DEFAULT 'ROLE_USER' COMMENT 'ROLE_USER / ROLE_DOCTOR / ROLE_ADMIN';
ALTER TABLE `user` ADD COLUMN `user_status` BIGINT DEFAULT 1 COMMENT '1正常 0禁用';
ALTER TABLE `user` ADD COLUMN `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE `user` ADD COLUMN `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

-- 若表是空的或需测试账号，可执行（与 melanin.sql 一致，密码均为 password）：
-- INSERT INTO `user` (`user_name`, `user_account`, `user_password`, `user_role`, `user_status`) VALUES
-- ('系统管理员', 'admin', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_ADMIN', 1),
-- ('张医生', 'doctor1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_DOCTOR', 1),
-- ('李患者', 'patient1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_USER', 1);
