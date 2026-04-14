"""
黑色素瘤二分类推理（ResNet50 / ConvNeXt V2 兼容）+ 可选 YOLOv10 检测框裁剪后分类。

环境变量:
  MELO_CLS_WEIGHTS  分类权重路径，默认 predict/resnet50_best_model.pth
  MELO_CLS_ARCH     分类骨干: resnet50（默认）或 timm 模型名，如 convnextv2_base
若需 ConvNeXt V2，请安装 timm（见 requirements.txt）。
"""
from __future__ import annotations

import os
from collections import OrderedDict
from pathlib import Path
from typing import Any

import numpy as np
import torch
import torch.nn as nn
from PIL import Image
from torchvision import transforms
from torchvision.models import resnet50

try:
    import timm
except ImportError:
    timm = None


def _strip_module(state: dict) -> dict:
    out = OrderedDict()
    for k, v in state.items():
        name = k[7:] if k.startswith("module.") else k
        out[name] = v
    return out


def _load_classifier_state(weights_path: Path, device: torch.device) -> dict:
    try:
        blob = torch.load(weights_path, map_location=device, weights_only=True)
    except TypeError:
        blob = torch.load(weights_path, map_location=device)
    if isinstance(blob, dict):
        if "state_dict" in blob:
            state = blob["state_dict"]
        elif "model" in blob and isinstance(blob["model"], dict):
            state = blob["model"]
        else:
            state = blob
    else:
        raise ValueError(f"不支持的权重格式（需 state_dict）: {weights_path}")
    if not isinstance(state, dict):
        raise ValueError(f"无法解析 state_dict: {weights_path}")
    return _strip_module(state)


def load_classifier(
    weights_path: str | Path,
    device: torch.device,
    arch: str | None = None,
) -> nn.Module:
    """加载二分类模型：ResNet50 或 timm（如 ConvNeXt V2），由 arch / MELO_CLS_ARCH 指定。"""
    weights_path = Path(weights_path)
    arch = (arch or os.environ.get("MELO_CLS_ARCH", "resnet50")).strip().lower()

    if arch == "resnet50":
        model = resnet50(weights=None)
        model.fc = nn.Linear(model.fc.in_features, 1)
        state = _load_classifier_state(weights_path, device)
        model.load_state_dict(state, strict=True)
    else:
        if timm is None:
            raise RuntimeError("未安装 timm，无法加载 ConvNeXt 等模型: pip install timm")
        model = timm.create_model(arch, pretrained=False, num_classes=1)
        state = _load_classifier_state(weights_path, device)
        model.load_state_dict(state, strict=True)

    model.to(device)
    model.eval()
    return model


def default_cls_transform(img_size: int = 224):
    return transforms.Compose(
        [
            transforms.Resize(int(img_size * 1.14)),
            transforms.CenterCrop(img_size),
            transforms.ToTensor(),
            transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
        ]
    )


@torch.no_grad()
def predict_tensor(
    model: nn.Module,
    tensor: torch.Tensor,
    device: torch.device,
) -> tuple[str, float, float]:
    tensor = tensor.to(device)
    logit = model(tensor)
    prob_mal = float(torch.sigmoid(logit).item())
    if prob_mal >= 0.5:
        return "malignant", prob_mal, prob_mal
    return "benign", prob_mal, 1.0 - prob_mal


def predict_image_path(
    model: nn.Module,
    path: str | Path,
    device: torch.device,
    img_size: int = 224,
) -> tuple[str, float, float]:
    tfm = default_cls_transform(img_size)
    img = Image.open(path).convert("RGB")
    x = tfm(img).unsqueeze(0)
    return predict_tensor(model, x, device)


def load_yolo(det_weights: str | Path = "yolov10m.pt"):
    from ultralytics import YOLO

    return YOLO(str(det_weights))


@torch.no_grad()
def run_yolo_detection(
    yolo,
    im_rgb: np.ndarray,
    conf: float = 0.25,
    iou: float = 0.7,
) -> list[dict[str, Any]]:
    """
    YOLOv10 纯检测：返回 JSON 友好列表。
    每项: class_id, class_name, confidence, box_xyxy (x1,y1,x2,y2 像素，float)。
    """
    results = yolo(im_rgb, conf=conf, iou=iou, verbose=False)
    out: list[dict[str, Any]] = []
    if not results or len(results[0].boxes) == 0:
        return out
    names = results[0].names or {}
    boxes = results[0].boxes
    for i in range(len(boxes)):
        b = boxes[i]
        xyxy = b.xyxy[0].cpu().numpy().tolist()
        cid = int(b.cls[0].item()) if b.cls is not None else -1
        cf = float(b.conf[0].item()) if b.conf is not None else 0.0
        cname = names.get(cid, str(cid))
        out.append(
            {
                "class_id": cid,
                "class_name": cname,
                "confidence": round(cf, 6),
                "box_xyxy": [round(float(x), 2) for x in xyxy],
            }
        )
    return out


def predict_with_detection_rgb(
    cls_model: nn.Module,
    yolo,
    im_rgb: np.ndarray,
    device: torch.device,
    img_size: int = 224,
    conf: float = 0.25,
) -> tuple[str, float, float, bool]:
    tfm = default_cls_transform(img_size)
    h, w = im_rgb.shape[:2]
    results = yolo(im_rgb, conf=conf, verbose=False)
    used_crop = False
    crop = im_rgb
    if results and len(results[0].boxes) > 0:
        box = results[0].boxes[0]
        xyxy = box.xyxy[0].cpu().numpy()
        x1, y1, x2, y2 = [int(max(0, v)) for v in xyxy]
        x2, y2 = min(w, x2), min(h, y2)
        if x2 > x1 and y2 > y1:
            crop = im_rgb[y1:y2, x1:x2]
            used_crop = True
    pil = Image.fromarray(crop)
    x = tfm(pil).unsqueeze(0)
    name, pmal, confid = predict_tensor(cls_model, x, device)
    return name, pmal, confid, used_crop
