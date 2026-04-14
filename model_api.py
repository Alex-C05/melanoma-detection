"""
黑色素瘤推理 REST API（FastAPI）

- YOLOv10：检测 `/api/v1/detect`、`/api/v1/detect/base64`
- ConvNeXt V2 / ResNet50：分类 `/api/v1/classify`、`/api/v1/classify/base64`
- 检测后分类（可选）：`/api/v1/predict`、`/predict`（兼容旧版）

环境变量:
  MELO_CLS_WEIGHTS   分类权重，默认 predict/resnet50_best_model.pth
  MELO_CLS_ARCH        分类骨干：resnet50 或 timm 名（如 convnextv2_base）
  MELO_YOLO_WEIGHTS    检测权重，默认 yolov10m.pt
  MELO_CLS_IMG_SIZE    分类输入边长，默认 224

启动:
  python -m uvicorn model_api:app --host 0.0.0.0 --port 8000
"""
from __future__ import annotations

import base64
import io
import os
import time
import uuid
from typing import Any

import numpy as np
import torch
from fastapi import FastAPI, File, HTTPException, Query, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from PIL import Image
from pydantic import BaseModel, Field

from melo_inference import (
    default_cls_transform,
    load_classifier,
    load_yolo,
    predict_tensor,
    predict_with_detection_rgb,
    run_yolo_detection,
)

API_PREFIX = "/api/v1"
MAX_IMAGE_BYTES = int(os.environ.get("MELO_MAX_IMAGE_MB", "10")) * 1024 * 1024

_CLS_PATH = os.environ.get("MELO_CLS_WEIGHTS", os.path.join("predict", "resnet50_best_model.pth"))
_YOLO_PATH = os.environ.get("MELO_YOLO_WEIGHTS", "yolov10m.pt")
_CLS_ARCH = os.environ.get("MELO_CLS_ARCH", "resnet50")
_CLS_IMG_SIZE = int(os.environ.get("MELO_CLS_IMG_SIZE", "224"))
_USE_YOLO_IN_PREDICT = os.environ.get("MELO_USE_YOLO", "").lower() in ("1", "true", "yes")

_device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
_cls_model = None
_yolo_model = None

