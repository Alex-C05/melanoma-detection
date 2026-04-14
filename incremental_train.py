"""
增量学习 / 在线学习脚本

使用用户反馈数据对 ConvNeXt V2 / ResNet50 分类模型进行微调（Fine-tuning）。

使用方式:
    # 使用反馈数据集微调 ConvNeXt V2
    python incremental_train.py \
        --arch convnextv2_base \
        --feedback-data feedback_dataset \
        --pretrained-weights predict/convnextv2_base.pth \
        --output incremental_weights/convnextv2_v2.pth \
        --epochs 5 --lr 1e-5 --batch-size 8

    # 使用反馈数据集微调 ResNet50
    python incremental_train.py \
        --arch resnet50 \
        --feedback-data feedback_dataset \
        --pretrained-weights predict/resnet50_best_model.pth \
        --output incremental_weights/resnet50_v2.pth \
        --epochs 5 --lr 1e-5 --batch-size 16

训练过程:
    1. 从 annotations.json 读取反馈图片路径和标签
    2. 根据 user_vote 构造伪标签（与 AI 结果一致的 vote=1 样本更可信）
    3. 对 ConvNeXt V2 / ResNet50 进行微调
    4. 保存新权重并输出验证指标

伪标签策略:
    - vote=1（用户认为准确）: 标签 = AI 分类结果，置信度权重提升
    - vote=0（用户认为不准确）: 标签 = 反转 AI 分类结果
    - 样本权重: vote=1 的样本权重 1.0，vote=0 的样本权重 1.2（不准确样本更有训练价值）
"""
from __future__ import annotations

import argparse
import json
import math
import os
import random
import shutil
import sys
from pathlib import Path

import numpy as np
import torch
import torch.nn as nn
import torch.nn.functional as F
from PIL import Image
from torch.utils.data import DataLoader, Dataset, WeightedRandomSampler
from torch.optim import AdamW
from tqdm import tqdm

try:
    import timm
except ImportError:
    timm = None


# ---------- 可调参数 ----------
DATA_ROOT = Path("feedback_dataset")
DEFAULT_OUTPUT_DIR = Path("incremental_weights")
DEFAULT_ARCH = os.environ.get("MELO_CLS_ARCH", "resnet50")
DEFAULT_IMG_SIZE = int(os.environ.get("MELO_CLS_IMG_SIZE", "224"))


# ---------- Dataset ----------
class FeedbackDataset(Dataset):
    """加载反馈数据集中的图片，label 由 AI 结果 + user_vote 决定。"""

    def __init__(self, annotations: list[dict], img_dir: Path, transform, img_size: int):
        self.samples = []
        self.img_dir = img_dir
        self.transform = transform
        self.img_size = img_size

        for ann in annotations:
            img_path = img_dir / ann["file_name"]
            if not img_path.exists():
                continue

            ai_cls = ann.get("ai_class", "")
            vote = ann.get("user_vote", 1)

            # vote=1: 认为 AI 准确，label = AI 结果
            # vote=0: 认为 AI 不准确，label = 反转结果
            if vote == 1:
                label = 1 if ai_cls == "malignant" else 0
                weight = 1.0
            else:
                label = 0 if ai_cls == "malignant" else 1
                weight = 1.2

            self.samples.append({
                "path": img_path,
                "label": label,
                "weight": weight,
                "ai_confidence": ann.get("ai_confidence"),
                "vote": vote,
            })

    def __len__(self):
        return len(self.samples)

    def __getitem__(self, idx):
        s = self.samples[idx]
        img = Image.open(s["path"]).convert("RGB")
        img = self.transform(img)
        return img, s["label"], s["weight"]


def collate_fn(batch):
    imgs, labels, weights = zip(*batch)
    imgs = torch.stack(imgs)
    labels = torch.tensor(labels, dtype=torch.float32)
    weights = torch.tensor(weights, dtype=torch.float32)
    return imgs, labels, weights


def get_transform(img_size, is_training=True):
    from torchvision import transforms
    if is_training:
        return transforms.Compose([
            transforms.Resize(int(img_size * 1.14)),
            transforms.RandomResizedCrop(img_size, scale=(0.8, 1.0)),
            transforms.RandomHorizontalFlip(),
            transforms.RandomVerticalFlip(),
            transforms.ColorJitter(brightness=0.2, contrast=0.2),
            transforms.ToTensor(),
            transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
        ])
    return transforms.Compose([
        transforms.Resize(int(img_size * 1.14)),
        transforms.CenterCrop(img_size),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])


