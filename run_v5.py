"""
启动器脚本：运行增量训练 v5，自动设置环境变量
"""
import os
import sys
import subprocess

# 设置图片基础目录
os.environ["MELO_IMG_BASE"] = r"D:\ZFile\melanoma-detection-backend\uploads"

# 训练参数
args = [
    sys.executable,
    r"D:\ZFile\Melanoma detection\training_pipeline.py",
    "--job-id", "cbb6e4f8-1234-5678-9abc-def012345678",
    "--arch", "resnet50",
    "--version", "5",
    "--epochs", "5",
    "--lr", "1e-5",
    "--batch-size", "8",
    "--min-confidence", "0.7",
]

print(f"MELO_IMG_BASE={os.environ['MELO_IMG_BASE']}")
print(f"Running: {' '.join(args)}")
print("=" * 60)

result = subprocess.run(args, cwd=r"D:\ZFile\Melanoma detection")
sys.exit(result.returncode)
