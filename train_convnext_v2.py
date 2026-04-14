"""
ResNet50 二分类训练（迁移学习 + MixUp / CutMix）
数据目录：prepare_melanoma_dataset.py 生成的 melanoma-cancer-dataset/{train,val}/

用法:
  python train_convnext_v2.py
  python train_convnext_v2.py --model resnet50 --batch-size 32 --epochs 30
"""
from __future__ import annotations

import argparse
import os
import random
import time

import numpy as np
import torch
import torch.nn as nn
import torch.optim as optim
from torch.optim.lr_scheduler import ReduceLROnPlateau
from torch.utils.data import DataLoader
from torchvision import datasets, transforms
from torchvision.models import resnet50, ResNet50_Weights
from tqdm import tqdm


def set_seed(s: int) -> None:
    random.seed(s)
    np.random.seed(s)
    torch.manual_seed(s)
    torch.cuda.manual_seed_all(s)


class MixUp:
    def __init__(self, alpha: float = 0.2):
        self.alpha = alpha

    def __call__(self, x, y):
        lam = float(np.random.beta(self.alpha, self.alpha)) if self.alpha > 0 else 1.0
        idx = torch.randperm(x.size(0), device=x.device)
        mixed = lam * x + (1 - lam) * x[idx]
        y_a, y_b = y, y[idx]
        return mixed, y_a, y_b, lam