# ---------- 模型加载 ----------
def build_model(arch: str, pretrained_path: str, device):
    arch = arch.lower().strip()
    if arch == "resnet50":
        from torchvision.models import resnet50
        model = resnet50(weights=None)
        model.fc = nn.Linear(model.fc.in_features, 1)
        if pretrained_path and os.path.isfile(pretrained_path):
            state = torch.load(pretrained_path, map_location=device, weights_only=True)
            state = {k[7:] if k.startswith("module.") else k: v for k, v in state.items()}
            model.load_state_dict(state, strict=False)
            print(f"[INFO] ResNet50 预训练权重已加载: {pretrained_path}")
    else:
        if timm is None:
            raise RuntimeError("需要 timm 库: pip install timm")
        model = timm.create_model(arch, pretrained=False, num_classes=1)
        if pretrained_path and os.path.isfile(pretrained_path):
            state = torch.load(pretrained_path, map_location=device)
            if isinstance(state, dict) and "state_dict" in state:
                state = state["state_dict"]
            state = {k.replace("module.", "") if k.startswith("module.") else k: v for k, v in state.items()}
            model.load_state_dict(state, strict=False)
            print(f"[INFO] {arch} 预训练权重已加载: {pretrained_path}")
    model.to(device)
    return model


# ---------- 训练 ----------
def train_epoch(model, loader, optimizer, criterion, device, epoch, total_epochs):
    model.train()
    running_loss = 0.0
    correct = 0
    total = 0

    pbar = tqdm(loader, desc=f"Epoch {epoch}/{total_epochs} [Train]")
    for imgs, labels, weights in pbar:
        imgs = imgs.to(device)
        labels = labels.to(device).unsqueeze(1)
        weights = weights.to(device).unsqueeze(1)

        optimizer.zero_grad()
        logits = model(imgs)
        loss = (criterion(logits, labels) * weights).mean()
        loss.backward()
        optimizer.step()

        running_loss += loss.item() * imgs.size(0)
        preds = (torch.sigmoid(logits) >= 0.5).float()
        correct += (preds == labels).sum().item()
        total += labels.size(0)

        pbar.set_postfix({"loss": f"{loss.item():.4f}"})

    return running_loss / total, correct / total


@torch.no_grad()
def validate(model, loader, device):
    model.eval()
    correct = 0
    total = 0
    tp = fp = fn = tn = 0

    for imgs, labels, weights in tqdm(loader, desc="Validating"):
        imgs = imgs.to(device)
        labels = labels.to(device)
        logits = model(imgs)
        preds = (torch.sigmoid(logits) >= 0.5).float()

        correct += (preds.squeeze() == labels).sum().item()
        total += labels.size(0)

        tp += ((preds == 1) & (labels == 1)).sum().item()
        fp += ((preds == 1) & (labels == 0)).sum().item()
        fn += ((preds == 0) & (labels == 1)).sum().item()
        tn += ((preds == 0) & (labels == 0)).sum().item()

    acc = correct / total if total > 0 else 0
    precision = tp / (tp + fp) if (tp + fp) > 0 else 0
    recall = tp / (tp + fn) if (tp + fn) > 0 else 0
    f1 = 2 * precision * recall / (precision + recall) if (precision + recall) > 0 else 0
    return {"accuracy": acc, "precision": precision, "recall": recall, "f1": f1,
            "tp": tp, "fp": fp, "fn": fn, "tn": tn}


