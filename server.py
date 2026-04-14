"""
黑色素瘤分类 API - 稳定版本

启动:
  python server.py

或使用 uvicorn 直接启动:
  python -m uvicorn server:app --host 0.0.0.0 --port 8000 --reload
"""
from __future__ import annotations

import base64
import io
import logging
import os
import time
import uuid
from pathlib import Path
from typing import Any

import numpy as np
import torch
from PIL import Image
from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field

# 配置日志
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)

# ============ 配置 ============
BASE_DIR = Path(__file__).parent.resolve()
CLS_WEIGHTS = os.environ.get("MELO_CLS_WEIGHTS", str(BASE_DIR / "predict" / "resnet50_best_model.pth"))
YOLO_WEIGHTS = os.environ.get("MELO_YOLO_WEIGHTS", str(BASE_DIR / "yolov10m.pt"))
USE_YOLO = os.environ.get("MELO_USE_YOLO", "0").lower() in ("1", "true", "yes")
MAX_IMAGE_SIZE = 10 * 1024 * 1024  # 10MB

# ============ 全局变量 ============
_device = None
_cls_model = None
_yolo_model = None
_startup_ok = False
_startup_error = None


# ============ 模型加载 ============
def _get_device():
    global _device
    if _device is None:
        _device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    return _device


def _load_classifier():
    """加载 ResNet50 二分类模型"""
    from torchvision.models import resnet50
    
    weights_path = Path(CLS_WEIGHTS)
    if not weights_path.exists():
        raise FileNotFoundError(f"分类权重不存在: {weights_path}")
    
    model = resnet50(weights=None)
    model.fc = torch.nn.Linear(model.fc.in_features, 1)
    
    try:
        state = torch.load(weights_path, map_location=_get_device(), weights_only=True)
    except Exception:
        state = torch.load(weights_path, map_location=_get_device())
    
    # 移除 "module." 前缀（DataParallel 保存的模型）
    if any(k.startswith("module.") for k in state.keys()):
        state = {k[7:]: v for k, v in state.items()}
    
    model.load_state_dict(state, strict=True)
    model.to(_get_device())
    model.eval()
    return model


def _load_yolo():
    """加载 YOLOv10 检测模型"""
    from ultralytics import YOLO
    weights_path = Path(YOLO_WEIGHTS)
    if not weights_path.exists():
        raise FileNotFoundError(f"YOLO权重不存在: {weights_path}")
    return YOLO(str(weights_path))


def _get_classifier():
    global _cls_model
    if _cls_model is None:
        logger.info(f"加载分类模型: {CLS_WEIGHTS}")
        _cls_model = _load_classifier()
        logger.info("分类模型加载完成")
    return _cls_model


def _get_yolo():
    global _yolo_model
    if _yolo_model is None:
        logger.info(f"加载YOLO模型: {YOLO_WEIGHTS}")
        _yolo_model = _load_yolo()
        logger.info("YOLO模型加载完成")
    return _yolo_model


# ============ 推理逻辑 ============
def _get_transform(img_size: int = 224):
    from torchvision import transforms
    return transforms.Compose([
        transforms.Resize(int(img_size * 1.14)),
        transforms.CenterCrop(img_size),
        transforms.ToTensor(),
        transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
    ])


@torch.no_grad()
def _predict_image_bytes(raw_bytes: bytes, use_yolo: bool = False) -> dict:
    """核心预测逻辑"""
    # 解析图片
    try:
        img = Image.open(io.BytesIO(raw_bytes)).convert("RGB")
    except Exception as e:
        raise ValueError(f"无法解析图片: {e}")
    
    device = _get_device()
    model = _get_classifier()
    tfm = _get_transform(224)
    
    if use_yolo:
        yolo = _get_yolo()
        arr = np.asarray(img)
        results = yolo(arr, conf=0.25, verbose=False)
        
        # 如果检测到目标，使用第一个框裁剪
        if results and len(results[0].boxes) > 0:
            box = results[0].boxes[0]
            xyxy = box.xyxy[0].cpu().numpy()
            x1, y1, x2, y2 = [int(max(0, v)) for v in xyxy]
            h, w = arr.shape[:2]
            x2, y2 = min(w, x2), min(h, y2)
            if x2 > x1 and y2 > y1:
                img = Image.fromarray(arr[y1:y2, x1:x2])
                used_crop = True
            else:
                used_crop = False
        else:
            used_crop = False
    else:
        used_crop = None
    
    # 分类推理
    x = tfm(img).unsqueeze(0).to(device)
    logit = model(x)
    prob_mal = float(torch.sigmoid(logit).item())
    
    if prob_mal >= 0.5:
        class_name = "malignant"
        confidence = prob_mal
    else:
        class_name = "benign"
        confidence = 1.0 - prob_mal
    
    return {
        "class_name": class_name,
        "class_name_cn": "恶性" if class_name == "malignant" else "良性",
        "confidence": round(confidence, 6),
        "prob_malignant": round(prob_mal, 6),
        "prob_benign": round(1.0 - prob_mal, 6),
        "used_detection_crop": used_crop,
    }


