# 黑色素瘤识别系统 - API 接口文档

## 启动服务

```bash
cd D:\黑色素\作品集\CODE
python server.py
```

或使用 uvicorn：

```bash
python -m uvicorn server:app --host 0.0.0.0 --port 8000
```

**访问地址：**

- API 文档：`http://127.0.0.1:8000/docs`
- 健康检查：`http://127.0.0.1:8000/health`

---

## 环境变量

| 变量 | 说明 | 默认值 |
|------|------|--------|
| `MELO_CLS_WEIGHTS` | 分类模型权重路径 | `predict/resnet50_best_model.pth` |
| `MELO_CLS_ARCH` | 分类骨干网络，可选 `resnet50` / `convnextv2_base` / `convnextv2_huge` | `resnet50` |
| `MELO_YOLO_WEIGHTS` | YOLO 检测权重路径 | `yolov10m.pt` |
| `MELO_USE_YOLO` | 是否启用 YOLO 裁剪辅助（0=关闭，1=开启）| `0` |
| `MELO_DB_HOST` | MySQL 数据库地址 | `127.0.0.1` |
| `MELO_DB_PORT` | MySQL 端口 | `3306` |
| `MELO_DB_USER` | MySQL 用户名 | `root` |
| `MELO_DB_PASS` | MySQL 密码 | `507024` |
| `MELO_DB_NAME` | 数据库名 | `melanin` |
| `MELO_IMG_BASE` | 原始图片存储目录 | `uploads` |

---

## 接口列表

### `GET /health`

健康检查接口，查看服务状态、模型加载情况和设备信息。

**响应字段：**

| 字段 | 类型 | 说明 |
|------|------|------|
| `ok` | bool | 服务是否正常 |
| `device` | string | 运行设备（如 `cuda:0` 或 `cpu`）|
| `cuda_available` | bool | CUDA 是否可用 |
| `cls_weights` | string | 分类模型权重路径 |
| `cls_weights_exists` | bool | 分类权重文件是否存在 |
| `cls_arch` | string | 当前使用的分类骨干网络 |
| `yolo_weights` | string | YOLO 检测权重路径 |
| `yolo_weights_exists` | bool | YOLO 权重文件是否存在 |
| `use_yolo` | bool | 是否启用 YOLO 裁剪 |

**响应示例：**

```json
{
  "ok": true,
  "device": "cuda:0",
  "cuda_available": true,
  "cls_weights": "D:\\黑色素\\作品集\\CODE\\predict\\resnet50_best_model.pth",
  "cls_weights_exists": true,
  "cls_arch": "resnet50",
  "yolo_weights": "D:\\黑色素\\作品集\\CODE\\yolov10m.pt",
  "yolo_weights_exists": true,
  "use_yolo": false
}
```

---

### `POST /predict`

上传图片进行黑色素瘤二分类预测。

**请求：**

- Content-Type: `multipart/form-data`
- 字段名: `file`
- 支持格式: jpg, png, bmp, webp
- 最大文件大小: 10MB

**响应字段：**

| 字段 | 类型 | 说明 |
|------|------|------|
| `success` | bool | 是否成功 |
| `class_name` | string | 分类结果：`malignant`（恶性）或 `benign`（良性）|
| `class_name_cn` | string | 中文类别名 |
| `confidence` | float | 预测置信度（取两列中较高者）|
| `prob_malignant` | float | 恶性概率 |
| `prob_benign` | float | 良性概率 |
| `inference_time_ms` | float | 推理耗时（毫秒）|
| `used_yolo_crop` | bool | 是否使用了 YOLO 裁剪（仅在 `MELO_USE_YOLO=1` 时有效）|
| `request_id` | string | 请求 ID（UUID）|

**响应示例：**

```json
{
  "success": true,
  "class_name": "benign",
  "class_name_cn": "良性",
  "confidence": 0.923456,
  "prob_malignant": 0.076544,
  "prob_benign": 0.923456,
  "inference_time_ms": 156.32,
  "used_yolo_crop": false,
  "request_id": "a1b2c3d4e5f6"
}
```

---

### `POST /predict/base64`

使用 Base64 编码的图片进行预测，适用于前端直接传图片数据的场景。

**请求 Body：**

```json
{
  "image_data": "<base64编码的图片，可选 data:image/jpeg;base64, 前缀>"
}
```

**响应格式：**

同 `/predict` 接口，返回字段完全一致。

---

## 增量训练接口

增量训练不通过 HTTP API 调用，而是通过命令行脚本执行。训练管道会自动完成以下步骤：

1. 从 MySQL 导出反馈数据
2. 自动划分训练集/验证集
3. 执行增量训练
4. 生成评估报告

