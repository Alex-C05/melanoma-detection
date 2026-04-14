@echo off
set MELO_IMG_BASE=D:\ZFile\melanoma-detection-backend\uploads
cd /d "D:\ZFile\Melanoma detection"
"D:\ZFile\Melanoma detection\.venv\Scripts\python.exe" "D:\ZFile\Melanoma detection\training_pipeline.py" --job-id cbb6e4f8-1234-5678-9abc-def012345678 --arch resnet50 --version 5 --epochs 5 --lr 1e-5 --batch-size 8 --min-confidence 0.7
