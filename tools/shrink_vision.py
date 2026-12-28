"""Stores the picture model's weights in less room: 45.5 MB becomes 13 MB (42 to 11.5 MB as downloaded).

Large layers are kept in 8 bits with a scale for each output channel, the small ones, which are the
sensitive ones, in 16. ONNX Runtime turns them back into ordinary numbers when it opens the model,
so nothing changes in the app and searching is no slower. Over 68 test pictures the results were
0.999 alike on average (cosine) and 0.998 at worst, so stickers read by an older version needn't be
read again. Everything in 8 bits would save 1 MB more and was only 0.97 alike.

    pip install onnx numpy
    python tools/shrink_vision.py vision_model.onnx app/src/main/assets/models/clip_vision.onnx

The first file is onnx/vision_model.onnx from huggingface.co/Xenova/mobileclip_s0.
"""
import sys

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

LARGE = 120_000  # numbers in a layer

model = onnx.load(sys.argv[1])
g = model.graph
user = {}
for n in g.node:
    for i in n.input:
        user.setdefault(i, n)
kept, unpack = [], []
for w in list(g.initializer):
    a, n = numpy_helper.to_array(w), user.get(w.name)
    if a.dtype != np.float32 or a.size < 256 or n.op_type not in ("Conv", "MatMul"):
        kept.append(w)
    elif a.size >= LARGE:
        channel = 0 if n.op_type == "Conv" else a.ndim - 1
        scale = (np.abs(a).max(axis=tuple(i for i in range(a.ndim) if i != channel), keepdims=True) / 127).astype(np.float32)
        scale[scale == 0] = 1
        kept += [numpy_helper.from_array(np.clip(np.round(a / scale), -127, 127).astype(np.int8), w.name + "_q"), numpy_helper.from_array(scale, w.name + "_s")]
        unpack += [helper.make_node("Cast", [w.name + "_q"], [w.name + "_f"], to=TensorProto.FLOAT), helper.make_node("Mul", [w.name + "_f", w.name + "_s"], [w.name])]
    else:
        kept.append(numpy_helper.from_array(a.astype(np.float16), w.name + "_h"))
        unpack.append(helper.make_node("Cast", [w.name + "_h"], [w.name], to=TensorProto.FLOAT))
del g.initializer[:]
g.initializer.extend(kept)
nodes = unpack + list(g.node)
del g.node[:]
g.node.extend(nodes)
onnx.save(model, sys.argv[2])
