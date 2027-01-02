"""Leaves the rarest word pieces out of the word model: 42.8 MB becomes 34.7.

CLIP writes text with 49,408 pieces, the commonest first, and keeps 512 numbers for each: more than
half of the file. The last ones are for things like hashtags of 2019. This keeps the first KEEP, whole
words as far down as KEEP_WORDS, and every piece needed for the English side of the app's word list
and for tools/keep-words.txt.
A search that used none of the others gives the very same result as before; a rarer word is spelled
out of smaller pieces, which the model has met as well.

    pip install onnx onnxruntime numpy
    python tools/shrink_words.py OLD_FOLDER app/src/main/assets/models     # writes the three files
    python tools/shrink_words.py --compare OLD_FOLDER app/src/main/assets/models

OLD_FOLDER holds clip_text.onnx (onnx/text_model_quantized.onnx from huggingface.co/Xenova/mobileclip_s0),
clip_vocab.txt and clip_merges.txt, as they were up to version 0.9.
"""
import re
import sys
import unicodedata
from pathlib import Path

import numpy as np

KEEP = 20_000
KEEP_WORDS = 40_000  # whole words in plain letters are kept this far down; what goes are fragments, emoji and hashtags
ROOT = Path(__file__).resolve().parent.parent
TABLE = "embedding_layer.weight_quantized"
PIECES = re.compile(r"'s|'t|'re|'ve|'m|'ll|'d|[^\W\d_]+|\d|(?:[^\s\w]|_)+")


def byte_table():
    good = [*range(0x21, 0x7F), *range(0xA1, 0xAD), *range(0xAE, 0x100)]
    table, n = {b: chr(b) for b in good}, 256
    for b in range(256):
        if b not in table:
            table[b], n = chr(n), n + 1
    return table


BYTES = byte_table()


class Words:
    def __init__(self, folder):
        read = lambda f: (Path(folder) / f).read_text(encoding="utf-8").split("\n")
        self.vocab, self.merges = [x for x in read("clip_vocab.txt") if x], [x for x in read("clip_merges.txt") if x]
        self.ids = {t: i for i, t in enumerate(self.vocab)}
        self.ranks = {m: i for i, m in enumerate(self.merges)}

    def split(self, word, used=None):
        s = [BYTES[b] for b in word.encode("utf-8")]
        s[-1] += "</w>"
        while len(s) > 1:
            rank, pair = min((self.ranks.get(f"{a} {b}", 1 << 30), (a, b)) for a, b in zip(s, s[1:]))
            if rank == 1 << 30:
                break
            if used is not None:
                used.add(rank)
            out, i = [], 0
            while i < len(s):
                if tuple(s[i:i + 2]) == pair:
                    out.append(s[i] + s[i + 1])
                    i += 2
                else:
                    out.append(s[i])
                    i += 1
            s = out
        return s

    def pieces(self, text):
        text = re.sub(r"\s+", " ", unicodedata.normalize("NFC", text)).lower()
        return [p for w in PIECES.findall(text) for p in self.split(w)]

    def encode(self, text):
        n = len(self.vocab)
        row = [n - 2, *(self.ids[p] for p in self.pieces(text))][:76] + [n - 1]
        return np.array([row + [0] * (77 - len(row))], dtype=np.int64)


def wanted():
    lexicon = (ROOT / "app/src/main/assets/words/lexicon.txt").read_text(encoding="utf-8").split("\n")[1:]
    kept = (ROOT / "tools/keep-words.txt").read_text(encoding="utf-8").split("\n")
    return {w for line in [x.split("|")[0] for x in lexicon] + [k for k in kept if not k.startswith("#")] for w in PIECES.findall(line.lower())}


def shrink(old, new):
    import onnx
    from onnx import numpy_helper

    w = Words(old)
    ranks = set(range(KEEP))
    for word in wanted():
        w.split(word, ranks)
    for r, m in enumerate(w.merges[:KEEP_WORDS]):
        if re.fullmatch(r"[a-z]{4,12}</w>", m.replace(" ", "")):
            w.split(m.replace(" ", "")[:-4], ranks)
    ranks = sorted(ranks)
    first = len(w.vocab) - 2 - len(w.merges)  # the single bytes
    rows = [*range(first), *(first + r for r in ranks), len(w.vocab) - 2, len(w.vocab) - 1]
    for r in ranks:
        assert w.vocab[first + r] == w.merges[r].replace(" ", ""), r
    model = onnx.load(str(Path(old) / "clip_text.onnx"))
    for t in model.graph.initializer:
        if t.name == TABLE:
            t.CopyFrom(numpy_helper.from_array(numpy_helper.to_array(t)[rows], TABLE))
    onnx.save(model, str(Path(new) / "clip_text.onnx"))
    write = lambda f, lines: (Path(new) / f).write_bytes(("\n".join(lines) + "\n").encode("utf-8"))
    write("clip_vocab.txt", [w.vocab[i] for i in rows])
    write("clip_merges.txt", [w.merges[r] for r in ranks])
    print(f"{len(w.vocab)} pieces became {len(rows)}; {Path(new, 'clip_text.onnx').stat().st_size / 1e6:.1f} MB")


def compare(old, new):
    import onnxruntime as ort

    a, b = Words(old), Words(new)
    sa, sb = (ort.InferenceSession(str(Path(f) / "clip_text.onnx"), providers=["CPUExecutionProvider"]) for f in (old, new))
    unit = lambda v: v / np.linalg.norm(v)
    run = lambda s, w, q: unit(s.run(None, {"input_ids": w.encode(q)})[0][0])
    same = [q for q in sorted(wanted()) if a.pieces(q) == b.pieces(q)]
    print(f"kept words written the same way: {len(same)} of {len(wanted())}")
    for q in same[:: max(1, len(same) // 40)]:
        assert np.allclose(run(sa, a, q), run(sb, b, q), atol=1e-4), q
    print("and 40 of them give the same numbers")
    # Ordinary English nobody chose for this: the words of the project's own pages.
    text = " ".join(f.read_text(encoding="utf-8") for f in [ROOT / "README.md", *sorted((ROOT / "docs").glob("*.md"))])
    common = sorted({x for x in re.findall(r"\b[a-z]{3,}\b", text)})
    other = [q for q in common if a.pieces(q) != b.pieces(q)]
    print(f"words in the project's pages written the same way: {len(common) - len(other)} of {len(common)}")
    rare = other[:: max(1, len(other) // 40)]
    cos = sorted((float(run(sa, a, f"a photo of {q}") @ run(sb, b, f"a photo of {q}")), q) for q in rare)
    if cos:
        print(f"of {len(cos)} that aren't: likeness {np.mean([c for c, _ in cos]):.3f} on average, worst {cos[:6]}")


if __name__ == "__main__":
    if sys.argv[1] == "--compare":
        compare(*sys.argv[2:4])
    else:
        shrink(*sys.argv[1:3])
