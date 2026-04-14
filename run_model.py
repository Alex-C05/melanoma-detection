"""
本地最小推理脚本：加载分类权重，对单张图片输出 JSON 风格结果。
可选：加载 YOLOv10，先检测再分类。

环境变量:
  MELO_CLS_WEIGHTS  分类权重路径，默认 predict/resnet50_best_model.pth
  MELO_YOLO_WEIGHTS   检测权重，默认 yolov10m.pt（首次由 ultralytics 自动下载）
  MELO_USE_YOLO      设为 1 启用 YOLOv10 检测框裁剪

用法:
  python run_model.py --image path/to.jpg
  python run_model.py --image path/to.jpg --yolo
"""
from __future__ import annotations

import argparse
import json
import os
import time

import torch

from melo_inference import load_classifier, load_yolo, predict_image_path


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--image", "-i", required=True, help="图片路径")
    ap.add_argument("--yolo", action="store_true", help="启用 YOLOv10 检测框裁剪")
    ap.add_argument(
        "--cls-weights",
        default=os.environ.get("MELO_CLS_WEIGHTS", os.path.join("predict", "resnet50_best_model.pth")),
    )
    ap.add_argument(
        "--yolo-weights",
        default=os.environ.get("MELO_YOLO_WEIGHTS", "yolov10m.pt"),
    )
    args = ap.parse_args()

    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    t0 = time.perf_counter()
    model = load_classifier(args.cls_weights, device)

    if args.yolo:
        yolo = load_yolo(args.yolo_weights)
        name, pmal, conf = predict_image_path(model, args.image, device)
        out = {
            "class": name,
            "class_cn": "恶性" if name == "malignant" else "良性",
            "prob_malignant": round(pmal, 6),
            "confidence": round(conf, 6),
            "used_detection_crop": True,
            "inference_time_ms": round((time.perf_counter() - t0) * 1000, 2),
        }
    else:
        name, pmal, conf = predict_image_path(model, args.image, device)
        out = {
            "class": name,
            "class_cn": "恶性" if name == "malignant" else "良性",
            "prob_malignant": round(pmal, 6),
            "confidence": round(conf, 6),
            "inference_time_ms": round((time.perf_counter() - t0) * 1000, 2),
        }

    print(json.dumps(out, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
