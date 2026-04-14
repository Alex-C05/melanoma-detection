"""
端到端训练管道脚本

整合 feedback_dataset.py + incremental_train.py，执行以下步骤：
1. 从 MySQL 导出反馈数据
2. 执行增量训练
3. 生成评估报告

使用方式:
    python training_pipeline.py --job-id <uuid> --arch resnet50 --version 1

依赖:
    pip install mysql-connector-python tqdm torch torchvision timm
"""
from __future__ import annotations

import argparse
import json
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
from torch.utils.data import DataLoader, Dataset
from torch.optim import AdamW
from tqdm import tqdm

try:
    import timm
except ImportError:
    timm = None

try:
    import mysql.connector as _mc
except ImportError:
    _mc = None

SCRIPT_DIR = Path(__file__).parent.resolve()
DEFAULT_FEEDBACK_DIR = SCRIPT_DIR / "feedback_dataset"
DEFAULT_OUTPUT_DIR = SCRIPT_DIR / "incremental_weights"
DB_HOST = os.environ.get("MELO_DB_HOST", "127.0.0.1")
DB_PORT = int(os.environ.get("MELO_DB_PORT", "3306"))
DB_USER = os.environ.get("MELO_DB_USER", "root")
DB_PASS = os.environ.get("MELO_DB_PASS", "507024")
DB_NAME = os.environ.get("MELO_DB_NAME", "melanin")
IMG_BASE_DIR = Path(os.environ.get("MELO_IMG_BASE", "uploads"))


def log(msg):
    print(f"[{__name__}] {msg}", flush=True)


def parse_ai_result(text):
    if not text:
        return None, None
    try:
        if isinstance(text, bytes):
            try:
                text = text.decode("utf-8")
            except UnicodeDecodeError:
                text = text.decode("gbk").decode("utf-8", errors="replace")
        elif isinstance(text, str):
            try:
                text.encode("utf-8")
            except UnicodeEncodeError:
                text = text.encode("gbk", errors="replace").decode("utf-8", errors="replace")
    except Exception:
        pass
    cls = None
    for pat, val in [("恶性", "malignant"), ("良性", "benign")]:
        if pat in text:
            cls = val
            break
    if cls is None:
        return None, None
    import re
    m = re.search(r"Confidence:\s*([\d.]+)", text, re.IGNORECASE)
    if not m:
        m = re.search(r"\(([\d.]+)%\)", text)
    conf = float(m.group(1)) / 100 if m else None
    return cls, conf


