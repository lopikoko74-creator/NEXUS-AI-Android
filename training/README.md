# NEXUS training experiments

**Status: research prototype only — not part of the Android inference runtime.**

The scripts in this directory experiment with training a small Transformer from random initialization:

- `nexus_model.py` — minimal Transformer implementation.
- `nexus_tokenizer.py` — byte-level tokenizer.
- `train_nexus.py` — small corpus training loop and checkpoint output.

## What this is not

This is not a pretrained assistant and will not produce ChatGPT-like capabilities from a small text folder. It currently has no validated large-scale corpus, tokenizer training, instruction tuning, preference/safety tuning, benchmark suite, GGUF export, or Android JNI loader for its checkpoint format.

The production Android application continues to use compatible GGUF models through the pinned llama.cpp runtime. The training prototype must not replace that runtime or be described as the model powering NEXUS.

## Safe development path

1. Keep experiments isolated from the Android app and production model directory.
2. Add dataset provenance/licensing checks and deduplication before using any corpus.
3. Add train/validation/test splits that avoid leakage and report perplexity plus task-specific Russian evaluations.
4. Version checkpoints and tokenizer/config together; never overwrite a known-good checkpoint.
5. Build a separately tested conversion/export path before attempting mobile inference.
6. Compare against established small GGUF models before investing in training from scratch.

No model weights, user conversations, private knowledge, or personal data belong in this repository.
