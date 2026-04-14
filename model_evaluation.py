"""
模型迭代评估脚本

在原始测试集（或反馈验证集）上对比「基础模型」与「增量模型」的性能，输出可视化报告。

使用方式:
    # 对比 ResNet50 基础版 vs 增量版本
    python model_evaluation.py \
        --base-weights predict/resnet50_best_model.pth \
        --incremental-weights incremental_weights/resnet50_feedback_v1.pth \
        --arch resnet50 \
        --test-data feedback_dataset \
        --output eval_report.html

    # 对比 ConvNeXt V2 基础版 vs 增量版本
    python model_evaluation.py \
        --base-weights predict/convnextv2_base.pth \
        --incremental-weights incremental_weights/convnextv2_base_feedback_v1.pth \
        --arch convnextv2_base \
        --test-data feedback_dataset \
        --output eval_report.html

评估指标:
    - 准确率 (Accuracy)
    - 精确率 (Precision)
    - 召回率 (Recall)
    - F1 分数
    - 混淆矩阵
    - ROC 曲线 + AUC
    - PR 曲线

输出:
    - 终端打印指标对比表
    - eval_report.html 可视化报告（含混淆矩阵、ROC、PR 曲线）
    - metrics_comparison.json 数值指标
"""
from __future__ import annotations

import argparse
import json
import random
import sys
from pathlib import Path

import numpy as np
import torch
import torch.nn as nn
from PIL import Image
from torch.utils.data import DataLoader, Dataset
from torch.optim.lr_scheduler import CosineAnnealingLR
from tqdm import tqdm

try:
    import timm
except ImportError:
    timm = None


IMG_SIZE = 224

CLASS_NAMES = ["benign", "malignant"]


def get_transform(img_size):
    from torchvision import transforms
    return transforms.Compose([
        transforms.Resize(int(img_size * 1.14)),
        transforms.CenterCrop(img_size),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])


class EvalDataset(Dataset):
    def __init__(self, annotations, img_dir, transform):
        self.samples = []
        self.transform = transform
        for ann in annotations:
            path = img_dir / ann["file_name"]
            if not path.exists():
                continue
            ai_cls = ann.get("ai_class", "benign")
            vote = ann.get("user_vote", 1)
            label = 1 if ai_cls == "malignant" else 0
            if vote == 0:
                label = 1 - label
            self.samples.append({"path": path, "label": label})

    def __len__(self):
        return len(self.samples)

    def __getitem__(self, idx):
        s = self.samples[idx]
        img = Image.open(s["path"]).convert("RGB")
        img = self.transform(img)
        return img, s["label"]


def collate_fn(batch):
    imgs, labels = zip(*batch)
    return torch.stack(imgs), torch.tensor(labels, dtype=torch.float32)


def build_model(arch, pretrained_path, device):
    arch = arch.lower().strip()
    if arch == "resnet50":
        from torchvision.models import resnet50
        model = resnet50(weights=None)
        model.fc = nn.Linear(model.fc.in_features, 1)
        if pretrained_path and Path(pretrained_path).is_file():
            state = torch.load(pretrained_path, map_location=device, weights_only=True)
            state = {k[7:] if k.startswith("module.") else k: v for k, v in state.items()}
            model.load_state_dict(state, strict=False)
    else:
        if timm is None:
            raise RuntimeError("需要 timm: pip install timm")
        model = timm.create_model(arch, pretrained=False, num_classes=1)
        if pretrained_path and Path(pretrained_path).is_file():
            state = torch.load(pretrained_path, map_location=device)
            if isinstance(state, dict) and "state_dict" in state:
                state = state["state_dict"]
            state = {k.replace("module.", "") if k.startswith("module.") else k: v for k, v in state.items()}
            model.load_state_dict(state, strict=False)
    model.to(device)
    model.eval()
    return model


@torch.no_grad()
def predict_probs(model, loader, device):
    model.eval()
    probs_list = []
    labels_list = []
    for imgs, labels in tqdm(loader, desc="Inference"):
        imgs = imgs.to(device)
        logits = model(imgs)
        probs = torch.sigmoid(logits).cpu().numpy().flatten()
        probs_list.extend(probs)
        labels_list.extend(labels.numpy().flatten())
    return np.array(probs_list), np.array(labels_list)


def compute_metrics(probs, labels, threshold=0.5):
    preds = (probs >= threshold).astype(int)
    labels = labels.astype(int)
    tp = int(((preds == 1) & (labels == 1)).sum())
    fp = int(((preds == 1) & (labels == 0)).sum())
    fn = int(((preds == 0) & (labels == 1)).sum())
    tn = int(((preds == 0) & (labels == 0)).sum())
    n = len(labels)
    acc = (tp + tn) / n
    prec = tp / (tp + fp) if (tp + fp) > 0 else 0.0
    rec = tp / (tp + fn) if (tp + fn) > 0 else 0.0
    f1 = 2 * prec * rec / (prec + rec) if (prec + rec) > 0 else 0.0
    return {"accuracy": acc, "precision": prec, "recall": rec, "f1": f1,
            "tp": tp, "fp": fp, "fn": fn, "tn": tn,
            "confusion_matrix": [[tn, fp], [fn, tp]]}