def train(args):
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print(f"[INFO] 使用设备: {device}")

    output_dir = Path(args.output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)
    output_path = output_dir / f"{args.arch}_feedback_v{args.version}.pth"
    output_dir.mkdir(parents=True, exist_ok=True)

    ann_path = Path(args.feedback_data) / "annotations.json"
    if not ann_path.exists():
        print(f"[ERROR] 标注文件不存在: {ann_path}")
        sys.exit(1)

    with open(ann_path, encoding="utf-8") as f:
        meta = json.load(f)

    annotations = meta.get("images", [])
    if not annotations:
        print("[ERROR] 反馈数据集为空")
        sys.exit(1)

    print(f"[INFO] 共 {len(annotations)} 条反馈样本")
    vote1 = sum(1 for a in annotations if a.get("user_vote") == 1)
    vote0 = sum(1 for a in annotations if a.get("user_vote") == 0)
    print(f"  ├── 点赞(准确): {vote1}")
    print(f"  └── 点叉(不准确): {vote0}")

    img_dir = Path(args.feedback_data) / "images"

    # 随机划分 8:2 训练/验证
    random.seed(42)
    indices = list(range(len(annotations)))
    random.shuffle(indices)
    split = int(len(indices) * 0.8)
    train_ann = [annotations[i] for i in indices[:split]]
    val_ann = [annotations[i] for i in indices[split:]]

    print(f"[INFO] 训练集: {len(train_ann)}, 验证集: {len(val_ann)}")

    train_ds = FeedbackDataset(train_ann, img_dir, get_transform(args.img_size, True), args.img_size)
    val_ds = FeedbackDataset(val_ann, img_dir, get_transform(args.img_size, False), args.img_size)

    train_loader = DataLoader(train_ds, batch_size=args.batch_size, shuffle=True,
                              num_workers=2, collate_fn=collate_fn, drop_last=True)
    val_loader = DataLoader(val_ds, batch_size=args.batch_size, shuffle=False,
                            num_workers=2, collate_fn=collate_fn)

    model = build_model(args.arch, args.pretrained_weights, device)

    optimizer = AdamW(model.parameters(), lr=args.lr, weight_decay=args.weight_decay)
    num_steps = len(train_loader) * args.epochs
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, T_max=num_steps)
    criterion = F.binary_cross_entropy_with_logits

    best_f1 = 0.0
    best_metrics = {}

    for epoch in range(1, args.epochs + 1):
        train_loss, train_acc = train_epoch(model, train_loader, optimizer, criterion, device, epoch, args.epochs)
        scheduler.step()

        val_metrics = validate(model, val_loader, device)
        val_f1 = val_metrics["f1"]

        print(f"\n[Epoch {epoch}/{args.epochs}] "
              f"Train Loss={train_loss:.4f} Acc={train_acc:.4f} | "
              f"Val Acc={val_metrics['accuracy']:.4f} "
              f"Prec={val_metrics['precision']:.4f} "
              f"Rec={val_metrics['recall']:.4f} "
              f"F1={val_f1:.4f}")

        if val_f1 > best_f1:
            best_f1 = val_f1
            best_metrics = val_metrics.copy()
            torch.save(model.state_dict(), output_path)
            print(f"  [SAVE] 已保存最优权重 → {output_path}")

    print("\n" + "=" * 50)
    print(f"训练完成！最优 F1={best_f1:.4f}")
    print(f"最优验证指标: {best_metrics}")
    print(f"权重文件: {output_path}")
    print("=" * 50)

    # 生成评估报告
    report_path = output_dir / f"eval_report_v{args.version}.json"
    with open(report_path, "w", encoding="utf-8") as f:
        json.dump({
            "arch": args.arch,
            "version": args.version,
            "epochs": args.epochs,
            "lr": args.lr,
            "batch_size": args.batch_size,
            "total_feedback_samples": len(annotations),
            "vote1_count": vote1,
            "vote0_count": vote0,
            "train_samples": len(train_ann),
            "val_samples": len(val_ann),
            "best_val_f1": round(best_f1, 4),
            "best_metrics": {k: round(v, 4) if isinstance(v, float) else v for k, v in best_metrics.items()},
        }, f, ensure_ascii=False, indent=2)
    print(f"[INFO] 评估报告已保存: {report_path}")


if __name__ == "__main__":
    p = argparse.ArgumentParser(description="反馈数据增量学习（ConvNeXt V2 / ResNet50 微调）")
    p.add_argument("--arch", default=DEFAULT_ARCH,
                   help=f"模型架构 (resnet50 / convnextv2_base 等)，默认 {DEFAULT_ARCH}")
    p.add_argument("--pretrained-weights", default="",
                   help="预训练权重路径（可选，不传则从头训练）")
    p.add_argument("--feedback-data", default=str(DATA_ROOT),
                   help="feedback_dataset.py 导出的数据集目录")
    p.add_argument("--output-dir", default=str(DEFAULT_OUTPUT_DIR),
                   help="输出权重目录")
    p.add_argument("--output-path", default="",
                   help="完整输出权重路径（覆盖 output-dir）")
    p.add_argument("--version", type=int, default=1,
                   help="版本号，用于生成文件名")
    p.add_argument("--epochs", type=int, default=5)
    p.add_argument("--lr", type=float, default=1e-5)
    p.add_argument("--weight-decay", type=float, default=1e-4)
    p.add_argument("--batch-size", type=int, default=8)
    p.add_argument("--img-size", type=int, default=DEFAULT_IMG_SIZE)
    args = p.parse_args()

    if args.output_path:
        DEFAULT_OUTPUT_DIR = Path(args.output_path).parent
        DEFAULT_OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

    train(args)
