"""
YOLOv10 训练（Ultralytics）- GPU 优化版本。请先运行 prepare_melanoma_dataset.py 生成 melanoma_yolo_dataset/data.yaml

用法:
  python train_yolov10.py
  python train_yolov10.py --model yolov10m.pt --epochs 100 --batch 16

GPU 训练参数优化（RTX 4060 8GB）:
  - batch 16-32: 8GB 显存推荐
  - imgsz 640: 标准尺寸
  - amp=True: 混合精度训练，加速且省显存

官方预训练权重首次运行会自动下载；也可自行放置 .pt 文件到当前目录。
"""
from __future__ import annotations

import argparse
from pathlib import Path


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", type=str, default="melanoma_yolo_dataset/data.yaml")
    ap.add_argument("--model", type=str, default="yolov10m.pt", help="yolov10n/s/m/l/x 等")
    ap.add_argument("--epochs", type=int, default=100)
    ap.add_argument("--imgsz", type=int, default=640)
    ap.add_argument("--batch", type=int, default=8)
    ap.add_argument("--device", type=str, default="0", help="GPU设备号，0表示第一块GPU")
    ap.add_argument("--project", type=str, default="runs/yolov10_melanoma")
    ap.add_argument("--name", type=str, default="train")
    ap.add_argument("--patience", type=int, default=20, help="早停耐心值")
    ap.add_argument("--optimizer", type=str, default="AdamW", help="优化器: SGD/Adam/AdamW")
    ap.add_argument("--lr0", type=float, default=0.001, help="初始学习率")
    ap.add_argument("--lrf", type=float, default=0.01, help="最终学习率 = lr0 * lrf")
    ap.add_argument("--momentum", type=float, default=0.937, help="SGD动量/Adam beta1")
    ap.add_argument("--weight_decay", type=float, default=0.0005, help="权重衰减")
    ap.add_argument("--warmup_epochs", type=int, default=3, help="预热轮数")
    ap.add_argument("--close_mosaic", type=int, default=10, help="最后N轮关闭马赛克增强")
    args = ap.parse_args()

    data_path = Path(args.data)
    if not data_path.is_file():
        raise SystemExit(f"未找到数据配置: {data_path.resolve()}，请先运行 prepare_melanoma_dataset.py")

    from ultralytics import YOLO
    import torch

    print(f"=" * 50)
    print(f"GPU 训练配置")
    print(f"=" * 50)
    print(f"GPU 设备: {torch.cuda.get_device_name(0) if torch.cuda.is_available() else 'CPU'}")
    print(f"显存: {torch.cuda.get_device_properties(0).total_memory / 1024**3:.1f} GB" if torch.cuda.is_available() else "")
    print(f"训练集: {args.data}")
    print(f"模型: {args.model}")
    print(f"Epochs: {args.epochs}")
    print(f"Batch Size: {args.batch}")
    print(f"图像尺寸: {args.imgsz}")
    print(f"=" * 50)

    model = YOLO(args.model)
    results = model.train(
        data=str(data_path),
        epochs=args.epochs,
        imgsz=args.imgsz,
        batch=args.batch,
        device=args.device,
        project=args.project,
        name=args.name,
        exist_ok=True,
        optimizer=args.optimizer,
        lr0=args.lr0,
        lrf=args.lrf,
        momentum=args.momentum,
        weight_decay=args.weight_decay,
        warmup_epochs=args.warmup_epochs,
        close_mosaic=args.close_mosaic,
        patience=args.patience,
        amp=False,
        cache="disk",
        workers=4,
        verbose=True,
    )
    print("\n" + "=" * 50)
    print("训练结束！")
    print(f"最佳权重: {Path(args.project) / args.name / 'weights' / 'best.pt'}")
    print(f"最终权重: {Path(args.project) / args.name / 'weights' / 'last.pt'}")
    print("=" * 50)


if __name__ == "__main__":
    main()