**触发训练命令：**

```bash
python training_pipeline.py \
    --arch resnet50 \
    --version 2 \
    --epochs 5 \
    --lr 1e-5 \
    --weight-decay 1e-4 \
    --batch-size 8 \
    --img-size 224 \
    --min-confidence 0.7
```

**参数说明：**

| 参数 | 类型 | 说明 | 默认值 |
|------|------|------|--------|
| `--arch` | string | 分类骨干网络 | `resnet50` |
| `--version` | int | 训练版本号（用于生成文件名）| `1` |
| `--epochs` | int | 训练轮数 | `5` |
| `--lr` | float | 学习率 | `1e-5` |
| `--weight-decay` | float | 权重衰减 | `1e-4` |
| `--batch-size` | int | 批大小 | `8` |
| `--img-size` | int | 输入图片尺寸 | `224` |
| `--min-confidence` | float | 最低置信度过滤阈值 | `0.7` |
| `--pretrained-weights` | string | 预训练权重路径（可选）| 自动查找 |

**训练输出：**

| 文件 | 说明 |
|------|------|
| `incremental_weights/{arch}_feedback_v{version}.pth` | 训练好的增量权重 |
| `incremental_weights/eval_report_v{version}.json` | 评估报告（包含 F1、Precision、Recall 等指标）|

**评估报告示例：**

```json
{
  "arch": "resnet50",
  "version": 1,
  "epochs": 5,
  "lr": 1e-05,
  "batch_size": 8,
  "total_feedback_samples": 17,
  "vote1_count": 15,
  "vote0_count": 2,
  "train_samples": 13,
  "val_samples": 4,
  "best_val_f1": 0.75,
  "best_metrics": {
    "accuracy": 0.75,
    "precision": 0.6667,
    "recall": 0.8571,
    "f1": 0.75,
    "tp": 2,
    "fp": 1,
    "fn": 0,
    "tn": 1
  }
}
```

---

## 调用示例

### cURL

```bash
# 文件上传预测
curl -X POST "http://127.0.0.1:8000/predict" -F "file=@test.jpg"

# Base64 预测
curl -X POST "http://127.0.0.1:8000/predict/base64" \
  -H "Content-Type: application/json" \
  -d '{"image_data": "data:image/jpeg;base64,/9j/4AAQSkZJRg..."}'

# 健康检查
curl http://127.0.0.1:8000/health
```

### Python

```python
import requests

# 文件上传预测
with open("test.jpg", "rb") as f:
    files = {"file": f}
    resp = requests.post("http://127.0.0.1:8000/predict", files=files)
    print(resp.json())

# Base64 预测
import base64
with open("test.jpg", "rb") as f:
    b64 = base64.b64encode(f.read()).decode()
resp = requests.post(
    "http://127.0.0.1:8000/predict/base64",
    json={"image_data": b64}
)
print(resp.json())
```

### JavaScript

```javascript
// 文件上传预测
const formData = new FormData();
formData.append('file', fileInput.files[0]);

fetch('http://127.0.0.1:8000/predict', {
  method: 'POST',
  body: formData
})
.then(r => r.json())
.then(d => console.log(d));
```

---

## 错误码

| 状态码 | 说明 |
|--------|------|
| 200 | 成功 |
| 400 | 请求错误（空文件、格式错误、无效 Base64 等）|
| 500 | 服务器内部错误（模型加载失败、推理异常等）|
| 503 | 服务未就绪（模型权重文件缺失）|

---

## 技术细节

### 推理流程

```
输入图像
    │
    ▼
YOLOv10 检测（如 MELO_USE_YOLO=1）
    │
    ▼
ROI 裁剪 / 原图保持
    │
    ▼
ConvNeXt V2 / ResNet50 分类
    │
    ▼
Sigmoid 概率输出
    │
    ▼
{ malignant: 0.07, benign: 0.93 }
```

### 模型权重优先级

当同时存在以下路径时，推理按以下优先级加载：

1. `MELO_CLS_WEIGHTS` 环境变量指定的路径
2. `predict/{MELO_CLS_ARCH}_best_model.pth`
3. `predict/resnet50_best_model.pth`（默认）

### ConvNeXt V2 切换示例

使用 ConvNeXt V2 Base 作为骨干网络：

```bash
set MELO_CLS_ARCH=convnextv2_base
set MELO_CLS_WEIGHTS=predict/convnextv2_base_best_model.pth
python server.py
```

或直接修改权重文件名为 `predict/resnet50_best_model.pth` 并保持 `MELO_CLS_ARCH=resnet50`。
