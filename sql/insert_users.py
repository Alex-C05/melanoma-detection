import sys
import os

# Find mysql executable
mysql = r"D:\MySQL\MySQL Server 8.0\bin\mysql.exe"
db = "melanin"
user = "root"
password = "507024"

sql = """INSERT INTO `user` (`user_name`, `user_account`, `user_password`, `user_role`, `user_status`) VALUES
('系统管理员', 'admin', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_ADMIN', 1),
('张医生', 'doctor1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_DOCTOR', 1),
('李患者', 'patient1', '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2.uheWG/igi', 'ROLE_USER', 1);
"""

# Write to temp file as UTF-8
sql_file = r"d:\ZFile\melanoma-detection-backend\sql\user_insert_utf8.sql"
with open(sql_file, "w", encoding="utf-8") as f:
    f.write(sql)

print(f"SQL file written: {sql_file}")

# Execute via mysql
cmd = f'"{mysql}" -u {user} -p{password} --default-character-set=utf8mb4 {db} < "{sql_file}"'
print(f"Executing: {cmd}")
result = os.system(cmd)
print(f"Exit code: {result}")

if result == 0:
    print("SUCCESS!")
    # Verify
    verify_cmd = f'"{mysql}" -u {user} -p{password} --default-character-set=utf8mb4 {db} -e "SELECT user_account, user_name, user_role FROM user;"'
    os.system(verify_cmd)
else:
    print("FAILED!")
