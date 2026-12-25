#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
فحصُ توازنِ الأقواس في مصادر Kotlin، بمسحٍ حرفًا حرفًا لا بتعابيرَ نمطيّة.

**لماذا لا يكفي التعبيرُ النمطيّ:** السلسلةُ "audio/*" فيها `*/`، فيظنّها
مُزيلُ التعليقات نهايةَ تعليق، فيلتهم ما بعدها ويُبلّغ عن اختلالٍ لا وجود له.
وهذا ما وقع فعلًا. فهنا مسحٌ يعرف الحالَ التي هو فيها: نصٌّ، أم سلسلة، أم
سلسلةٌ ثلاثية، أم تعليقُ سطر، أم تعليقٌ محصور.

وهذا بديلٌ ناقصٌ عن المترجم (لا Android SDK في الحاوية)، يمسك الخللَ الجليّ
في بنية الملفّ ولا يُغني عن البناء.

    python3 tools/kt_balance.py            # كلّ المصادر
    python3 tools/kt_balance.py <ملفّ> …
"""
from __future__ import annotations

import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app" / "src" / "main" / "java"
PAIRS = {"{": "}", "(": ")", "[": "]"}
CLOSE = {v: k for k, v in PAIRS.items()}


def check(path: Path) -> list[str]:
    s = path.read_text(encoding="utf-8")
    i, n = 0, len(s)
    line = 1
    stack: list[tuple[str, int]] = []
    errs: list[str] = []
    while i < n:
        ch = s[i]
        if ch == "\n":
            line += 1
            i += 1
        elif s.startswith('"""', i):
            j = s.find('"""', i + 3)
            j = n if j < 0 else j + 3
            line += s.count("\n", i, j)
            i = j
        elif ch == '"':
            i += 1
            while i < n and s[i] != '"':
                if s[i] == "\\":
                    i += 1
                elif s[i] == "\n":
                    break
                i += 1
            i += 1
        elif ch == "'":
            i += 1
            while i < n and s[i] != "'":
                i += 2 if s[i] == "\\" else 1
            i += 1
        elif s.startswith("//", i):
            j = s.find("\n", i)
            i = n if j < 0 else j
        elif s.startswith("/*", i):
            j = s.find("*/", i + 2)
            j = n if j < 0 else j + 2
            line += s.count("\n", i, j)
            i = j
        else:
            if ch in PAIRS:
                stack.append((ch, line))
            elif ch in CLOSE:
                if not stack:
                    errs.append(f"{path.name}:{line}: «{ch}» بلا فاتحٍ له")
                elif stack[-1][0] != CLOSE[ch]:
                    o, ol = stack[-1]
                    errs.append(f"{path.name}:{line}: «{ch}» يغلق «{o}» المفتوح في السطر {ol}")
                    stack.pop()
                else:
                    stack.pop()
            i += 1
    for o, ol in stack:
        errs.append(f"{path.name}:{ol}: «{o}» لم يُغلق")
    return errs


def main() -> int:
    files = [Path(a) for a in sys.argv[1:]] or sorted(SRC.rglob("*.kt"))
    errs: list[str] = []
    for f in files:
        errs += check(f)
    if errs:
        print("\n".join("❌ " + e for e in errs))
        return 1
    print(f"توازنُ الأقواس سليمٌ في {len(files)} ملفًّا. ✅")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
