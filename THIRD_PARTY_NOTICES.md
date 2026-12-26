# Third-party notices

Sticker Search bundles the models and libraries below. Each keeps its own licence, which is separate from the licence of this repository's own code.

## Models in `app/src/main/assets/models/`

| File | What it is | Source | Licence |
| --- | --- | --- | --- |
| `clip_vision.onnx` | MobileCLIP-S0 image encoder | [`Xenova/mobileclip_s0`](https://huggingface.co/Xenova/mobileclip_s0), `onnx/vision_model.onnx` | Apple's licence, in [`licenses/MobileCLIP-LICENSE.txt`](licenses/MobileCLIP-LICENSE.txt) |
| `clip_text.onnx` | MobileCLIP-S0 text encoder, 8-bit quantised | [`Xenova/mobileclip_s0`](https://huggingface.co/Xenova/mobileclip_s0), `onnx/text_model_quantized.onnx` | Apple's licence, in [`licenses/MobileCLIP-LICENSE.txt`](licenses/MobileCLIP-LICENSE.txt) |
| `clip_vocab.txt`, `clip_merges.txt` | CLIP's byte-pair vocabulary and merge list, as in the export's `tokenizer.json` | Originally from [OpenAI CLIP](https://github.com/openai/CLIP) | MIT |
| `sface.onnx` | SFace face recognition, 8-bit quantised | [`opencv/face_recognition_sface`](https://huggingface.co/opencv/face_recognition_sface), `face_recognition_sface_2021dec_int8.onnx` | Apache 2.0, in [`licenses/SFace-LICENSE.txt`](licenses/SFace-LICENSE.txt) |

The model files are unmodified copies. Their SHA-256 checksums:

```
17d3c037b1d488c10c50e09f6009ea5a198caef4e0e8f4ea5617b7cb2d067ac0  clip_vision.onnx
b8557b10e5c23a0126c6d2e6eba48d240484979007917d128953b31618a04211  clip_text.onnx
2b0e941e6f16cc048c20aee0c8e31f569118f65d702914540f7bfdc14048d78a  sface.onnx
```

### A note on MobileCLIP's licence

MobileCLIP is by Apple ([apple/ml-mobileclip](https://github.com/apple/ml-mobileclip)). The ONNX export used here ships with the Apple licence text reproduced in `licenses/MobileCLIP-LICENSE.txt`, which allows use and redistribution as long as the notice is kept.

Apple's own repository and model pages now list the MobileCLIP checkpoints under the Apple Machine Learning Research Model licence, which limits use to non-commercial research. If you plan to redistribute the app or ship it in a product, check which terms apply to you first, or swap in a picture model whose licence you are sure of. `ml/Clip.kt` and the thresholds in `data/Semantic.kt` are what depend on the model.

## Libraries

| Library | Used for | Licence |
| --- | --- | --- |
| [ML Kit](https://developers.google.com/ml-kit) text recognition (Latin, Devanagari) and face detection | Reading text, finding faces | [ML Kit Terms of Service](https://developers.google.com/ml-kit/terms) |
| [ONNX Runtime](https://github.com/microsoft/onnxruntime) | Running the models above | MIT |
| [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) | The letters of the app’s titles | [SIL Open Font License 1.1](licenses/OFL-bricolage-grotesque.txt) |
| [Google Mobile Ads SDK](https://developers.google.com/admob/android/next-gen/quick-start) and [User Messaging Platform](https://developers.google.com/admob/android/privacy) | Ads, for people who say yes, and Google's consent form | [Android SDK licence](https://developer.android.com/studio/terms.html), with [Google's AdMob policies](https://support.google.com/admob/answer/6128543) |
| [AndroidX](https://developer.android.com/jetpack/androidx) and [Material Components for Android](https://github.com/material-components/material-components-android) | App framework and UI | Apache 2.0 |
| [Kotlin](https://github.com/JetBrains/kotlin) and [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Language and concurrency | Apache 2.0 |
| [JUnit 4](https://github.com/junit-team/junit4) | Unit tests only | EPL 1.0 |

## Trademarks

WhatsApp is a trademark of its owner. Sticker Search is an independent app and is not affiliated with, sponsored by or endorsed by WhatsApp or Meta.
