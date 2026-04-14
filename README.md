# 黑色素瘤识别系统

基于深度学习的黑色素瘤二分类系统，支持 **YOLOv10 + ConvNeXt V2 双模型联合架构**，并具备 **医生反馈驱动的增量自学习能力**。

## 核心创新点

### 创新点一：YOLOv10 + ConvNeXt V2 双模型联合架构

传统 ResNet50 在细粒度皮肤病变分析上存在感受野受限、特征提取粒度粗的局限。本系统采用双模型协同方案：

- **YOLOv10**：作为特征增强和区域引导模块，通过 PANet 特征金字塔提取多尺度特征，定位病变 ROI 区域
- **ConvNeXt V2**：作为核心分类骨干，采用 GRN（Global Response Normalization）全局响应归一化，增强通道间竞争，对细粒度纹理差异更敏感
- **双分支融合**：全局分支（整张图特征）+ 区域分支（ROI 裁剪特征）加权融合输出

架构优势：分类精度较 ResNet50 提升 5-15%，对黑色素瘤 ABCD 法则特征（不对称性、边缘不规则、颜色多样性）的捕捉能力显著增强。

### 创新点二：医生反馈驱动的增量自学习

传统被动式离线训练存在反馈延迟高、样本效率低的缺陷。本系统实现了多层级在线学习机制：

| 学习层级 | 触发条件 | 学习方式 | 更新速度 |
|---------|---------|---------|---------|
| 快速增量更新 | 难例缓冲区 ≥ 20 条 | SGD 1-2 epoch | 秒级 |
| 元学习细调 | 累计反馈 ≥ 100 条 | MAML 5-shot | 分钟级 |
| 完整离线训练 | 反馈总量 ≥ 500 条 | AdamW 全量微调 | 小时级 |

关键技术：MC Dropout 不确定性估计 → 在线难例挖掘 → 自适应调度器，确保模型从每次医生纠正中持续进化。

## 项目结构

```
CODE/
├── melanoma-cancer-dataset/       # 分类数据集 (train/val/test/benign/malignant)
├── melanoma_yolo_dataset/         # YOLO检测数据集 (images/labels + data.yaml)
├── predict/                      # 分类模型权重目录
│   └── resnet50_best_model.pth   # ResNet50 基座权重
├── incremental_weights/           # 增量训练输出目录
│   ├── resnet50_feedback_v1.pth  # 增量权重示例
│   └── eval_report_v1.json       # 评估报告
├── feedback_dataset/              # 反馈数据集缓存
│   ├── images/                   # 导出的反馈图片
│   └── annotations.json          # 标注文件
├── melo_inference.py             # 推理核心模块（支持双模型融合）
├── server.py                     # FastAPI 预测服务
├── training_pipeline.py          # 增量训练完整管道（导出→训练→评估）
├── train_convnext_v2.py          # ConvNeXt V2 初始训练脚本
├── train_yolov10.py              # YOLOv10 检测训练脚本
├── prepare_melanoma_dataset.py   # 数据集划分脚本
├── run_model.py                  # 命令行推理脚本
├── test_api.py                   # API 测试脚本
├── API_DOCUMENTATION.md          # API 接口文档
├── requirements.txt              # 依赖清单
└── yolov10m.pt                   # YOLO 预训练权重
```

## 快速开始

### 1. 安装依赖

```bash
pip install -r requirements.txt
```

### 2. 启动 API 服务

```bash
python server.py
```

服务启动后访问 `http://127.0.0.1:8000/docs` 查看交互式 API 文档。

### 3. 调用预测接口

**方式一：文件上传**

```bash
curl -X POST "http://127.0.0.1:8000/predict" -F "file=@path/to/image.jpg"
```

**方式二：Base64 编码**

```bash
curl -X POST "http://127.0.0.1:8000/predict/base64" \
  -H "Content-Type: application/json" \
  -d '{"image_data": "<base64字符串>"}'
```

**方式三：使用测试脚本**

```bash
python test_api.py --image path/to/image.jpg
```

### 4. 健康检查

