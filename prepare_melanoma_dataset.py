"""
将 YOLO 扁平目录（如 8000张：jpg + 同名 txt）划分为：
1) 分类任务：melanoma-cancer-dataset/{train,val,test}/{benign,malignant}/
2) 检测任务：melanoma_yolo_dataset/{images,labels}/{train,val,test}/

YOLO 类别（与 classes.txt 一致）：0=malignant, 1=benign

用法:
  D:\\anaconda\\python.exe prepare_melanoma_dataset.py
  D:\\anaconda\\python.exe prepare_melanoma_dataset.py --sources "python+前后端/python/数据集/8000张"
"""
from __future__ import annotations

import argparse
import random
import shutil
from pathlib import Path

import numpy as np
import numpy as _np

if not hasattr(_np, "int"):
    _np.int = int
if not hasattr(_np, "float"):
    _np.float = float
if not hasattr(_np, "bool"):
    _np.bool = bool
if not hasattr(_np, "long"):
    _np.long = int
if not hasattr(_np, "uint"):
    _np.uint = int

from sklearn.model_selection import train_test_split


def find_label(img: Path) -> Path | None:
    for name in (f"{img.stem}.txt", f"{img.stem}.xml.txt"):
        p = img.with_name(name)
        if p.is_file():
            return p
    return None


def first_class(lp: Path) -> int | None:
    try:
        t = lp.read_text(encoding="utf-8", errors="ignore").strip()
        if not t:
            return None
        return int(t.splitlines()[0].split()[0])
    except (ValueError, IndexError):
        return None


def collect_samples(source_dirs: list[Path]) -> list[tuple[Path, int]]:
    out: list[tuple[Path, int]] = []
    exts = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}
    for root in source_dirs:
        if not root.is_dir():
            print(f"跳过（非目录）: {root}")
            continue
        for img in root.iterdir():
            if img.suffix.lower() not in exts:
                continue
            lf = find_label(img)
            if lf is None:
                continue
            cid = first_class(lf)
            if cid is None or cid not in (0, 1):
                continue
            out.append((img.resolve(), cid))
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument(
        "--sources",
        nargs="*",
        default=[Path("python+前后端") / "python" / "数据集" / "8000张"],
        type=Path,
        help="含图片与 YOLO txt 的目录，可多个以合并近 1.3w+ 张",
    )
    ap.add_argument("--cls-root", type=Path, default=Path("melanoma-cancer-dataset"))
    ap.add_argument("--yolo-root", type=Path, default=Path("melanoma_yolo_dataset"))
    ap.add_argument("--seed", type=int, default=42)
    ap.add_argument("--test-size", type=float, default=0.15, help="测试集比例")
    ap.add_argument("--val-size", type=float, default=0.15, help="验证集占剩余比例（在 train+val+test 中）")
    args = ap.parse_args()

    random.seed(args.seed)
    np.random.seed(args.seed)

    samples = collect_samples(args.sources)
    if len(samples) < 20:
        raise SystemExit(f"有效样本过少: {len(samples)}，请检查 --sources 与标注文件")

    paths = [p for p, _ in samples]
    y = np.array([c for _, c in samples])

    # 先分出 test，再在剩余中分 val
    idx = np.arange(len(paths), dtype=int)
    _y_unique = np.unique(y)
    strat = y if len(_y_unique) == 2 else None
    i_trainval, i_test, y_trainval, y_test = train_test_split(
        idx, y, test_size=args.test_size, random_state=args.seed, stratify=strat
    )
    _y2_unique = np.unique(y_trainval)
    strat2 = y_trainval if len(_y2_unique) == 2 else None
    # val_size 相对于 trainval
    i_train, i_val, _, _ = train_test_split(
        i_trainval,
        y_trainval,
        test_size=args.val_size / (1.0 - args.test_size),
        random_state=args.seed,
        stratify=strat2,
    )

    splits = {
        "train": i_train,
        "val": i_val,
        "test": i_test,
    }

    # 分类：文件夹名 benign / malignant（ImageFolder 字母序 benign=0, malignant=1）
    cls_map = {0: "malignant", 1: "benign"}

    for split_name, indices in splits.items():
        for cid in (0, 1):
            d = args.cls_root / split_name / cls_map[cid]
            d.mkdir(parents=True, exist_ok=True)

    # YOLO 目录
    for split_name in splits:
        (args.yolo_root / "images" / split_name).mkdir(parents=True, exist_ok=True)
        (args.yolo_root / "labels" / split_name).mkdir(parents=True, exist_ok=True)

    def copy_one(i: int, split: str) -> None:
        img_path, cid = paths[i], y[i]
        cls_name = cls_map[cid]
        dst_img = args.cls_root / split / cls_name / img_path.name
        shutil.copy2(img_path, dst_img)

        lf = find_label(img_path)
        assert lf is not None
        stem = img_path.stem
        dst_lbl = args.yolo_root / "labels" / split / f"{stem}.txt"
        shutil.copy2(lf, dst_lbl)
        dst_yimg = args.yolo_root / "images" / split / img_path.name
        shutil.copy2(img_path, dst_yimg)

    for split_name, indices in splits.items():
        for i in indices:
            copy_one(int(i), split_name)

    yaml_path = args.yolo_root / "data.yaml"
    yaml_path.write_text(
        f"""# YOLOv10 训练用（路径相对于本文件所在目录的父级或绝对路径）
path: {args.yolo_root.resolve().as_posix()}
train: images/train
val: images/val
# 测试集仅用于离线评估时可改为 images/test，或保持 val 为验证
test: images/test

names:
  0: malignant
  1: benign
nc: 2
""",
        encoding="utf-8",
    )

    print("完成。")
    print(f"  分类数据: {args.cls_root.resolve()}")
    print(f"  YOLO 数据: {args.yolo_root.resolve()}")
    print(f"  样本数 train/val/test: {len(splits['train'])}/{len(splits['val'])}/{len(splits['test'])}")
    print(f"  已写入 {yaml_path}")


if __name__ == "__main__":
    main()
