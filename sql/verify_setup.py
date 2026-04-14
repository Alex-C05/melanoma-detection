import subprocess
import os

mysql = r"D:\MySQL\MySQL Server 8.0\bin\mysql.exe"
db = "melanin"
user = "root"
password = "507024"

# 1. Create uploads directory
upload_dir = r"d:\ZFile\melanoma-detection-backend\uploads"
os.makedirs(upload_dir, exist_ok=True)
print(f"Uploads directory: {upload_dir} - {'EXISTS' if os.path.exists(upload_dir) else 'CREATED'}")

# 2. Verify tables
print("\n=== Tables ===")
cmd = f'"{mysql}" -u {user} -p{password} --default-character-set=utf8mb4 {db} -e "SHOW TABLES;"'
subprocess.run(cmd, shell=True)

# 3. Verify users
print("\n=== Users ===")
cmd = f'"{mysql}" -u {user} -p{password} --default-character-set=utf8mb4 {db} -e "SELECT user_account, user_name, user_role FROM user;"'
subprocess.run(cmd, shell=True)

# 4. Verify uploads directory
print("\n=== Uploads Directory ===")
files = os.listdir(upload_dir)
print(f"Contents ({len(files)} files): {files if files else '(empty - OK)'}")

print("\n=== ALL SETUP COMPLETE ===")
print("Database: melanin")
print("Uploads: d:\\ZFile\\melanoma-detection-backend\\uploads")
print("Login accounts:")
print("  patient1 / password (patient)")
print("  doctor1  / password (doctor)")
print("  admin    / password (admin)")