class CutMix:
    def __init__(self, alpha: float = 1.0):
        self.alpha = alpha

    def __call__(self, x, y):
        lam = float(np.random.beta(self.alpha, self.alpha)) if self.alpha > 0 else 1.0
        b = x.size(0)
        idx = torch.randperm(b, device=x.device)
        _, _, H, W = x.shape
        cut_r = np.sqrt(max(1.0 - lam, 1e-6))
        cut_w, cut_h = int(W * cut_r), int(H * cut_r)
        cx, cy = np.random.randint(W), np.random.randint(H)
        bbx1 = int(np.clip(cx - cut_w // 2, 0, W))
        bby1 = int(np.clip(cy - cut_h // 2, 0, H))
        bbx2 = int(np.clip(cx + cut_w // 2, 0, W))
        bby2 = int(np.clip(cy + cut_h // 2, 0, H))
        mixed = x.clone()
        mixed[:, :, bby1:bby2, bbx1:bbx2] = x[idx, :, bby1:bby2, bbx1:bbx2]
        lam_adj = 1.0 - (bbx2 - bbx1) * (bby2 - bby1) / (W * H)
        y_a, y_b = y, y[idx]
        return mixed, y_a, y_b, lam_adj


def mixup_bce_loss(criterion, pred, y_a, y_b, lam):
    y_a = y_a.unsqueeze(1)
    y_b = y_b.unsqueeze(1)
    return lam * criterion(pred, y_a) + (1 - lam) * criterion(pred, y_b)


def build_model(name: str, pretrained: bool) -> nn.Module:
    name = name.lower()
    if name == "resnet50":
        w = ResNet50_Weights.DEFAULT if pretrained else None
        model = resnet50(weights=w)
        model.fc = nn.Linear(model.fc.in_features, 1)
        return model
    else:
        w = ResNet50_Weights.DEFAULT if pretrained else None
        model = resnet50(weights=w)
        model.fc = nn.Linear(model.fc.in_features, 1)
        return model


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--train-dir", type=str, default="melanoma-cancer-dataset/train")
    ap.add_argument("--val-dir", type=str, default="melanoma-cancer-dataset/val")
    ap.add_argument("--save", type=str, default=os.path.join("predict", "resnet50_best_model.pth"))
    ap.add_argument("--model", type=str, default="resnet50")
    ap.add_argument("--epochs", type=int, default=30)
    ap.add_argument("--batch-size", type=int, default=32)
    ap.add_argument("--lr", type=float, default=1e-4)
    ap.add_argument("--img-size", type=int, default=224)
    ap.add_argument("--num-workers", type=int, default=0)
    ap.add_argument("--mixup", type=float, default=0.2)
    ap.add_argument("--cutmix", type=float, default=1.0)
    ap.add_argument("--aug-prob", type=float, default=0.5)
    args = ap.parse_args()

    set_seed(42)
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print("Device:", device)

    tf_train = transforms.Compose(
        [
            transforms.RandomResizedCrop(args.img_size, scale=(0.8, 1.0)),
            transforms.RandomHorizontalFlip(),
            transforms.RandomVerticalFlip(),
            transforms.RandomRotation(20),
            transforms.ColorJitter(0.2, 0.2, 0.2, 0.05),
            transforms.ToTensor(),
            transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
        ]
    )
    tf_val = transforms.Compose(
        [
            transforms.Resize(int(args.img_size * 1.14)),
            transforms.CenterCrop(args.img_size),
            transforms.ToTensor(),
            transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
        ]
    )

    train_set = datasets.ImageFolder(args.train_dir, transform=tf_train)
    val_set = datasets.ImageFolder(args.val_dir, transform=tf_val)
    print("Classes:", train_set.classes, "counts train:", len(train_set), "val:", len(val_set))

    train_loader = DataLoader(
        train_set,
        batch_size=args.batch_size,
        shuffle=True,
        num_workers=args.num_workers,
        pin_memory=torch.cuda.is_available(),
        drop_last=True,
    )
    val_loader = DataLoader(
        val_set,
        batch_size=args.batch_size,
        shuffle=False,
        num_workers=args.num_workers,
        pin_memory=torch.cuda.is_available(),
    )

    model = build_model(args.model, pretrained=True).to(device)
    if torch.cuda.device_count() > 1:
        model = nn.DataParallel(model)

    criterion = nn.BCEWithLogitsLoss()
    optimizer = optim.AdamW(model.parameters(), lr=args.lr, weight_decay=1e-4)
    scheduler = ReduceLROnPlateau(optimizer, mode="min", factor=0.1, patience=2, min_lr=1e-7)
    mixup = MixUp(args.mixup) if args.mixup > 0 else None
    cutmix = CutMix(args.cutmix) if args.cutmix > 0 else None

    best_val = float("inf")
    os.makedirs(os.path.dirname(os.path.abspath(args.save)) or ".", exist_ok=True)

    for epoch in range(args.epochs):
        model.train()
        run = 0.0
        n = 0
        t0 = time.time()
        for x, y in tqdm(train_loader, desc=f"Epoch {epoch + 1}/{args.epochs}"):
            x = x.to(device, non_blocking=True)
            y = y.float().to(device, non_blocking=True)
            use_mix = random.random() < args.aug_prob and (mixup or cutmix)
            if use_mix and mixup and (cutmix is None or random.random() < 0.5):
                x, ya, yb, lam = mixup(x, y)
                mix_kind = "mixup"
            elif use_mix and cutmix:
                x, ya, yb, lam = cutmix(x, y)
                mix_kind = "cutmix"
            else:
                ya, yb, lam, mix_kind = y, y, 1.0, "none"

            optimizer.zero_grad(set_to_none=True)
            out = model(x)
            if mix_kind == "none":
                loss = criterion(out, y.unsqueeze(1))
            else:
                loss = mixup_bce_loss(criterion, out, ya, yb, lam)

            loss.backward()
            optimizer.step()

            run += loss.item() * x.size(0)
            n += x.size(0)

        train_loss = run / max(n, 1)

        model.eval()
        vloss = 0.0
        correct = tot = 0
        with torch.no_grad():
            for x, y in val_loader:
                x = x.to(device, non_blocking=True)
                y = y.float().to(device, non_blocking=True).unsqueeze(1)
                out = model(x)
                loss = criterion(out, y)
                vloss += loss.item() * x.size(0)
                pred = (torch.sigmoid(out) > 0.5).float()
                correct += (pred == y).sum().item()
                tot += y.size(0)
        vloss /= max(tot, 1)
        acc = 100.0 * correct / max(tot, 1)
        scheduler.step(vloss)
        print(
            f"Epoch {epoch + 1}: train_loss={train_loss:.4f} "
            f"val_loss={vloss:.4f} val_acc={acc:.2f}% time={time.time()-t0:.1f}s"
        )

        if vloss < best_val:
            best_val = vloss
            sd = model.module.state_dict() if hasattr(model, "module") else model.state_dict()
            torch.save(sd, args.save)
            print(f"  saved -> {args.save}")

    print("Best val loss:", best_val)


if __name__ == "__main__":
    main()
