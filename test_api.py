"""
API 测试脚本

用法:
  python test_api.py                    # 测试健康检查
  python test_api.py --image test.jpg   # 测试图片预测
  python test_api.py --base64 test.jpg  # 测试Base64预测
"""
import argparse
import base64
import json
import time
from pathlib import Path

import requests


def test_health(base_url: str = "http://127.0.0.1:8000"):
    """测试健康检查接口"""
    print("\n" + "=" * 50)
    print("测试 /health 接口")
    print("=" * 50)
    
    try:
        resp = requests.get(f"{base_url}/health", timeout=10)
        resp.raise_for_status()
        data = resp.json()
        
        print(f"服务状态: {'正常' if data.get('ok') else '异常'}")
        print(f"运行设备: {data.get('device')}")
        print(f"CUDA可用: {data.get('cuda_available')}")
        print(f"分类模型: {data.get('cls_weights')}")
        print(f"模型存在: {data.get('cls_weights_exists')}")
        
        if data.get('error'):
            print(f"错误信息: {data.get('error')}")
            return False
        
        return data.get('ok', False)
    except requests.exceptions.ConnectionError:
        print("连接失败! 请确保服务已启动 (python server.py)")
        return False
    except Exception as e:
        print(f"请求失败: {e}")
        return False


def test_predict_file(base_url: str, image_path: str):
    """测试文件上传预测"""
    print("\n" + "=" * 50)
    print(f"测试 /predict 接口 (文件: {image_path})")
    print("=" * 50)
    
    path = Path(image_path)
    if not path.exists():
        print(f"文件不存在: {image_path}")
        return None
    
    try:
        with open(path, "rb") as f:
            files = {"file": (path.name, f, "image/jpeg")}
            t0 = time.perf_counter()
            resp = requests.post(f"{base_url}/predict", files=files, timeout=30)
            elapsed = time.perf_counter() - t0
        
        resp.raise_for_status()
        data = resp.json()
        
        print(f"预测结果: {data.get('class_name_cn')} ({data.get('class_name')})")
        print(f"置信度: {data.get('confidence'):.2%}")
        print(f"恶性概率: {data.get('prob_malignant'):.2%}")
        print(f"良性概率: {data.get('prob_benign'):.2%}")
        print(f"推理耗时: {data.get('inference_time_ms')}ms")
        print(f"总耗时: {elapsed*1000:.0f}ms")
        print(f"请求ID: {data.get('request_id')}")
        
        return data
    except requests.exceptions.HTTPError as e:
        print(f"HTTP错误: {e}")
        if e.response.text:
            try:
                error = json.loads(e.response.text)
                print(f"详情: {error.get('detail', e.response.text)}")
            except:
                print(e.response.text)
        return None
    except Exception as e:
        print(f"请求失败: {e}")
        return None


def test_predict_base64(base_url: str, image_path: str):
    """测试Base64预测"""
    print("\n" + "=" * 50)
    print(f"测试 /predict/base64 接口 (文件: {image_path})")
    print("=" * 50)
    
    path = Path(image_path)
    if not path.exists():
        print(f"文件不存在: {image_path}")
        return None
    
    try:
        with open(path, "rb") as f:
            b64_data = base64.b64encode(f.read()).decode()
        
        t0 = time.perf_counter()
        resp = requests.post(
            f"{base_url}/predict/base64",
            json={"image_data": b64_data},
            timeout=30
        )
        elapsed = time.perf_counter() - t0
        
        resp.raise_for_status()
        data = resp.json()
        
        print(f"预测结果: {data.get('class_name_cn')} ({data.get('class_name')})")
        print(f"置信度: {data.get('confidence'):.2%}")
        print(f"推理耗时: {data.get('inference_time_ms')}ms")
        print(f"总耗时: {elapsed*1000:.0f}ms")
        
        return data
    except requests.exceptions.HTTPError as e:
        print(f"HTTP错误: {e}")
        if e.response.text:
            try:
                error = json.loads(e.response.text)
                print(f"详情: {error.get('detail', e.response.text)}")
            except:
                print(e.response.text)
        return None
    except Exception as e:
        print(f"请求失败: {e}")
        return None


def main():
    parser = argparse.ArgumentParser(description="API 测试脚本")
    parser.add_argument("--url", default="http://127.0.0.1:8000", help="API地址")
    parser.add_argument("--image", "-i", help="测试图片路径")
    parser.add_argument("--base64", "-b", help="测试Base64图片路径")
    args = parser.parse_args()
    
    print("\n" + "=" * 50)
    print("黑色素瘤分类 API 测试")
    print("=" * 50)
    
    # 测试健康检查
    if not test_health(args.url):
        print("\n服务未就绪，退出测试")
        return 1
    
    # 测试文件上传
    if args.image:
        test_predict_file(args.url, args.image)
    
    # 测试Base64
    if args.base64:
        test_predict_base64(args.url, args.base64)
    
    print("\n" + "=" * 50)
    print("测试完成!")
    print("=" * 50 + "\n")
    return 0


if __name__ == "__main__":
    exit(main())
