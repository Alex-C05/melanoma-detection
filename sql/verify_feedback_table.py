# -*- coding: utf-8 -*-
import subprocess

cmd = [
    r"mysql",
    "--default-character-set=utf8mb4",
    "-u", "root",
    "-p507024",
    "melanin",
    "-e", "SHOW TABLES LIKE 'detection_feedback';"
]

result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, shell=False)
print("STDOUT:", result.stdout.decode("utf-8", errors="replace"))
print("STDERR:", result.stderr.decode("utf-8", errors="replace"))
print("Return code:", result.returncode)