def export_feedback(output_dir: Path, min_confidence: float):
    output_dir.mkdir(parents=True, exist_ok=True)
    img_dir = output_dir / "images"
    img_dir.mkdir(parents=True, exist_ok=True)

    if _mc is None:
        raise RuntimeError("mysql-connector-python 未安装: pip install mysql-connector-python")

    conn = _mc.connect(
        host=DB_HOST, port=DB_PORT,
        user=DB_USER, password=DB_PASS,
        database=DB_NAME, charset="utf8mb4"
    )
    cursor = conn.cursor(dictionary=True)

    cursor.execute("""
        SELECT df.id AS feedback_id, df.detection_id, df.user_id, df.vote,
               df.comment, df.create_time AS feedback_time,
               dr.image_url, dr.ai_result, dr.create_time AS detect_time,
               u.user_name
        FROM detection_feedback df
        JOIN detection_record dr ON df.detection_id = dr.id
        JOIN user u ON df.user_id = u.id
        ORDER BY df.create_time DESC
    """)
    rows = cursor.fetchall()
    cursor.close()
    conn.close()

    log(f"共获取 {len(rows)} 条反馈记录")

    annotations = []
    img_counter = 0
    low_conf_count = 0
    missing_count = 0
    no_cls_count = 0

    for row in rows:
        ai_raw = row.get("ai_result", "") or ""
        log(f"  DBG fid={row['feedback_id']} ai_result={repr(ai_raw[:60])}")
        cls, conf = parse_ai_result(ai_raw)
        log(f"  -> cls={cls} conf={conf}")
        if cls is None:
            no_cls_count += 1
            continue
        if conf is not None and conf < min_confidence:
            low_conf_count += 1
            continue

        img_url: str = row["image_url"] or ""
        # 去掉前导 /，统一为相对路径
        if img_url.startswith("/"):
            img_url = img_url.lstrip("/")
        # IMG_BASE_DIR 可能是：
        #   1. 绝对路径 "D:\ZFile\melanoma-detection-backend\uploads"（Java配置推荐值）
        #   2. 相对路径 "uploads"（默认fallback）
        # 数据库中的 img_url 是 "uploads/xxx.jpg" 或 "/uploads/xxx.jpg"
        # 当 IMG_BASE_DIR.name == "uploads" 时，img_url 中的 "uploads/" 前缀需要去掉
        base_name = IMG_BASE_DIR.name.lower()
        if base_name == "uploads":
            if img_url.startswith("uploads/"):
                img_url = img_url[8:]  # 去掉 "uploads/"
        local_path = IMG_BASE_DIR / img_url
        log(f"  DBG img={img_url} -> local={local_path} exists={local_path.exists()}")
        if not local_path.exists():
            missing_count += 1
            continue

        img_counter += 1
        ext = local_path.suffix or ".jpg"
        new_name = f"{img_counter:06d}{ext}"
        dest_path = img_dir / new_name
        try:
            shutil.copy2(local_path, dest_path)
        except Exception:
            continue

        vote_label = 1 if row["vote"] == 1 else 0
        item = {
            "id": img_counter,
            "file_name": new_name,
            "ai_class": cls,
            "ai_confidence": round(conf, 4) if conf else None,
            "user_vote": vote_label,
            "detection_id": row["detection_id"],
            "user_id": row["user_id"],
        }
        annotations.append(item)

    ann_file = output_dir / "annotations.json"
    with open(ann_file, "w", encoding="utf-8") as f:
        json.dump({
            "total_samples": len(annotations),
            "vote_1_count": sum(1 for a in annotations if a["user_vote"] == 1),
            "vote_0_count": sum(1 for a in annotations if a["user_vote"] == 0),
            "min_confidence_filter": min_confidence,
            "low_confidence_skipped": low_conf_count,
            "no_cls_skipped": no_cls_count,
            "missing_image_skipped": missing_count,
            "images": annotations,
        }, f, ensure_ascii=False, indent=2)

    log(f"导出完成: {len(annotations)} 条可用样本 "
        f"(准确={sum(1 for a in annotations if a['user_vote']==1)} "
        f"不准确={sum(1 for a in annotations if a['user_vote']==0)}; "
        f"跳过: 无分类={no_cls_count} 低置信度={low_conf_count} 图片缺失={missing_count})")
    return len(annotations), no_cls_count, low_conf_count, missing_count


class FeedbackDataset(Dataset):
    def __init__(self, annotations, img_dir, transform, img_size):
        self.samples = []
        self.img_dir = img_dir
        self.transform = transform
        for ann in annotations:
            img_path = img_dir / ann["file_name"]
            if not img_path.exists():
                continue
            ai_cls = ann.get("ai_class", "")
            vote = ann.get("user_vote", 1)
            if vote == 1:
                label = 1 if ai_cls == "malignant" else 0
                weight = 1.0
            else:
                label = 0 if ai_cls == "malignant" else 1
                weight = 1.2
            self.samples.append({"path": img_path, "label": label, "weight": weight})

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


def _torch_load_compat(path, device):
    """兼容 PyTorch 2.0 以下版本（无 weights_only 参数）。"""
    try:
        return torch.load(path, map_location=device, weights_only=True)
    except TypeError:
        return torch.load(path, map_location=device)


def build_model(arch, pretrained_path, device):
    arch = arch.lower().strip()
    if arch == "resnet50":
        from torchvision.models import resnet50
        model = resnet50(weights=None)
        model.fc = nn.Linear(model.fc.in_features, 1)
        if pretrained_path and os.path.isfile(pretrained_path):
            state = _torch_load_compat(pretrained_path, device)
            state = {k[7:] if k.startswith("module.") else k: v for k, v in state.items()}
            model.load_state_dict(state, strict=False)
            log(f"ResNet50 预训练权重已加载: {pretrained_path}")
    else:
        if timm is None:
            raise RuntimeError("需要 timm: pip install timm")
        model = timm.create_model(arch, pretrained=False, num_classes=1)
        if pretrained_path and os.path.isfile(pretrained_path):
            state = _torch_load_compat(pretrained_path, device)
            if isinstance(state, dict) and "state_dict" in state:
                state = state["state_dict"]
            state = {k.replace("module.", "") if k.startswith("module.") else k: v
                     for k, v in state.items()}
            model.load_state_dict(state, strict=False)
            log(f"{arch} 预训练权重已加载: {pretrained_path}")
    model.to(device)
    return model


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
    if total == 0:
        return 0.0, 0.0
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
    precision_val = tp / (tp + fp) if (tp + fp) > 0 else 0
    recall_val = tp / (tp + fn) if (tp + fn) > 0 else 0
    f1 = 2 * precision_val * recall_val / (precision_val + recall_val) \
        if (precision_val + recall_val) > 0 else 0
    return {"accuracy": acc, "precision": precision_val, "recall": recall_val,
            "f1": f1, "tp": tp, "fp": fp, "fn": fn, "tn": tn}


