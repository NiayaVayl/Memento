"""Prepare the offline Chinese title encoder and Android runtime from the project root."""

import hashlib
import os
from pathlib import Path
import urllib.request

ROOT = Path(__file__).resolve().parents[1] / ".tools"
REVISION = "75c43b069aac4d136ba6bc1122f995fedcfd2781"
HF = os.environ.get("HF_ENDPOINT", "https://huggingface.co").rstrip("/")
BASE = f"{HF}/Xenova/bge-small-zh-v1.5/resolve/{REVISION}"
FILES = [
    (f"{BASE}/onnx/model_quantized.onnx", "models/bge-small-zh/model_quantized.onnx",
     "15b717c382bcb518ba457b93ea6850ede7f4f1cd8937454aa06972366cd19bcc"),
    (f"{BASE}/vocab.txt", "models/bge-small-zh/vocab.txt",
     "45bbac6b341c319adc98a532532882e91a9cefc0329aa57bac9ae761c27b291c"),
    ("https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/"
     "1.22.0/onnxruntime-android-1.22.0.aar", "onnxruntime-android-1.22.0.aar",
     "04a4617a9c797cf49225595e45b5546081cb34c86ac817581141577d3b7dbfe2"),
]


def fetch(url, name, digest):
    path = ROOT / name
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists() or hashlib.sha256(path.read_bytes()).hexdigest() != digest:
        with urllib.request.urlopen(url, timeout=150) as response:
            data = response.read()
        if hashlib.sha256(data).hexdigest() != digest:
            raise RuntimeError(f"Checksum mismatch for {name}")
        path.write_bytes(data)
    print("Verified", name)


if __name__ == "__main__":
    for item in FILES:
        fetch(*item)
