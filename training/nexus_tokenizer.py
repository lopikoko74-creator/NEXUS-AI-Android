"""NEXUS byte tokenizer.

A deliberately dependency-free tokenizer trained from no external vocabulary.
UTF-8 bytes make the initial prototype multilingual without pretrained assets.
IDs: PAD=0, BOS=1, EOS=2, byte values 0..255 map to IDs 3..258.
"""
from __future__ import annotations

import json
from pathlib import Path
from typing import Iterable

PAD_ID = 0
BOS_ID = 1
EOS_ID = 2
BYTE_OFFSET = 3
VOCAB_SIZE = BYTE_OFFSET + 256


class NexusByteTokenizer:
    vocab_size = VOCAB_SIZE
    pad_id = PAD_ID
    bos_id = BOS_ID
    eos_id = EOS_ID

    def encode(self, text: str, add_bos: bool = True, add_eos: bool = False) -> list[int]:
        ids = [BYTE_OFFSET + value for value in text.encode("utf-8")]
        if add_bos:
            ids.insert(0, BOS_ID)
        if add_eos:
            ids.append(EOS_ID)
        return ids

    def decode(self, ids: Iterable[int], skip_special: bool = True) -> str:
        data = bytearray()
        for token_id in ids:
            token_id = int(token_id)
            if token_id < BYTE_OFFSET:
                if skip_special:
                    continue
                raise ValueError(f"Special token {token_id} cannot be decoded as UTF-8 data")
            if token_id >= VOCAB_SIZE:
                raise ValueError(f"Token id {token_id} is outside vocabulary")
            data.append(token_id - BYTE_OFFSET)
        return data.decode("utf-8", errors="replace")

    def save(self, path: str | Path) -> None:
        payload = {
            "format": "nexus-byte-tokenizer-v1",
            "vocab_size": VOCAB_SIZE,
            "special_tokens": {"pad": PAD_ID, "bos": BOS_ID, "eos": EOS_ID},
            "byte_offset": BYTE_OFFSET,
            "origin": "NEXUS implementation; no pretrained vocabulary",
        }
        Path(path).write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    @classmethod
    def load(cls, path: str | Path) -> "NexusByteTokenizer":
        payload = json.loads(Path(path).read_text(encoding="utf-8"))
        if payload.get("format") != "nexus-byte-tokenizer-v1" or payload.get("vocab_size") != VOCAB_SIZE:
            raise ValueError("Unsupported or incompatible NEXUS tokenizer format")
        return cls()
