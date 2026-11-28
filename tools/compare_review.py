#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يقارن مراجعتين للباب نفسه، ليُحكم على جودة المراجع بالأرقام لا بالانطباع."""
from __future__ import annotations
import argparse, json, re, sys
from pathlib import Path

H = "ً-ْٰۖ-ۭ"
bare = lambda s: re.sub(f"[{H}ـ]", "", s or "")


def load(p):
    d = json.loads(Path(p).read_text(encoding="utf-8"))
    return d, {e["n"]: e for e in d["entries"]}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("ref"); ap.add_argument("trial")
    a = ap.parse_args()
    (dr, R), (dt, T) = load(a.ref), load(a.trial)

    print(f"المرجع : {dr['bab']} {dr['pages_small']} — {len(R)} مدخلًا")
    print(f"التجربة: {dt['bab']} {dt['pages_small']} — {len(T)} مدخلًا")
    hard = []
    if dr["pages_small"] != dt["pages_small"]:
        hard.append(f"صفحات الباب تختلف: {dr['pages_small']} ≠ {dt['pages_small']}")
    if set(R) != set(T):
        hard.append(f"أرقام المداخل تختلف: {sorted(set(R)^set(T))}")

    same_z = same_v = 0
    for n in sorted(set(R) & set(T)):
        r, t = R[n], T[n]
        # ١) الحروف: الفيصل
        if r["zikr"] == t["zikr"]:
            same_z += 1
        else:
            hard.append(f"#{n} الحروف تختلف")
            rb, tb = r["zikr"], t["zikr"]
            for i, (x, y) in enumerate(zip(rb, tb)):
                if x != y:
                    hard.append(f"      عند {i}: المرجع «…{rb[max(0,i-18):i+8]}…»")
                    hard.append(f"              التجربة «…{tb[max(0,i-18):i+8]}…»")
                    break
            else:
                hard.append(f"      الطول: {len(rb)} مقابل {len(tb)}")
        # ٢) التشكيل
        if r["zikrVocalized"] == t["zikrVocalized"]:
            same_v += 1
        elif bare(r["zikrVocalized"]) == bare(t["zikrVocalized"]):
            hard.append(f"#{n} الحروف واحدة والتشكيل يختلف")
        # ٣) حقول قاطعة
        for k in ("grade", "symbols", "count", "page_small", "heading"):
            if r.get(k) != t.get(k):
                hard.append(f"#{n} {k}: المرجع {r.get(k)!r} ≠ التجربة {t.get(k)!r}")
        # ٤) حارس التشكيل
        if bare(t["zikrVocalized"]) != t["zikr"]:
            hard.append(f"#{n} التجربة: التشكيل لا يطابق المجرّد (يرفضه الباني)")

    both = len(set(R) & set(T))
    print(f"\nتطابق الحروف: {same_z}/{both}   تطابق التشكيل: {same_v}/{both}")
    cr = sum(len(e["corrections"]) for e in R.values())
    ct = sum(len(e["corrections"]) for e in T.values())
    fr = sum(len(e["flags"]) for e in R.values())
    ft = sum(len(e["flags"]) for e in T.values())
    print(f"تصحيحات: مرجع {cr} / تجربة {ct}     أعلام: مرجع {fr} / تجربة {ft}")

    print("\n" + ("الفروق الجوهرية:" if hard else "لا فروق جوهرية ✅"))
    for h in hard:
        print("  -", h)
    sys.exit(1 if hard else 0)


if __name__ == "__main__":
    main()