def run_training(feedback_dir, output_dir, arch, pretrained_weights,
                 version, epochs, lr, weight_decay, batch_size, img_size=224):
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    log(f"使用设备: {device}")

    output_dir.mkdir(parents=True, exist_ok=True)
    output_path = output_dir / f"{arch}_feedback_v{version}.pth"

    ann_path = Path(feedback_dir) / "annotations.json"
    if not ann_path.exists():
        raise FileNotFoundError(f"标注文件不存在: {ann_path}")

    with open(ann_path, encoding="utf-8") as f:
        meta = json.load(f)
    annotations = meta.get("images", [])
    if not annotations:
        raise ValueError("反馈数据集为空")

    log(f"共 {len(annotations)} 条样本 "
        f"(准确={meta['vote_1_count']} 不准确={meta['vote_0_count']})")

    random.seed(42)
    indices = list(range(len(annotations)))
    random.shuffle(indices)
    # 分层采样：确保训练集和验证集都包含足够的正负样本
    pos_indices = [i for i, ann in enumerate(annotations) if ann.get("user_vote") == 1]
    neg_indices = [i for i, ann in enumerate(annotations) if ann.get("user_vote") == 0]
    random.shuffle(pos_indices)
    random.shuffle(neg_indices)
    # 训练集占80%，验证集占20%，各自保持类别比例
    pos_train, pos_val = pos_indices[:max(1, int(len(pos_indices) * 0.8))], pos_indices[max(1, int(len(pos_indices) * 0.8)):]
    neg_train, neg_val = neg_indices[:max(1, int(len(neg_indices) * 0.8))], neg_indices[max(1, int(len(neg_indices) * 0.8)):]
    train_ann = [annotations[i] for i in pos_train + neg_train]
    val_ann = [annotations[i] for i in pos_val + neg_val]
    log(f"分层采样 — 训练集: {len(train_ann)} (恶={len(pos_train)} 良={len(neg_train)}) "
        f"验证集: {len(val_ann)} (恶={len(pos_val)} 良={len(neg_val)})")

    img_dir = Path(feedback_dir) / "images"
    train_ds = FeedbackDataset(train_ann, img_dir, get_transform(img_size, True), img_size)
    val_ds = FeedbackDataset(val_ann, img_dir, get_transform(img_size, False), img_size)
    n_train = len(train_ds)
    n_val = len(val_ds)
    if n_train < 1:
        raise ValueError("训练集为空，请检查反馈图片是否存在且标注有效")
    train_bs = max(1, min(batch_size, n_train))
    train_drop_last = n_train > train_bs
    val_bs = max(1, min(batch_size, max(n_val, 1)))
    train_loader = DataLoader(train_ds, batch_size=train_bs, shuffle=True,
                             num_workers=2, collate_fn=collate_fn, drop_last=train_drop_last)
    val_loader = DataLoader(val_ds, batch_size=val_bs, shuffle=False,
                           num_workers=2, collate_fn=collate_fn)

    model = build_model(arch, pretrained_weights, device)
    optimizer = AdamW(model.parameters(), lr=lr, weight_decay=weight_decay)
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, T_max=len(train_loader) * epochs)
    criterion = F.binary_cross_entropy_with_logits

    best_f1 = -1.0
    best_metrics = {}

    # 始终先保存一次初始化模型（避免零样本时文件缺失）
    torch.save(model.state_dict(), output_path)
    log(f"[INIT] 已保存初始化权重 -> {output_path}")

    for epoch in range(1, epochs + 1):
        train_loss, train_acc = train_epoch(model, train_loader, optimizer, criterion,
                                          device, epoch, epochs)
        scheduler.step()
        val_metrics = validate(model, val_loader, device)
        val_f1 = val_metrics["f1"]
        val_count = len(val_ann)
        if val_metrics["tp"] + val_metrics["fn"] < 1:
            log(f"[Epoch {epoch}/{epochs}] 警告: 验证集中无恶性样本，F1 可能不可靠，"
                f"建议增加反馈数据或降低 min-confidence")
        log(f"[Epoch {epoch}/{epochs}] "
            f"Train Loss={train_loss:.4f} Acc={train_acc:.4f} | "
            f"Val Acc={val_metrics['accuracy']:.4f} "
            f"Prec={val_metrics['precision']:.4f} "
            f"Rec={val_metrics['recall']:.4f} "
            f"F1={val_f1:.4f}")

        if val_f1 >= best_f1:
            best_f1 = val_f1
            best_metrics = val_metrics.copy()
            torch.save(model.state_dict(), output_path)
            log(f"  [SAVE] 已保存最优权重 -> {output_path}")

    log("=" * 50)
    log(f"训练完成！最优 F1={best_f1:.4f}")
    log(f"最优指标: {best_metrics}")
    log("=" * 50)

    report_path = output_dir / f"eval_report_v{version}.json"
    with open(report_path, "w", encoding="utf-8") as f:
        json.dump({
            "arch": arch,
            "version": version,
            "epochs": epochs,
            "lr": lr,
            "batch_size": batch_size,
            "total_feedback_samples": len(annotations),
            "vote1_count": len(pos_indices),
            "vote0_count": len(neg_indices),
            "train_samples": len(train_ann),
            "val_samples": len(val_ann),
            "best_val_f1": round(best_f1, 4),
            "model_saved": os.path.exists(output_path),
            "model_path": str(output_path),
            "best_metrics": {k: round(v, 4) if isinstance(v, float) else v
                           for k, v in best_metrics.items()},
        }, f, ensure_ascii=False, indent=2)
    log(f"评估报告已保存: {report_path}")

    return output_path, best_f1, best_metrics


