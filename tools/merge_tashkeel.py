#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
ينقل **الحركاتِ وحدها** من نصٍّ مشكولٍ خارجيّ إلى لفظٍ منقولٍ من الكتاب الكبير.

**لماذا:** «الصحيح المسند» غيرُ مشكول، وأبوابُ التعوّذ المنقولةُ منه
(`reviewed/kabir_*.json`) نُقلت مجرَّدةً. وقرّر صاحبُ المشروع أن يُؤخذ التشكيل
من موسوعة الدرر السنية الحديثية.

**والقاعدة:** يبقى **اللفظُ والترقيمُ** من الكتاب الكبير كما طُبع، ويُؤخذ من
المصدر الخارجيّ **الضبطُ وحده**. فالمقابلةُ بالكلمات على حروفها المجرَّدة:

  * اختلفت كلمةٌ واحدة (زيادةً أو نقصًا أو إبدالًا) ⇒ **تُرفض الدفعةُ كلُّها**
    ويُبيَّن موضعُ الخلاف. ومعناه أنّ المصدر ساق **روايةً أخرى**، فلا يُركَّب
    تشكيلُ روايةٍ على لفظ أخرى.
  * تطابقت الكلماتُ ⇒ تُنسخ حركاتُ كلِّ كلمةٍ على نظيرتها، **ويُحتفظ بترقيم
    الكتاب** (فواصلُه ونقاطُه لا فواصلُ المصدر).

التشغيل:

    python3 tools/merge_tashkeel.py دفعة.json [--dry]

و`دفعة.json` معجمٌ: `{"kabir_08": "النصُّ المشكول من المصدر", ...}`،
ومعه مفتاحٌ اختياريّ `"_source"` يُسجَّل في العلامات.
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REVIEWED = ROOT / "content" / "qabas" / "reviewed"
HARAKAT = "".join(chr(c) for c in list(range(0x64B, 0x660)) + [0x670, 0x6E1])
SPLIT = r"([\s،.!؟:؛«»()\[\]\-ـ]+)"


def strip_harakat(s: str) -> str:
    return re.sub(f"[{HARAKAT}ـ]", "", s)


def word_list(s: str) -> list[str]:
    return [w for w in re.split(SPLIT, strip_harakat(s)) if w and not re.fullmatch(SPLIT, w)]


def vocalized_words(s: str) -> list[str]:
    """كلماتُ النصّ المشكول بحركاتها، بترتيبها."""
    return [w for w in re.split(SPLIT, s) if w and not re.fullmatch(SPLIT, w)]


def merge(printed: str, source: str) -> tuple[str, str]:
    """يعيد (النصَّ المشكول بترقيم الكتاب، رسالةَ خطأٍ إن وُجدت)."""
    pw, sw = word_list(printed), vocalized_words(source)
    sb = [strip_harakat(w) for w in sw]
    if pw != sb:
        import difflib
        lines = []
        for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(a=pw, b=sb).get_opcodes():
            if tag == "equal":
                continue
            lines.append(f"      {tag}: الكتاب «{' '.join(pw[i1:i2]) or '—'}»"
                         f"  ⇄  المصدر «{' '.join(sw[j1:j2]) or '—'}»")
        return "", "اللفظُ يختلف، فالمصدرُ ساق روايةً أخرى:\n" + "\n".join(lines)

    # نعيد بناء النصّ بترقيم الكتاب، ونضع مكان كل كلمةٍ نظيرتَها المشكولة
    out, k = [], 0
    for tok in re.split(SPLIT, strip_harakat(printed)):
        if not tok:
            continue
        if re.fullmatch(SPLIT, tok):
            out.append(tok)
        else:
            out.append(sw[k])
            k += 1
    return "".join(out), ""


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("batch", help="ملفُّ JSON: {stem: النصّ المشكول}")
    ap.add_argument("--dry", action="store_true", help="افحص بلا كتابة")
    a = ap.parse_args()

    batch = json.loads(Path(a.batch).read_text(encoding="utf-8"))
    src_name = batch.pop("_source", "موسوعة الدرر السنية الحديثية")

    ok, bad = [], []
    for stem, source in batch.items():
        f = REVIEWED / f"{stem}.json"
        if not f.exists():
            bad.append((stem, "لا ملفَّ بهذا الاسم"))
            continue
        b = json.loads(f.read_text(encoding="utf-8"))
        e = next((x for x in b["entries"] if x["zikr"].strip()), None)
        if e is None:
            bad.append((stem, "لا لفظَ محكيًّا في هذا الباب"))
            continue
        voc, err = merge(e["zikr"], source)
        if err:
            bad.append((stem, err))
            continue
        if strip_harakat(voc) != e["zikr"]:
            bad.append((stem, "خللٌ داخليّ: المجرَّدُ لا يطابق بعد الدمج"))
            continue
        ok.append((f, b, e, voc))

    for stem, why in bad:
        print(f"❌ {stem}: {why}")
    for f, b, e, voc in ok:
        print(f"✅ {f.stem}: {voc}")
    if a.dry or not ok:
        if not ok:
            print("\nلم يُدخل شيء.")
        return 1 if bad else 0

    for f, b, e, voc in ok:
        e["zikrVocalized"] = voc
        e.setdefault("flags", []).append(
            f"**التشكيلُ من {src_name}، واللفظُ والترقيمُ من الكتاب الكبير.** "
            "الكتابُ غيرُ مشكول، فنُقلت الحركاتُ وحدها كلمةً كلمة بعد مطابقة "
            "اللفظين على حروفهما المجرَّدة، ويرفض `tools/merge_tashkeel.py` "
            "الدمجَ إن اختلفت كلمةٌ واحدة."
        )
        f.write_text(json.dumps(b, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"\nأُدخل تشكيلُ {len(ok)}، ورُفض {len(bad)}.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