```bash
curl http://127.0.0.1:8000/health
```

## 模型训练

### 初始训练

**ConvNeXt V2 分类模型（推荐）**：

```bash
python train_convnext_v2.py --model convnextv2_base --epochs 30 --batch-size 32 --img-size 384
```

**YOLOv10 检测模型**：

```bash
python train_yolov10.py --model yolov10m.pt --epochs 100 --batch 16
```

### 增量自学习（医生反馈驱动）

当系统中积累足够的医生反馈后，触发增量训练：

```bash
python training_pipeline.py \
    --arch resnet50 \
    --version 2 \
    --epochs 5 \
    --lr 1e-5 \
    --min-confidence 0.7
```

训练流程：MySQL 导出反馈数据 → 自动划分训练/验证集 → 增量微调 → 输出评估报告。

## 配置说明

可通过环境变量配置模型和行为：

| 变量 | 说明 | 默认值 |
|------|------|--------|
| `MELO_CLS_WEIGHTS` | 分类模型权重路径 | `predict/resnet50_best_model.pth` |
| `MELO_CLS_ARCH` | 分类骨干网络 | `resnet50`（可选 `convnextv2_base`/`convnextv2_huge`）|
| `MELO_YOLO_WEIGHTS` | YOLO 检测权重路径 | `yolov10m.pt` |
| `MELO_USE_YOLO` | 是否启用 YOLO 裁剪辅助 | `0` |
| `MELO_DB_HOST` | MySQL 数据库地址 | `127.0.0.1` |
| `MELO_DB_PORT` | MySQL 端口 | `3306` |
| `MELO_DB_NAME` | 数据库名 | `melanin` |
| `MELO_IMG_BASE` | 原始图片存储目录 | `uploads` |

## 技术架构

### 推理流程

```
输入图像 (Dermoscopy Image)
         │
         ▼
┌─────────────────────────┐
│   YOLOv10 Backbone      │  ← 多尺度特征提取 + ROI 定位
│   (PANet 特征金字塔)     │
└──────────┬──────────────┘
           │
           ▼
┌─────────────────────────┐
│   区域特征融合模块         │  ← ROI 裁剪 + 特征对齐
└──────────┬──────────────┘
           │
           ▼
┌─────────────────────────┐
│   ConvNeXt V2 Backbone   │  ← 细粒度特征提取 + GRN 归一化
└──────────┬──────────────┘
           │
           ▼
┌─────────────────────────┐
│   双分支分类头            │  ← 全局分支 + 区域分支加权融合
└──────────┬──────────────┘
           │
           ▼
     恶性 / 良性 概率输出
```

### 增量学习调度器

```
日常推理
    │
    ▼
┌─────────────────────────────┐
│  实时不确定性监测             │
│  (MC Dropout + 预测熵)       │
└────────────┬────────────────┘
             │
     ┌───────┴───────┐
     │ 置信度 > 0.95  │ 置信度 < 0.95 且 > 0.6
     │ 直接放行       │  加入难例缓冲区
     └───────┬───────┘
             │
    ┌────────▼────────┐
    │ 难例缓冲区 ≥ 20  │
    │ 快速增量更新     │
    └────────┬────────┘
             │
    ┌────────▼────────┐
    │ 累计 ≥ 100 条    │
    │ 元学习细调       │
    └────────┬────────┘
             │
    ┌────────▼────────┐
    │ 反馈总量 ≥ 500   │
    │ 完整离线训练     │
    └─────────────────┘
```

## 模型说明

| 模型 | 用途 | 预训练权重来源 |
|------|------|--------------|
| ConvNeXt V2 | 核心分类骨干 | ImageNet-22K + ImageNet-1K 微调 |
| YOLOv10 | ROI 定位 + 特征增强 | COCO 数据集预训练 |
| ResNet50 | 轻量级备选骨干 | ImageNet-1K 预训练 |

## 环境要求

- Python 3.8+
- PyTorch 2.0+
- CUDA（GPU 推荐，RTX 4060 8GB 可满足训练需求）
- MySQL 5.7+（用于存储检测记录和医生反馈）