def main():
    parser = argparse.ArgumentParser(description="端到端模型增量训练管道")
    parser.add_argument("--job-id", default="", help="训练任务ID (UUID)")
    parser.add_argument("--arch", default=os.environ.get("MELO_CLS_ARCH", "resnet50"),
                        help="模型架构")
    parser.add_argument("--pretrained-weights", default="",
                        help="预训练权重路径（可选）")
    parser.add_argument("--feedback-data", default=str(DEFAULT_FEEDBACK_DIR),
                        help="反馈数据集目录")
    parser.add_argument("--output-dir", default=str(DEFAULT_OUTPUT_DIR),
                        help="输出权重目录")
    parser.add_argument("--min-confidence", type=float, default=0.7,
                        help="最低置信度过滤")
    parser.add_argument("--version", type=int, default=1, help="版本号")
    parser.add_argument("--epochs", type=int, default=5, help="训练轮数")
    parser.add_argument("--lr", type=float, default=1e-5, help="学习率")
    parser.add_argument("--weight-decay", type=float, default=1e-4, help="权重衰减")
    parser.add_argument("--batch-size", type=int, default=8, help="批大小")
    parser.add_argument("--img-size", type=int, default=224, help="图片尺寸")
    args = parser.parse_args()

    feedback_dir = Path(args.feedback_data)

    # Step 1: 导出反馈数据
    log("=" * 50)
    log("Step 1: 从 MySQL 导出反馈数据")
    sample_count, no_cls, low_conf, missing = export_feedback(feedback_dir, args.min_confidence)
    if sample_count < 5:
        log(f"反馈数据不足（过滤后仅 {sample_count} 条，跳过: 无分类={no_cls} 低置信度={low_conf} 图片缺失={missing}），训练终止；"
            f"请检查 ai_result 字段是否含「恶性/良性」关键字且置信度 >= {args.min_confidence}，"
            f"MELO_IMG_BASE 是否指向 Java 上传目录（D:\\ZFile\\melanoma-detection-backend\\uploads）")
        sys.exit(2)

    # Step 2: 计算预训练权重路径
    pretrained = args.pretrained_weights
    if not pretrained:
        default_weights = SCRIPT_DIR / "predict" / f"{args.arch}_best_model.pth"
        if default_weights.exists():
            pretrained = str(default_weights)

    # Step 3: 执行训练
    log("=" * 50)
    log("Step 2: 执行增量训练")
    output_path, best_f1, best_metrics = run_training(
        feedback_dir=feedback_dir,
        output_dir=Path(args.output_dir),
        arch=args.arch,
        pretrained_weights=pretrained,
        version=args.version,
        epochs=args.epochs,
        lr=args.lr,
        weight_decay=args.weight_decay,
        batch_size=args.batch_size,
        img_size=args.img_size
    )

    log("=" * 50)
    log("训练管道执行完成！")
    log(f"jobId={args.job_id} version={args.version} bestF1={best_f1:.4f}")


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        import traceback
        print("[training_pipeline] 未捕获异常:", e, flush=True)
        traceback.print_exc()
        sys.exit(1)
