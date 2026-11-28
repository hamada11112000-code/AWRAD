#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
يقارن «قبس مختار» بنقل «الصحيح المسند» ويطبع ما في الكبير وليس في قبس.

غرضه ألّا يفوتنا ذكر ولا صيغة ولا فضل. لا يكتب نصًّا، إنما يدلّ على المواضع.
التشغيل: python3 tools/gap_report.py  [--out content/qabas/GAPS.md]
"""
from __future__ import annotations
import argparse, glob, json, re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
H = "ً-ْٰۖ-ۭ"


def skel(s: str) -> str:
    s = re.sub(f"[{H}ـ]", "", s or "")
    s = re.sub("[آأإاٱ]", "ا", s)
    s = s.replace("ى", "ي").replace("ة", "ه")
    return re.sub(r"[^ء-ي]", "", s)


def probes(s: str, n: int = 24, step: int = 8) -> list[str]:
    """مقاطع من النصّ تُبحث كما هي داخل نصّ قبس كلّه، فلا تختلّ المحاذاة."""
    k = skel(s)
    if len(k) < n:
        return []
    return [k[i:i + n] for i in range(0, len(k) - n + 1, step)]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="content/qabas/GAPS.md")
    a = ap.parse_args()

    q = json.loads((ROOT / "content/qabas/raw.json").read_text(encoding="utf-8"))
    qtext = " ".join(e["matn"] for e in q["entries"])
    qkey = skel(qtext)

    missing, total = [], 0
    for f in sorted(glob.glob(str(ROOT / "content/raw/batch_*.json"))):
        d = json.loads(Path(f).read_text(encoding="utf-8"))
        for s in d["sections"]:
            for e in s.get("entries", []):
                body = e.get("zikr") or e.get("matn") or e.get("text") or ""
                if len(skel(body)) < 40:
                    continue
                total += 1
                pr = probes(body)
                if not pr:
                    continue
                hit = sum(1 for x in pr if x in qkey) / len(pr)
                if hit < 0.15:                       # لا يكاد يوجد منه شيء في قبس
                    missing.append({
                        "batch": Path(f).name, "bab": s["heading"],
                        "page": e.get("page"), "num": e.get("num"),
                        "text": re.sub(r"\s+", " ", body)[:160],
                    })

    by_bab: dict[str, list] = {}
    for m in missing:
        by_bab.setdefault(m["bab"], []).append(m)

    L = ["# ما في «الصحيح المسند» وليس في «قبس مختار»", "",
         "مولَّد بـ`tools/gap_report.py` بمقارنة آلية على الحروف المجرّدة.",
         "> ⚠ **قائمة مرشَّحين لا قائمة نواقص.** فيها إنذارات كاذبة محقَّقة:",
         "> حديث «اللهم ربنا لك الحمد ملء السماوات» عُدَّ ناقصًا وهو في قبس،",
         "> لأن سياق الرواية يختلف فلا تلتقطه المقارنة الحرفية. وكذلك يختلف",
         "> الرسم أحيانًا («السموات» و«السماوات»). **فيُراجَع كل موضع على**",
         "> **الكتابين قبل إضافته**، ولا يُنقل منه حرف إلا بعد مطابقته بالصورة.",
         "",
         "وفيها أيضًا مقدّمة المؤلف وكلامه («بين يدي الكتاب»، «تنبيه على مصادر",
         "الشرور») وليست أذكارًا، وقد اختصرها «قبس» عمدًا.", "",
         f"- مداخل الكبير المقارَنة: **{total}**",
         f"- لم يُعثر على نظير لها في قبس: **{len(missing)}**",
         f"- موزّعة على **{len(by_bab)}** بابًا", ""]
    for bab, items in sorted(by_bab.items(), key=lambda kv: -len(kv[1])):
        L.append(f"## {bab} ({len(items)})")
        L.append("")
        for m in items:
            num = f"#{m['num']} " if m.get("num") else ""
            L.append(f"- {num}ص{m['page']}: {m['text']}")
        L.append("")
    out = ROOT / a.out
    out.write_text("\n".join(L), encoding="utf-8")
    print(f"مداخل الكبير: {total} | بلا نظير في قبس: {len(missing)} في {len(by_bab)} بابًا")
    print(f"كُتب: {out.relative_to(ROOT)}")
    for bab, items in sorted(by_bab.items(), key=lambda kv: -len(kv[1]))[:12]:
        print(f"  {len(items):3}  {bab}")


if __name__ == "__main__":
    main()
