"""
反馈数据集构建脚本

从 MySQL 数据库中导出带有用户反馈的检测数据，构建可用于模型增量学习的训练数据集。

使用方式:
    python feedback_dataset.py --output feedback_images --min-confidence 0.7 --format coco

依赖:
    pip install mysql-connector-python tqdm
"""
import argparse
import os
import shutil
import sys
from pathlib import Path

DB_HOST = os.environ.get("MELO_DB_HOST", "127.0.0.1")
DB_PORT = int(os.environ.get("MELO_DB_PORT", "3306"))
DB_USER = os.environ.get("MELO_DB_USER", "root")
DB_PASS = os.environ.get("MELO_DB_PASS", "507024")
DB_NAME = os.environ.get("MELO_DB_NAME", "melanin")

IMG_BASE_DIR = Path(os.environ.get("MELO_IMG_BASE", "uploads"))

CLASS_MAP = {"malignant": 1, "benign": 0}


def _parse_ai_result(text: str) -> tuple[str | None, float | None]:
    """从 ai_result 文本解析 class_name 和 confidence。"""
    if not text:
        return None, None
    if "恶性" in text:
        cls = "malignant"
    elif "良性" in text:
        cls = "benign"
    else:
        return None, None
    import re
    m = re.search(r"Confidence:\s*([\d.]+)", text, re.IGNORECASE)
    if not m:
        m = re.search(r"\(([\d.]+)%\)", text)
    conf = float(m.group(1)) / 100 if m else None
    return cls, conf


def _get_connection():
    try:
        import mysql.connector
        return mysql.connector.connect(
            host=DB_HOST, port=DB_PORT,
            user=DB_USER, password=DB_PASS,
            database=DB_NAME, charset="utf8mb4",
        )
    except ImportError:
        print("[ERROR] 请安装 mysql-connector-python: pip install mysql-connector-python")
        sys.exit(1)


def export(output_dir: str, min_confidence: float, file_format: str):
    """
    从数据库导出反馈数据。

    导出结构（file_format=coco）:
        output/
        ├── annotations.json      # COCO 格式标注
        └── images/              # 对应图片
    """
    output = Path(output_dir)
    img_dir = output / "images"
    img_dir.mkdir(parents=True, exist_ok=True)

    conn = _get_connection()
    cursor = conn.cursor(dictionary=True)

    query = """
        SELECT df.id AS feedback_id, df.detection_id, df.user_id, df.vote,
               df.comment, df.create_time AS feedback_time,
               dr.image_url, dr.ai_result, dr.create_time AS detect_time,
               u.user_name
        FROM detection_feedback df
        JOIN detection_record dr ON df.detection_id = dr.id
        JOIN user u ON df.user_id = u.id
        ORDER BY df.create_time DESC
    """
    cursor.execute(query)
    rows = cursor.fetchall()
    cursor.close()
    conn.close()

    print(f"[INFO] 共获取 {len(rows)} 条反馈记录")

    annotations = []
    img_counter = 0
    low_conf_count = 0
    missing_img_count = 0

    for row in rows:
        cls, conf = _parse_ai_result(row["ai_result"])
        if cls is None:
            print(f"  [WARN] 无法解析 ai_result: id={row['feedback_id']}, text={row['ai_result']}")
            continue
        if conf is not None and conf < min_confidence:
            low_conf_count += 1
            continue

        img_url: str = row["image_url"] or ""
        if img_url.startswith("/"):
            img_url = img_url.lstrip("/")

        local_path = IMG_BASE_DIR / img_url if IMG_BASE_DIR.is_dir() else Path(img_url)
        if not local_path.exists():
            missing_img_count += 1
            continue

        img_counter += 1
        ext = local_path.suffix or ".jpg"
        new_name = f"{img_counter:06d}{ext}"
        dest_path = img_dir / new_name
        shutil.copy2(local_path, dest_path)

        vote_label = 1 if row["vote"] == 1 else 0

        item = {
            "id": img_counter,
            "file_name": new_name,
            "relative_path": str(dest_path),
            "ai_class": cls,
            "ai_confidence": round(conf, 4) if conf else None,
            "user_vote": vote_label,
            "user_comment": row["comment"],
            "detection_id": row["detection_id"],
            "user_id": row["user_id"],
            "user_name": row["user_name"],
            "detect_time": str(row["detect_time"]),
            "feedback_time": str(row["feedback_time"]),
        }
        annotations.append(item)

    cursor.close()
    conn.close()

    import json
    ann_file = output / "annotations.json"
    with open(ann_file, "w", encoding="utf-8") as f:
        json.dump({
            "total_samples": len(annotations),
            "vote_1_count": sum(1 for a in annotations if a["user_vote"] == 1),
            "vote_0_count": sum(1 for a in annotations if a["user_vote"] == 0),
            "min_confidence_filter": min_confidence,
            "low_confidence_skipped": low_conf_count,
            "missing_image_skipped": missing_img_count,
            "images": annotations,
        }, f, ensure_ascii=False, indent=2)

    print(f"[DONE] 导出完成: {img_counter} 条可用样本")
    print(f"  ├── 图片目录: {img_dir}")
    print(f"  └── 标注文件: {ann_file}")
    print(f"  ├── 点赞(准确)样本: {sum(1 for a in annotations if a['user_vote'] == 1)}")
    print(f"  └── 点叉(不准确)样本: {sum(1 for a in annotations if a['user_vote'] == 0)}")
    if low_confidence_filter:
        print(f"  [过滤] 低置信度跳过: {low_conf_count}")
    if missing_img_count:
        print(f"  [过滤] 图片缺失跳过: {missing_img_count}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="从数据库导出用户反馈数据为训练集")
    parser.add_argument("--output", default="feedback_dataset", help="导出根目录")
    parser.add_argument("--min-confidence", type=float, default=0.0,
                        help="仅导出 AI 置信度 >= 此值的样本 (0~1)")
    parser.add_argument("--format", dest="fmt", default="coco",
                        choices=["coco"],
                        help="导出格式 (仅支持 coco)")
    args = parser.parse_args()
    min_confidence_filter = args.min_confidence
    export(args.output, args.min_confidence, args.fmt)
