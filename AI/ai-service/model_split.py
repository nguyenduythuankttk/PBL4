"""Tách food30.onnx thành 2 khúc: BACKBONE (ảnh -> 2048 số) + LỚP CUỐI (W, b).

Vì sao tách:
  ảnh ─► backbone (đóng băng) ─► f (2048 số) ─► logits = f · Wᵀ + b ─► softmax ─► xác suất từng món
  Muốn dạy thêm món chỉ cần học lại W, b (vài giây trên CPU), backbone giữ nguyên.

Cuối đồ thị food30.onnx: GlobalAveragePool -> Flatten (2048 số) -> Gemm(fc.weight 30×2048, fc.bias, transB=1) -> logits.
Cắt ngay đầu ra của Flatten = đầu vào thứ nhất của nút Gemm sinh ra "logits".

Cần thư viện `onnx` (CHỈ ở đây và trong AI/tools, không có trong requirements.txt của service):
  pip install -r AI/tools/requirements.txt
Service không có `onnx` thì vẫn chạy: dùng file đã tách sẵn (model/backbone.onnx + model/head.npz), xem model_store.py.
"""
from pathlib import Path

import numpy as np

BACKBONE_FILE = "backbone.onnx"
HEAD_FILE = "head.npz"


def tach(food30_path, out_dir):
    """Đọc food30.onnx, ghi out_dir/backbone.onnx + out_dir/head.npz (W float32 N×2048, b float32 N).

    Trả về (đường dẫn backbone, đường dẫn head, tên tensor đặc trưng).
    """
    import onnx  # import muộn: chỉ máy chạy công cụ tách mới cần
    from onnx import numpy_helper

    food30_path, out_dir = Path(food30_path), Path(out_dir)
    model = onnx.load(str(food30_path))
    graph = model.graph
    out_name = graph.output[0].name
    gemm = next((n for n in graph.node if n.op_type == "Gemm" and out_name in n.output), None)
    if gemm is None:
        raise ValueError(f"{food30_path}: không thấy nút Gemm sinh ra '{out_name}' (đồ thị khác food30 đã biết)")
    attrs = {a.name: onnx.helper.get_attribute_value(a) for a in gemm.attribute}
    if attrs.get("transB", 0) != 1 or attrs.get("alpha", 1.0) != 1.0 or attrs.get("beta", 1.0) != 1.0:
        raise ValueError(f"Gemm có tham số lạ {attrs}: cần transB=1, alpha=beta=1 để tách thành f·Wᵀ+b")
    feat_name, w_name, b_name = gemm.input[0], gemm.input[1], gemm.input[2]
    inits = {i.name: i for i in graph.initializer}
    W = numpy_helper.to_array(inits[w_name]).astype(np.float32)
    b = numpy_helper.to_array(inits[b_name]).astype(np.float32)

    out_dir.mkdir(parents=True, exist_ok=True)
    backbone_path = out_dir / BACKBONE_FILE
    # extract_model giữ đúng phần đồ thị từ "input" tới tensor đặc trưng, bỏ Gemm và fc.weight / fc.bias
    onnx.utils.extract_model(str(food30_path), str(backbone_path), [graph.input[0].name], [feat_name])
    head_path = out_dir / HEAD_FILE
    np.savez(head_path, W=W, b=b)
    return backbone_path, head_path, feat_name