def compute_roc_auc(probs, labels):
    from sklearn.metrics import roc_auc_score, roc_curve
    try:
        auc = roc_auc_score(labels, probs)
        fpr, tpr, _ = roc_curve(labels, probs)
        return auc, fpr, tpr
    except Exception:
        return 0.0, np.array([]), np.array([])


def compute_pr_curve(probs, labels):
    from sklearn.metrics import precision_recall_curve, average_precision_score
    try:
        ap = average_precision_score(labels, probs)
        precision, recall, _ = precision_recall_curve(labels, probs)
        return ap, precision, recall
    except Exception:
        return 0.0, np.array([]), np.array([])


def plot_html(metrics_base, metrics_inc, roc_base, roc_inc,
              pr_base, pr_inc, output_path):
    try:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        from sklearn.metrics import ConfusionMatrixDisplay
    except ImportError:
        print("[WARN] matplotlib 未安装，跳过 HTML 报告生成")
        return

    fig, axes = plt.subplots(2, 3, figsize=(15, 10))
    fig.suptitle("Model Evaluation Report", fontsize=14, fontweight="bold")

    # 指标对比柱状图
    keys = ["accuracy", "precision", "recall", "f1"]
    x = np.arange(len(keys))
    w = 0.35
    axes[0, 0].bar(x - w/2, [metrics_base[k] for k in keys], w, label="Base Model", color="#2196F3")
    axes[0, 0].bar(x + w/2, [metrics_inc[k] for k in keys], w, label="Incremental Model", color="#4CAF50")
    axes[0, 0].set_xticks(x)
    axes[0, 0].set_xticklabels(keys)
    axes[0, 0].set_ylim(0, 1.1)
    axes[0, 0].set_title("Metrics Comparison")
    axes[0, 0].legend()
    for i, k in enumerate(keys):
        axes[0, 0].text(i - w/2, metrics_base[k] + 0.02, f"{metrics_base[k]:.3f}", ha="center", fontsize=8)
        axes[0, 0].text(i + w/2, metrics_inc[k] + 0.02, f"{metrics_inc[k]:.3f}", ha="center", fontsize=8)

    # 混淆矩阵 - Base
    cm_base = np.array(metrics_base["confusion_matrix"])
    disp1 = ConfusionMatrixDisplay(cm_base, display_labels=["Benign", "Malignant"])
    disp1.plot(ax=axes[0, 1], cmap="Blues", colorbar=False)
    axes[0, 1].set_title(f"Base Model Confusion Matrix\nAcc={metrics_base['accuracy']:.3f}")

    # 混淆矩阵 - Incremental
    cm_inc = np.array(metrics_inc["confusion_matrix"])
    disp2 = ConfusionMatrixDisplay(cm_inc, display_labels=["Benign", "Malignant"])
    disp2.plot(ax=axes[0, 2], cmap="Greens", colorbar=False)
    axes[0, 2].set_title(f"Incremental Model Confusion Matrix\nAcc={metrics_inc['accuracy']:.3f}")

    # ROC 曲线
    auc_b, fpr_b, tpr_b = roc_base
    auc_i, fpr_i, tpr_i = roc_inc
    if len(fpr_b) > 0:
        axes[1, 0].plot(fpr_b, tpr_b, label=f"Base (AUC={auc_b:.3f})", color="#2196F3")
    if len(fpr_i) > 0:
        axes[1, 0].plot(fpr_i, tpr_i, label=f"Incremental (AUC={auc_i:.3f})", color="#4CAF50")
    axes[1, 0].plot([0, 1], [0, 1], "k--", linewidth=0.8)
    axes[1, 0].set_xlabel("FPR")
    axes[1, 0].set_ylabel("TPR")
    axes[1, 0].set_title("ROC Curve")
    axes[1, 0].legend()
    axes[1, 0].grid(True, alpha=0.3)

    # PR 曲线
    ap_b, prec_b, rec_b = pr_base
    ap_i, prec_i, rec_i = pr_inc
    if len(rec_b) > 0:
        axes[1, 1].plot(rec_b, prec_b, label=f"Base (AP={ap_b:.3f})", color="#2196F3")
    if len(rec_i) > 0:
        axes[1, 1].plot(rec_i, prec_i, label=f"Incremental (AP={ap_i:.3f})", color="#4CAF50")
    axes[1, 1].set_xlabel("Recall")
    axes[1, 1].set_ylabel("Precision")
    axes[1, 1].set_title("PR Curve")
    axes[1, 1].legend()
    axes[1, 1].grid(True, alpha=0.3)

    # F1 提升对比
    delta_f1 = metrics_inc["f1"] - metrics_base["f1"]
    color = "#4CAF50" if delta_f1 >= 0 else "#f44336"
    axes[1, 2].bar(["Base", "Incremental"], [metrics_base["f1"], metrics_inc["f1"]],
                    color=["#2196F3", "#4CAF50"])
    axes[1, 2].set_ylim(0, 1.1)
    axes[1, 2].set_title("F1 Score Comparison")
    axes[1, 2].text(1, metrics_inc["f1"] + 0.03, f"F1={metrics_inc['f1']:.3f}", ha="center", fontsize=9)
    axes[1, 2].annotate(f"Δ={delta_f1:+.3f}", xy=(1, metrics_inc["f1"]),
                          xytext=(1.25, metrics_inc["f1"] + 0.1),
                          fontsize=9, color=color,
                          arrowprops=dict(arrowstyle="->", color=color))

    plt.tight_layout()
    plt.savefig(output_path, dpi=150)
    print(f"[INFO] HTML 报告已保存: {output_path}")


