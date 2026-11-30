"""Train a small NEXUS language model from random initialization.

Input: UTF-8 .txt files in a directory. No pretrained weights/tokenizer are used.
This is a research prototype; a tiny model is not ChatGPT-equivalent.
"""
from __future__ import annotations

import argparse
import json
import math
import random
from pathlib import Path

import torch

from nexus_model import NexusTransformer, NexusTransformerConfig
from nexus_tokenizer import NexusByteTokenizer, EOS_ID


def load_corpus(directory: Path) -> str:
    files = sorted(directory.rglob("*.txt"))
    if not files:
        raise SystemExit(f"No .txt training files found in {directory}")
    chunks = []
    for path in files:
        text = path.read_text(encoding="utf-8", errors="replace").strip()
        if text:
            chunks.append(text)
    if not chunks:
        raise SystemExit("Training text files are empty")
    return "\n\n".join(chunks)


def make_batch(data, batch_size, context, device):
    if data.numel() <= context + 1:
        raise ValueError("Corpus is too small for the selected context length")
    starts = torch.randint(0, data.numel() - context - 1, (batch_size,))
    x = torch.stack([data[i:i + context] for i in starts])
    y = torch.stack([data[i + 1:i + context + 1] for i in starts])
    return x.to(device), y.to(device)


@torch.no_grad()
def estimate_loss(model, train_data, val_data, batch_size, context, device, steps=10):
    model.eval()
    result = {}
    for name, data in (("train", train_data), ("validation", val_data)):
        losses = []
        for _ in range(steps):
            x, y = make_batch(data, batch_size, context, device)
            _, loss = model(x, y)
            losses.append(loss.item())
        result[name] = sum(losses) / len(losses)
    model.train()
    return result


def main():
    parser = argparse.ArgumentParser(description="Train NEXUS Transformer from scratch")
    parser.add_argument("--data", type=Path, required=True, help="Directory containing UTF-8 .txt files")
    parser.add_argument("--out", type=Path, default=Path("artifacts/nexus-small"))
    parser.add_argument("--steps", type=int, default=1000)
    parser.add_argument("--batch-size", type=int, default=8)
    parser.add_argument("--context", type=int, default=128)
    parser.add_argument("--width", type=int, default=128)
    parser.add_argument("--layers", type=int, default=4)
    parser.add_argument("--heads", type=int, default=4)
    parser.add_argument("--learning-rate", type=float, default=3e-4)
    parser.add_argument("--eval-every", type=int, default=100)
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    if args.steps < 1 or args.batch_size < 1 or args.eval_every < 1:
        parser.error("steps, batch-size and eval-every must be positive")
    random.seed(args.seed)
    torch.manual_seed(args.seed)
    device = "cuda" if torch.cuda.is_available() else "cpu"
    print(f"Device: {device}. Model weights will be initialized randomly.")

    tokenizer = NexusByteTokenizer()
    corpus = load_corpus(args.data)
    ids = tokenizer.encode(corpus, add_bos=True, add_eos=True)
    data = torch.tensor(ids, dtype=torch.long)
    split = max(args.context + 2, int(data.numel() * 0.9))
    split = min(split, data.numel() - 1)
    train_data, val_data = data[:split], data[split:]
    if val_data.numel() <= args.context + 1:
        val_data = train_data[-(args.context + 2):]
    config = NexusTransformerConfig(
        vocab_size=tokenizer.vocab_size, width=args.width, layers=args.layers,
        heads=args.heads, context=args.context,
    )
    model = NexusTransformer(config).to(device)
    optimizer = torch.optim.AdamW(model.parameters(), lr=args.learning_rate)
    args.out.mkdir(parents=True, exist_ok=True)
    tokenizer.save(args.out / "tokenizer.json")
    (args.out / "config.json").write_text(json.dumps(config.to_dict(), indent=2) + "\n", encoding="utf-8")

    for step in range(1, args.steps + 1):
        x, y = make_batch(train_data, args.batch_size, args.context, device)
        _, loss = model(x, y)
        optimizer.zero_grad(set_to_none=True)
        loss.backward()
        torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
        optimizer.step()
        if step == 1 or step % args.eval_every == 0 or step == args.steps:
            metrics = estimate_loss(model, train_data, val_data, args.batch_size, args.context, device)
            print(f"step={step} train_loss={metrics['train']:.4f} val_loss={metrics['validation']:.4f}")
            checkpoint = {
                "format": "nexus-random-init-transformer-v1",
                "step": step,
                "model_state": model.state_dict(),
                "optimizer_state": optimizer.state_dict(),
                "config": config.to_dict(),
                "metrics": metrics,
                "seed": args.seed,
            }
            temporary = args.out / "checkpoint.tmp"
            torch.save(checkpoint, temporary)
            temporary.replace(args.out / "checkpoint.pt")

    prompt = tokenizer.encode("NEXUS:", add_bos=True)
    sample = model.generate(torch.tensor([prompt], dtype=torch.long, device=device), max_new_tokens=80)
    print("\nSample (quality is expected to be low in a first small run):")
    print(tokenizer.decode(sample[0].tolist()))


if __name__ == "__main__":
    main()