app = FastAPI(
    title="黑色素瘤检测与分类 API",
    version="2.0.0",
    description="YOLOv10 目标检测 + ConvNeXt V2 / ResNet50 二分类，供 Java 等后端以 JSON/HTTP 调用。",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def get_classifier():
    global _cls_model
    if _cls_model is None:
        if not os.path.isfile(_CLS_PATH):
            raise HTTPException(
                status_code=503,
                detail=f"分类权重不存在: {_CLS_PATH}，请设置 MELO_CLS_WEIGHTS",
            )
        _cls_model = load_classifier(_CLS_PATH, _device, arch=_CLS_ARCH)
    return _cls_model


def get_yolo():
    global _yolo_model
    if _yolo_model is None:
        _yolo_model = load_yolo(_YOLO_PATH)
    return _yolo_model


def _decode_base64_image(s: str) -> bytes:
    s = s.strip()
    if "," in s:
        s = s.split(",", 1)[1]
    try:
        return base64.b64decode(s)
    except Exception as e:
        raise HTTPException(400, f"Base64 解码失败: {e}") from e


def _bytes_to_rgb(raw: bytes) -> tuple[np.ndarray, int, int]:
    if len(raw) > MAX_IMAGE_BYTES:
        raise HTTPException(400, f"图片过大，最大 {MAX_IMAGE_BYTES // (1024 * 1024)} MB")
    if not raw:
        raise HTTPException(400, "空文件")
    try:
        img = Image.open(io.BytesIO(raw)).convert("RGB")
    except Exception as e:
        raise HTTPException(400, f"无法解析图片: {e}") from e
    arr = np.asarray(img)
    h, w = arr.shape[:2]
    return arr, w, h


# ---------- 响应模型（字段稳定，便于 Java 映射） ----------


class DetectBox(BaseModel):
    class_id: int
    class_name: str
    confidence: float
    box_xyxy: list[float]


class DetectResponse(BaseModel):
    success: bool = True
    image_width: int
    image_height: int
    detection_count: int
    detections: list[DetectBox]
    inference_time_ms: float
    request_id: str
    model: str = Field(default="yolov10", description="检测模型标识")


class ClassifyResponse(BaseModel):
    success: bool = True
    class_name: str = Field(..., description="malignant 或 benign")
    class_name_cn: str
    confidence: float
    prob_malignant: float
    prob_benign: float
    inference_time_ms: float
    request_id: str
    classifier_arch: str
    used_detection_crop: bool | None = None


class PredictResponse(ClassifyResponse):
    """检测后分类时 used_detection_crop 有含义；与旧版字段一致。"""


class HealthResponse(BaseModel):
    ok: bool
    device: str
    cuda_available: bool
    cls_weights: str
    cls_weights_exists: bool
    cls_arch: str
    yolo_weights: str
    predict_uses_yolo: bool


@app.get("/health", response_model=HealthResponse)
@app.get(f"{API_PREFIX}/health", response_model=HealthResponse)
def health() -> HealthResponse:
    return HealthResponse(
        ok=os.path.isfile(_CLS_PATH),
        device=str(_device),
        cuda_available=torch.cuda.is_available(),
        cls_weights=_CLS_PATH,
        cls_weights_exists=os.path.isfile(_CLS_PATH),
        cls_arch=_CLS_ARCH,
        yolo_weights=_YOLO_PATH,
        predict_uses_yolo=_USE_YOLO_IN_PREDICT,
    )


@app.get("/")
def root() -> dict[str, Any]:
    return {
        "service": "melanoma-detection-api",
        "docs": "/docs",
        "health": "/health",
        "api_v1": {
            "detect": f"{API_PREFIX}/detect",
            "detect_base64": f"{API_PREFIX}/detect/base64",
            "classify": f"{API_PREFIX}/classify",
            "classify_base64": f"{API_PREFIX}/classify/base64",
            "predict": f"{API_PREFIX}/predict",
        },
    }


@app.post(f"{API_PREFIX}/detect", response_model=DetectResponse)
async def api_detect(
    file: UploadFile = File(...),
    conf: float = Query(0.25, ge=0.0, le=1.0, description="置信度阈值"),
    iou: float = Query(0.7, ge=0.0, le=1.0, description="NMS IoU"),
) -> DetectResponse:
    """YOLOv10 仅检测：返回所有检测框（供 Java 自行裁剪或展示）。"""
    rid = uuid.uuid4().hex[:12]
    t0 = time.perf_counter()
    raw = await file.read()
    arr, w, h = _bytes_to_rgb(raw)
    yolo = get_yolo()
    dets = run_yolo_detection(yolo, arr, conf=conf, iou=iou)
    ms = (time.perf_counter() - t0) * 1000
    return DetectResponse(
        image_width=w,
        image_height=h,
        detection_count=len(dets),
        detections=[DetectBox(**d) for d in dets],
        inference_time_ms=round(ms, 2),
        request_id=rid,
    )


class Base64Body(BaseModel):
    image_data: str = Field(..., description="Base64 图片，可含 data:image/...;base64, 前缀")


@app.post(f"{API_PREFIX}/detect/base64", response_model=DetectResponse)
async def api_detect_base64(
    body: Base64Body,
    conf: float = Query(0.25, ge=0.0, le=1.0),
    iou: float = Query(0.7, ge=0.0, le=1.0),
) -> DetectResponse:
    rid = uuid.uuid4().hex[:12]
    t0 = time.perf_counter()
    raw = _decode_base64_image(body.image_data)
    arr, w, h = _bytes_to_rgb(raw)
    yolo = get_yolo()
    dets = run_yolo_detection(yolo, arr, conf=conf, iou=iou)
    ms = (time.perf_counter() - t0) * 1000
    return DetectResponse(
        image_width=w,
        image_height=h,
        detection_count=len(dets),
        detections=[DetectBox(**d) for d in dets],
        inference_time_ms=round(ms, 2),
        request_id=rid,
    )


@app.post(f"{API_PREFIX}/classify", response_model=ClassifyResponse)
async def api_classify(file: UploadFile = File(...)) -> ClassifyResponse:
    """仅分类（ConvNeXt V2 / ResNet50，由 MELO_CLS_ARCH 决定），整图输入。"""
    raw = await file.read()
    return _classify_bytes(raw, use_yolo_crop=False)


@app.post(f"{API_PREFIX}/classify/base64", response_model=ClassifyResponse)
async def api_classify_base64(body: Base64Body) -> ClassifyResponse:
    raw = _decode_base64_image(body.image_data)
    return _classify_bytes(raw, use_yolo_crop=False)


def _classify_bytes(raw: bytes, use_yolo_crop: bool) -> ClassifyResponse:
    if not raw:
        raise HTTPException(400, "空文件")
    if len(raw) > MAX_IMAGE_BYTES:
        raise HTTPException(400, f"图片过大，最大 {MAX_IMAGE_BYTES // (1024 * 1024)} MB")
    rid = uuid.uuid4().hex[:12]
    t0 = time.perf_counter()
    img = Image.open(io.BytesIO(raw)).convert("RGB")

    model = get_classifier()
    if use_yolo_crop:
        yolo = get_yolo()
        arr = np.asarray(img)
        name, pmal, conf, used = predict_with_detection_rgb(
            model, yolo, arr, _device, img_size=_CLS_IMG_SIZE
        )
    else:
        tfm = default_cls_transform(_CLS_IMG_SIZE)
        x = tfm(img).unsqueeze(0)
        name, pmal, conf = predict_tensor(model, x, _device)
        used = None

    ms = (time.perf_counter() - t0) * 1000
    return ClassifyResponse(
        success=True,
        class_name=name,
        class_name_cn="恶性" if name == "malignant" else "良性",
        confidence=round(conf, 6),
        prob_malignant=round(pmal, 6),
        prob_benign=round(1.0 - pmal, 6),
        inference_time_ms=round(ms, 2),
        request_id=rid,
        classifier_arch=_CLS_ARCH,
        used_detection_crop=used,
    )


@app.post(f"{API_PREFIX}/predict", response_model=PredictResponse)
async def api_predict(file: UploadFile = File(...)) -> PredictResponse:
    """
    分类；若环境变量 MELO_USE_YOLO=1，则先用 YOLOv10 取框裁剪再分类（与旧行为一致）。
    """
    raw = await file.read()
    return PredictResponse(**_classify_bytes(raw, use_yolo_crop=_USE_YOLO_IN_PREDICT).model_dump())


@app.post(f"{API_PREFIX}/predict/base64", response_model=PredictResponse)
async def api_predict_base64(body: Base64Body) -> PredictResponse:
    raw = _decode_base64_image(body.image_data)
    return PredictResponse(**_classify_bytes(raw, use_yolo_crop=_USE_YOLO_IN_PREDICT).model_dump())


# ---------- 兼容旧路径 ----------


@app.post("/predict", response_model=PredictResponse)
async def legacy_predict(file: UploadFile = File(...)) -> PredictResponse:
    raw = await file.read()
    return PredictResponse(**_classify_bytes(raw, use_yolo_crop=_USE_YOLO_IN_PREDICT).model_dump())


@app.post("/predict_base64", response_model=PredictResponse)
async def legacy_predict_base64(body: Base64Body) -> PredictResponse:
    raw = _decode_base64_image(body.image_data)
    return PredictResponse(**_classify_bytes(raw, use_yolo_crop=_USE_YOLO_IN_PREDICT).model_dump())