# ============ FastAPI 应用 ============
app = FastAPI(
    title="黑色素瘤分类 API",
    description="基于深度学习的黑色素瘤二分类服务",
    version="1.0.0",
)

# CORS 配置
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.on_event("startup")
async def startup_event():
    """应用启动时验证模型"""
    global _startup_ok, _startup_error
    
    logger.info("=" * 50)
    logger.info("黑色素瘤分类 API 启动中...")
    logger.info(f"设备: {_get_device()}")
    logger.info(f"分类权重: {CLS_WEIGHTS}")
    logger.info(f"YOLO权重: {YOLO_WEIGHTS}")
    logger.info(f"使用YOLO检测: {USE_YOLO}")
    
    try:
        # 预加载分类模型
        _get_classifier()
        
        # 如果启用YOLO，也预加载
        if USE_YOLO:
            _get_yolo()
        
        _startup_ok = True
        logger.info("=" * 50)
        logger.info("API 启动成功!")
        logger.info("=" * 50)
        
    except Exception as e:
        _startup_ok = False
        _startup_error = str(e)
        logger.error(f"启动失败: {e}")
        logger.error("请确保模型权重文件存在后重启服务")


@app.get("/")
async def root():
    """API 根路径"""
    return {
        "name": "黑色素瘤分类 API",
        "version": "1.0.0",
        "docs": "/docs",
        "health": "/health",
    }


@app.get("/health")
async def health():
    """健康检查接口"""
    status = {
        "ok": _startup_ok,
        "device": str(_get_device()),
        "cuda_available": torch.cuda.is_available(),
        "cls_weights": CLS_WEIGHTS,
        "cls_weights_exists": os.path.exists(CLS_WEIGHTS),
        "yolo_weights": YOLO_WEIGHTS,
        "yolo_weights_exists": os.path.exists(YOLO_WEIGHTS),
        "use_yolo": USE_YOLO,
    }
    
    if _startup_error:
        status["error"] = _startup_error
    
    return status


class PredictResponse(BaseModel):
    success: bool
    class_name: str = Field(description="malignant(恶性) 或 benign(良性)")
    class_name_cn: str = Field(description="中文类别名")
    confidence: float = Field(description="预测置信度")
    prob_malignant: float = Field(description="恶性概率")
    prob_benign: float = Field(description="良性概率")
    inference_time_ms: float = Field(description="推理耗时(毫秒)")
    request_id: str


@app.post("/predict", response_model=PredictResponse)
async def predict(file: UploadFile = File(...)):
    """
    图片预测接口
    
    上传一张图片，返回预测结果
    
    - **file**: 图片文件 (支持 jpg, png, bmp, webp)
    """
    rid = uuid.uuid4().hex[:12]
    t0 = time.perf_counter()
    
    # 检查启动状态
    if not _startup_ok:
        raise HTTPException(
            status_code=503,
            detail=f"服务未就绪: {_startup_error or '未知错误'}"
        )
    
    # 检查文件大小
    content = await file.read()
    if len(content) == 0:
        raise HTTPException(status_code=400, detail="空文件")
    if len(content) > MAX_IMAGE_SIZE:
        raise HTTPException(
            status_code=400,
            detail=f"文件过大，最大支持 {MAX_IMAGE_SIZE // (1024*1024)}MB"
        )
    
    # 检查文件类型
    content_type = file.content_type or ""
    allowed_types = ["image/jpeg", "image/png", "image/bmp", "image/webp"]
    if content_type and content_type not in allowed_types:
        raise HTTPException(
            status_code=400,
            detail=f"不支持的文件类型: {content_type}，支持: {', '.join(allowed_types)}"
        )
    
    try:
        result = _predict_image_bytes(content, use_yolo=USE_YOLO)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:
        logger.error(f"预测失败 [{rid}]: {e}")
        raise HTTPException(status_code=500, detail=f"预测失败: {e}")
    
    ms = (time.perf_counter() - t0) * 1000
    
    return PredictResponse(
        success=True,
        inference_time_ms=round(ms, 2),
        request_id=rid,
        **result
    )


class Base64Request(BaseModel):
    image_data: str = Field(description="Base64编码的图片，可选 data:image/...;base64, 前缀")


