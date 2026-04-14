# -*- coding: utf-8 -*-
import subprocess

sql = open(r"d:\ZFile\melanoma-detection-backend\sql\training_tables.sql", "r", encoding="utf-8").read()

sql_file = r"d:\ZFile\melanoma-detection-backend\sql\_tmp_training_tables.sql"
with open(sql_file, "w", encoding="utf-8") as f:
    f.write(sql)

cmd = [
    r"mysql",
    "--default-character-set=utf8mb4",
    "-u", "root",
    "-p507024",
    "melanin"
]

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
