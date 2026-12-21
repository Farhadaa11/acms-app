"""Export the ACMS web face-api weights for native inference (numpy, onnx)."""
import json
from pathlib import Path
import numpy as np
from onnx import helper as h, numpy_helper, TensorProto, checker, save

app = Path(__file__).resolve().parents[1]
source = app.parent / "Next-Admin-Laravel/public/vendor/face-api/models"
target = app / "app/src/main/assets/face"


class Graph:
    def __init__(self, model):
        manifest = json.loads((source / f"{model}-weights_manifest.json").read_text())[0]
        self.params = {}
        self.nodes = []
        self.constants = []
        with (source / manifest["paths"][0]).open("rb") as stream:
            for w in manifest["weights"]:
                q = w.get("quantization")
                dtype = q["dtype"] if q else w["dtype"]
                a = np.fromfile(stream, dtype, int(np.prod(w["shape"]))).reshape(w["shape"])
                if q:
                    a = a.astype(np.float32) * q["scale"] + q["min"]
                self.params[w["name"]] = a
            assert not stream.read(1)

    def op(self, kind, *args, **attrs):
        inputs = []
        for arg in args:
            if isinstance(arg, str):
                inputs.append(arg)
            else:
                name = f"param{len(self.constants)}"
                self.constants.append(numpy_helper.from_array(np.asarray(arg), name))
                inputs.append(name)
        output = f"layer{len(self.nodes)}"
        self.nodes.append(h.make_node(kind, inputs, [output], **attrs))
        return output

    def conv(self, x, key, stride=1, valid=False, scale=False):
        w = self.params
        bias = w[key + "/bias"]
        pad = "VALID" if valid else "SAME_UPPER"
        if key + "/depthwise_filter" in w:
            weights = w[key + "/depthwise_filter"].transpose(2, 3, 0, 1)
            x = self.op("Conv", x, weights, group=len(weights), strides=[stride]*2, auto_pad=pad)
            weights = w[key + "/pointwise_filter"]
            stride = 1
        else:
            weights = w[key + "/filters"]
        if scale:
            prefix = key.removesuffix("/conv") + "/scale/"
            weights = weights * w[prefix + "weights"]
            bias = bias * w[prefix + "weights"] + w[prefix + "biases"]
        return self.op("Conv", x, weights.transpose(3, 2, 0, 1), bias,
                       strides=[stride]*2, auto_pad=pad)

    def export(self, name, size, output, shape):
        tensor = lambda key, dims: h.make_tensor_value_info(key, TensorProto.FLOAT, [1, *dims])
        graph = h.make_graph(self.nodes, name, [tensor("rgb", [3, size, size])],
                             [tensor(output, shape)], self.constants)
        model = h.make_model(graph, opset_imports=[h.make_opsetid("", 17)], ir_version=9)
        checker.check_model(model, full_check=True)
        save(model, target / f"{name}.onnx")


def recognition():
    g = Graph("face_recognition_model")
    x = g.op("Relu", g.conv("rgb", "conv32_down/conv", 2, True, True))
    x = g.op("MaxPool", x, kernel_shape=[3, 3], strides=[2, 2])
    # Valid stride-two convolutions and the skip pool differ on even inputs.
    side, channels = 35, 32
    for block in ["32_1", "32_2", "32_3", "64_down", "64_1", "64_2", "64_3",
                  "128_down", "128_1", "128_2", "256_down", "256_1", "256_2", "256_down_out"]:
        down = "down" in block
        key = "conv" + block
        y = g.conv(x, key + "/conv1/conv", 2 if down else 1, down, True)
        y = g.conv(g.op("Relu", y), key + "/conv2/conv", scale=True)
        if down:
            x = g.op("AveragePool", x, kernel_shape=[2, 2], strides=[2, 2])
            if side % 2 == 0:
                y = g.op("Pad", y, np.array([0,0,0,0,0,0,1,1], dtype=np.int64))
            side //= 2
            if channels < 256:
                x = g.op("Pad", x, np.array([0,0,0,0,0,channels,0,0], dtype=np.int64))
                channels *= 2
        x = g.op("Relu", g.op("Add", x, y))
    x = g.op("Flatten", g.op("GlobalAveragePool", x))
    g.export("descriptor", 150, g.op("MatMul", x, g.params["fc"]), [128])


def landmarks():
    g = Graph("face_landmark_68_model")
    x = "rgb"
    for block in range(4):
        key = f"dense{block}/conv"
        x = g.op("Relu", g.conv(x, key + "0", 2))
        total = x
        for layer in range(1, 4):
            total = g.op("Add", total, g.conv(x, key + str(layer)))
            x = g.op("Relu", total)
    x = g.op("Flatten", g.op("GlobalAveragePool", x))
    g.export("points", 112, g.op("Gemm", x, g.params["fc/weights"], g.params["fc/bias"]), [136])


def detector():
    g = Graph("tiny_face_detector_model")
    x = "rgb"
    for layer in range(6):
        x = g.op("LeakyRelu", g.conv(x, f"conv{layer}", valid=layer == 0), alpha=0.1)
        x = g.op("MaxPool", x, kernel_shape=[2,2], strides=[1 if layer == 5 else 2]*2,
                 auto_pad="SAME_UPPER")
    g.export("detector", "side", g.conv(x, "conv8"), [25, "rows", "cols"])


if __name__ == "__main__":
    detector()
    landmarks()
    recognition()