@app.post("/predict/base64", response_model=PredictResponse)
async def predict_base64(body: Base64Request):
    """
    Base64图片预测接口
    
    发送Base64编码的图片数据
    """
    rid = uuid.uuid4().hex[:12]
    t0 = time.perf_counter()
    
    if not _startup_ok:
        raise HTTPException(status_code=503, detail=f"服务未就绪: {_startup_error}")
    
    # 解析Base64
    s = body.image_data.strip()
    if "," in s:
        s = s.split(",", 1)[1]
    
    try:
        raw = base64.b64decode(s)
    except Exception as e:
        raise HTTPException(status_code=400, detail=f"Base64解码失败: {e}")
    
    if len(raw) > MAX_IMAGE_SIZE:
        raise HTTPException(status_code=400, detail=f"图片过大，最大支持 {MAX_IMAGE_SIZE // (1024*1024)}MB")
    
    try:
        result = _predict_image_bytes(raw, use_yolo=USE_YOLO)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:
        logger.error(f"预测失败 [{rid}]: {e}")
        raise HTTPException(status_code=500, detail=f"预测失败: {e}")
    
    ms = (time.perf_counter() - t0) * 1000
    
    return PredictResponse(
        success=True,
        inference_time_ms=round(ms, 2),
        request_id=rid,
        **result
    )


# ============ 模型热重载（支持增量训练后热更新） ============
_reload_lock = False
_reload_log = []


@app.post("/training/reload")
async def reload_model():
    """
    热重载分类模型权重。

    由 Java 后端在增量训练完成后调用，将 incremental_weights/ 目录下的
    新权重文件加载到内存，替换当前运行的模型。

    返回加载结果和新旧模型版本信息。
    """
    global _cls_model, _reload_lock, _reload_log

    if _reload_lock:
        return {"success": False, "message": "重载正在进行中，请稍候"}

    _reload_lock = True
    _reload_log.clear()

    try:
        incremental_dir = BASE_DIR / "incremental_weights"
        if not incremental_dir.exists():
            return {"success": False, "message": f"目录不存在: {incremental_dir}"}

        # 查找最新的反馈训练权重文件
        import glob
        pattern = str(incremental_dir / "*_feedback_v*.pth")
        candidates = sorted(glob.glob(pattern), key=os.path.getmtime, reverse=True)

        if not candidates:
            return {"success": False, "message": f"未找到增量权重文件: {pattern}"}

        new_weights = candidates[0]
        _reload_log.append(f"找到候选权重: {new_weights}")

        # 获取当前加载路径（用于对比）
        current_weights = os.environ.get(
            "MELO_CLS_WEIGHTS",
            str(BASE_DIR / "predict" / "resnet50_best_model.pth")
        )
        _reload_log.append(f"当前权重: {current_weights}")

        # 如果相同路径则跳过
        if os.path.normpath(new_weights) == os.path.normpath(current_weights):
            _reload_log.append("新权重与当前相同，无需重载")
            return {"success": True, "message": "权重相同，无需重载", "reloaded": False,
                    "new_weights": new_weights, "current_weights": current_weights}

        # 重新加载模型
        logger.info(f"热重载模型: {new_weights}")
        _reload_log.append(f"开始加载: {new_weights}")

        device = _get_device()
        from torchvision.models import resnet50

        new_model = resnet50(weights=None)
        new_model.fc = torch.nn.Linear(new_model.fc.in_features, 1)

        try:
            state = torch.load(new_weights, map_location=device, weights_only=True)
        except Exception:
            state = torch.load(new_weights, map_location=device)

        if any(k.startswith("module.") for k in state.keys()):
            state = {k[7:]: v for k, v in state.items()}

        new_model.load_state_dict(state, strict=True)
        new_model.to(device)
        new_model.eval()

        _cls_model = new_model
        _reload_log.append("模型加载成功")

        # 清理 GPU 缓存
        if torch.cuda.is_available():
            torch.cuda.empty_cache()
            _reload_log.append("GPU 缓存已清理")

        return {
            "success": True,
            "message": "模型热重载成功",
            "reloaded": True,
            "new_weights": new_weights,
            "current_weights": current_weights,
            "device": str(device),
            "log": _reload_log,
        }

    except Exception as e:
        logger.error(f"模型热重载失败: {e}")
        _reload_log.append(f"失败: {e}")
        return {"success": False, "message": f"热重载失败: {e}", "log": _reload_log}
    finally:
        _reload_lock = False


@app.get("/training/reload/status")
async def reload_status():
    """查询模型热重载状态和日志"""
    return {
        "reloading": _reload_lock,
        "log": list(_reload_log),
        "loaded_weights": CLS_WEIGHTS,
        "weights_exists": os.path.exists(CLS_WEIGHTS),
    }


# ============ 启动入口 ============
if __name__ == "__main__":
    import uvicorn
    
    print("\n" + "=" * 50)
    print("黑色素瘤分类 API")
    print("=" * 50)
    print("访问 http://localhost:8000/docs 查看API文档")
    print("按 Ctrl+C 停止服务")
    print("=" * 50 + "\n")
    
    uvicorn.run(
        "server:app",
        host="0.0.0.0",
        port=8000,
        reload=False,
        log_level="info",
    )