def main(args):
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print(f"[INFO] 设备: {device}")

    # 加载数据
    ann_path = Path(args.test_data) / "annotations.json"
    if not ann_path.exists():
        print(f"[ERROR] 标注文件不存在: {ann_path}")
        sys.exit(1)

    with open(ann_path, encoding="utf-8") as f:
        meta = json.load(f)

    annotations = meta.get("images", [])
    print(f"[INFO] 共 {len(annotations)} 条样本")

    random.seed(42)
    indices = list(range(len(annotations)))
    random.shuffle(indices)
    split = int(len(indices) * 0.8)
    val_ann = [annotations[i] for i in indices[split:]]

    img_dir = Path(args.test_data) / "images"
    transform = get_transform(IMG_SIZE)
    ds = EvalDataset(val_ann, img_dir, transform)
    loader = DataLoader(ds, batch_size=args.batch_size, shuffle=False, num_workers=2, collate_fn=collate_fn)
    print(f"[INFO] 验证集: {len(ds)} 条")

    results = {}

    for label, weights_path in [("base", args.base_weights), ("incremental", args.incremental_weights)]:
        if not weights_path or not Path(weights_path).is_file():
            print(f"[WARN] 权重不存在，跳过: {weights_path}")
            continue
        print(f"\n{'='*40}")
        print(f"评估模型: {label} ({weights_path})")
        model = build_model(args.arch, weights_path, device)
        probs, labels = predict_probs(model, loader, device)
        m = compute_metrics(probs, labels)
        roc = compute_roc_auc(probs, labels)
        pr = compute_pr_curve(probs, labels)
        results[label] = {"metrics": m, "roc": roc, "pr": pr, "probs": probs.tolist(), "labels": labels.tolist()}
        print(f"  Accuracy  = {m['accuracy']:.4f}")
        print(f"  Precision = {m['precision']:.4f}")
        print(f"  Recall    = {m['recall']:.4f}")
        print(f"  F1        = {m['f1']:.4f}")
        print(f"  Confusion = {m['confusion_matrix']}")

    if len(results) < 2:
        print("[ERROR] 需要至少两个模型才能对比")
        sys.exit(1)

    # 保存 JSON 报告
    report = {}
    for label, data in results.items():
        m = data["metrics"]
        roc, pr = data["roc"], data["pr"]
        report[label] = {
            "weights": getattr(args, f"{label}_weights"),
            "accuracy": round(m["accuracy"], 4),
            "precision": round(m["precision"], 4),
            "recall": round(m["recall"], 4),
            "f1": round(m["f1"], 4),
            "tp": m["tp"], "fp": m["fp"], "fn": m["fn"], "tn": m["tn"],
            "auc": round(roc[0], 4),
            "ap": round(pr[0], 4),
        }

    if "base" in report and "incremental" in report:
        report["comparison"] = {
            "delta_accuracy": round(report["incremental"]["accuracy"] - report["base"]["accuracy"], 4),
            "delta_f1": round(report["incremental"]["f1"] - report["base"]["f1"], 4),
            "delta_auc": round(report["incremental"]["auc"] - report["base"]["auc"], 4),
        }

    json_path = Path(args.output).with_suffix(".json")
    with open(json_path, "w", encoding="utf-8") as f:
        json.dump(report, f, ensure_ascii=False, indent=2)
    print(f"\n[INFO] JSON 报告: {json_path}")

    # 生成 HTML 可视化报告
    if "base" in results and "incremental" in results:
        plot_html(
            results["base"]["metrics"], results["incremental"]["metrics"],
            results["base"]["roc"], results["incremental"]["roc"],
            results["base"]["pr"], results["incremental"]["pr"],
            args.output,
        )
    elif "base" in results:
        print("[INFO] 仅有基础模型，跳过对比报告")


if __name__ == "__main__":
    p = argparse.ArgumentParser(description="模型迭代评估工具")
    p.add_argument("--base-weights", default="", help="基础模型权重路径")
    p.add_argument("--incremental-weights", default="", help="增量模型权重路径")
    p.add_argument("--arch", default="resnet50", help="模型架构 (resnet50 / convnextv2_base 等)")
    p.add_argument("--test-data", default="feedback_dataset", help="测试数据集目录（含 annotations.json）")
    p.add_argument("--output", default="eval_report.html", help="输出 HTML 报告路径")
    p.add_argument("--batch-size", type=int, default=16)
    args = p.parse_args()
    main(args)
