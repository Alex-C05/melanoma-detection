-- 恢复默认测试账号（密码均为 password，BCrypt）
-- 在 MySQL 中执行：mysql -u root -p --default-character-set=utf8mb4 melanin < reseed_test_users.sql

USE melanin;

INSERT INTO `user` (`user_name`, `user_account`, `user_password`, `user_role`, `user_status`) VALUES
('系统管理员', 'admin', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_ADMIN', 1),
('张医生', 'doctor1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_DOCTOR', 1),
('李患者', 'patient1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_USER', 1)
ON DUPLICATE KEY UPDATE
  `user_password` = VALUES(`user_password`),
  `user_role`     = VALUES(`user_role`),
  `user_status`   = VALUES(`user_status`),
  `user_name`     = VALUES(`user_name`);
