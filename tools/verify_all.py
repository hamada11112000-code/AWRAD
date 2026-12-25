#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
فحصٌ شاملٌ لكلّ ما يدخل التطبيق — يُشغَّل قبل كلّ نشر.

التطبيقُ وقفٌ يُرفع للعامة والمطلوب صفرُ أخطاء، وهذه الفحوصُ هي ما يُمكن أن
يُفحص آليًّا. وما لا يُفحص آليًّا (الترجيحُ والحكمُ الشرعيّ) في `REVIEWER.md`.

    python3 tools/verify_all.py          # يرجع ١ إن سقط فحص
"""
from __future__ import annotations

import json
import re
import sys
import unicodedata
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REVIEWED = ROOT / "content" / "qabas" / "reviewed"
QURAN = ROOT / "content" / "qabas" / "quran.json"
BUILT = ROOT / "app" / "src" / "main" / "assets" / "azkar.json"

import lafz_jalala

HARAKAT = "".join(chr(c) for c in list(range(0x64B, 0x660)) + [0x670, 0x6E1])
FORBIDDEN = {
    "\u25cc": "دائرة منقَّطة",
    "\u200e": "علامة اتجاه",
    "\u200f": "علامة اتجاه",
    "\u00a0": "مسافة غير فاصلة",
    "\ufffd": "محرف بديل",
    "\u202a": "تضمين اتجاه",
    "\u202b": "تضمين اتجاه",
    "\u202c": "إنهاء تضمين",
}
SHOWN = ("zikr", "zikrVocalized", "fadl", "heading", "grade", "bab", "text", "subheading")


def strip_harakat(s: str) -> str:
    """يجرّد التشكيل ويُبقي شدّةَ لفظ الجلالة (قرارُ «اللّه» بالشدّة)."""
    return lafz_jalala.fix(re.sub(f"[{HARAKAT}ـ]", "", s or ""))


def fail(errs: list[str], msg: str) -> None:
    errs.append(msg)


def check_reviewed(errs: list[str], warns: list[str]) -> dict:
    files = sorted(REVIEWED.glob("bab_*.json")) + sorted(REVIEWED.glob("kabir_*.json"))
    if not files:
        fail(errs, "لا ملفّات مراجعة")
        return {}
    ref_keys: set[str] | None = None
    seen_pages: dict[str, list] = {}
    stats = Counter()
    for f in files:
        try:
            b = json.loads(f.read_text(encoding="utf-8"))
        except Exception as e:
            fail(errs, f"{f.name}: JSON غير صالح — {e}")
            continue
        pages = b.get("pages_small") or b.get("pages_kabir")
        if not pages:
            fail(errs, f"{f.name}: لا صفحات")
        if not b.get("bab"):
            fail(errs, f"{f.name}: لا عنوان باب")
        book = b.get("source_book")
        if f.name.startswith("kabir_") and not book:
            fail(errs, f"{f.name}: من الكبير وبلا source_book")
        if f.name.startswith("bab_") and book:
            fail(errs, f"{f.name}: من قبس وفيه source_book")
        for e in b.get("entries", []):
            stats["entries"] += 1
            tag = f"{f.name}#{e.get('n')}"
            if ref_keys is None:
                ref_keys = set(e)
            extra = set(e) - ref_keys - {"quran_ref", "quran_role", "quran_portion",
                                         "page_kabir", "page_small", "time", "variants",
                                         "notes"}
            missing = ref_keys - set(e) - {"quran_ref", "quran_role", "quran_portion",
                                           "page_kabir", "page_small", "time", "variants",
                                           "notes"}
            if extra:
                warns.append(f"{tag}: مفاتيح زائدة {sorted(extra)}")
            if missing:
                fail(errs, f"{tag}: مفاتيح ناقصة {sorted(missing)}")
            # نوعُ كلّ حقلٍ: اختلالُ الحقول يُسقط المدخلَ بالصمت، وقد وقع فعلًا
            for key, typ in (("heading", str), ("zikr", str), ("zikrVocalized", str),
                             ("fadl", str), ("grade", str), ("symbols", list),
                             ("corrections", list), ("flags", list)):
                v = e.get(key)
                if v is not None and not isinstance(v, typ):
                    fail(errs, f"{tag}: الحقل «{key}» نوعُه {type(v).__name__} لا {typ.__name__}")
            voc, plain = e.get("zikrVocalized", ""), e.get("zikr", "")
            if not isinstance(voc, str) or not isinstance(plain, str):
                continue
            if strip_harakat(voc) != plain:
                fail(errs, f"{tag}: تجريدُ التشكيل لا يطابق المجرَّد")
            for field in SHOWN:
                val = e.get(field) or ""
                if not isinstance(val, str):
                    continue          # «notes» وأمثالها قوائمُ لا نصوص
                for ch, name in FORBIDDEN.items():
                    if ch in val:
                        fail(errs, f"{tag} ({field}): {name}")
                if re.search(r"[0-9]", val) and field in ("zikr", "zikrVocalized"):
                    fail(errs, f"{tag} ({field}): رقمٌ لاتينيّ في نصّ ذكر")
                # نصُّ المصحف ليس على صورة NFC، وتطبيعُه يغيّر الرسم — فيُستثنى
                if "﴿" not in val and val != unicodedata.normalize("NFC", val):
                    warns.append(f"{tag} ({field}): ليس على صورة NFC")
            if voc.strip():
                stats["with_zikr"] += 1
                if f.name.startswith("kabir_") and not re.search(f"[{HARAKAT}]", voc):
                    stats["kabir_unvocalized"] += 1
            # مدخلٌ بلا ذكرٍ ولا فضلٍ ولا آية **يسقط من التطبيق بالصمت**، فيضيع
            # ما في الكتاب في موضعه ولا يُنبَّه عليه. وقد وقع في ثلاثة مواضع.
            if not voc.strip() and not (e.get("fadl") or "").strip() \
                    and not e.get("quran_ref"):
                fail(errs, f"{tag}: لا ذكرَ ولا فضلَ ولا آية — يسقط من التطبيق بالصمت")
            if e.get("corrections") and f.name.startswith("kabir_"):
                fail(errs, f"{tag}: تصحيحٌ في نقلٍ من الكبير، ولا سوابقَ لنا فيه")
        key = "small" if b.get("pages_small") else "kabir"
        seen_pages.setdefault(key, []).extend(range(min(pages), max(pages) + 1))
    # تغطيةُ قبس متّصلة
    small = sorted(set(seen_pages.get("small", [])))
    if small:
        holes = [p for p in range(min(small), max(small) + 1) if p not in small]
        if holes:
            fail(errs, f"ثغراتٌ في صفحات قبس: {holes[:20]}")
        stats["qabas_from"], stats["qabas_to"] = min(small), max(small)
    stats["files"] = len(files)
    return stats


def check_quran(errs: list[str]) -> set[str]:
    q = json.loads(QURAN.read_text(encoding="utf-8"))
    have: dict[int, set[int]] = {}
    for k, v in q.items():
        if k.startswith("_"):
            continue
        have.setdefault(v["surah"], set()).update(a["ayah"] for a in v["ayat"])
    used = set()
    for f in sorted(REVIEWED.glob("*.json")):
        for e in json.loads(f.read_text(encoding="utf-8")).get("entries", []):
            for r in e.get("quran_ref") or []:
                used.add(r)
                s, _, rng = r.partition(":")
                lo, _, hi = rng.partition("-")
                for a in range(int(lo), int(hi or lo) + 1):
                    if a not in have.get(int(s), set()):
                        fail(errs, f"{f.name}#{e.get('n')}: الآية {s}:{a} ليست في quran.json")
    return used


def check_built(errs: list[str], warns: list[str]) -> dict:
    if not BUILT.exists():
        fail(errs, "لم يُبنَ assets/azkar.json")
        return {}
    a = json.loads(BUILT.read_text(encoding="utf-8"))
    cats = a.get("categories", [])
    stats = Counter(categories=len(cats))
    for c in cats:
        nums = [i["num"] for i in c["items"] if "num" in i]
        dup = [n for n, k in Counter(nums).items() if k > 1]
        if dup:
            fail(errs, f"«{c['title']}»: أرقامٌ مكرَّرة {dup}")
        for i in c["items"]:
            stats["items"] += 1
            if not (i.get("zikr") or i.get("text")):
                fail(errs, f"«{c['title']}» #{i.get('num')}: مدخلٌ بلا نصّ")
            if not i.get("source"):
                fail(errs, f"«{c['title']}» #{i.get('num')}: بلا سطر مصدر")
            for ch, name in FORBIDDEN.items():
                if ch in (i.get("zikr") or "") + (i.get("text") or ""):
                    fail(errs, f"«{c['title']}» #{i.get('num')}: {name} في المخرج")
            if i.get("type") == "quote" and i.get("count", 0) != 0:
                fail(errs, f"«{c['title']}» #{i.get('num')}: آيةُ استدلالٍ بعدّاد")
    for sid in ("morning", "evening"):
        s = next((c for c in cats if c.get("id") == sid), None)
        if s is None:
            fail(errs, f"الجلسة «{sid}» غير موجودة في المخرج")
        elif not s["items"]:
            fail(errs, f"الجلسة «{sid}» فارغة")
        else:
            stats[sid] = len(s["items"])
    return stats


def check_lafz_jalala(errs: list[str]) -> int:
    """اسمُ الجلالة «اللّه» بالشدّة في كلّ ما يُعرض — قرارُ صاحب المشروع.

    والشدّةُ رسمٌ لا حركة، فتثبت في المجرَّد كما تثبت في المشكول. ونصُّ
    المصحف مستثنًى: `lafz_jalala.fix` لا يمسّه، فما خالف فيه لا يُبلَّغ.
    """
    if not BUILT.exists():
        return 0
    a = json.loads(BUILT.read_text(encoding="utf-8"))
    n = 0
    for c in a.get("categories", []):
        for i in c["items"]:
            vals = [i.get(k) for k in ("zikr", "text", "fadl", "heading", "source")]
            vals += list(i.get("notes") or [])
            for v in vals:
                if isinstance(v, str) and v and lafz_jalala.fix(v) != v:
                    fail(errs, f"«{c['title']}» #{i.get('num')}: "
                               f"اسمُ الجلالة بلا شدّة — «اللّه» لا «الله»")
                    n += 1
    return n


def main() -> int:
    errs: list[str] = []
    warns: list[str] = []
    r = check_reviewed(errs, warns)
    check_quran(errs)
    b = check_built(errs, warns)
    check_lafz_jalala(errs)

    print("— المراجعة —")
    print(f"  ملفّات: {r.get('files', 0)} · مداخل: {r.get('entries', 0)} · "
          f"فيها لفظ: {r.get('with_zikr', 0)}")
    if r.get("qabas_from"):
        print(f"  صفحات قبس: {r['qabas_from']}–{r['qabas_to']} بلا ثغرة")
    if r.get("kabir_unvocalized"):
        print(f"  ⚠ من الكبير بلا تشكيل: {r['kabir_unvocalized']} (مقصودٌ حتى يُوجد لفظُها المشكول)")
    print("— المخرج —")
    print(f"  أبواب: {b.get('categories', 0)} · مداخل: {b.get('items', 0)} · "
          f"صباح: {b.get('morning', 0)} · مساء: {b.get('evening', 0)}")

    if warns:
        print("\nملاحظات:")
        for w in warns[:20]:
            print("  ·", w)
        if len(warns) > 20:
            print(f"  · (و{len(warns) - 20} غيرها)")
    if errs:
        print("\nأخطاء:")
        for e in errs:
            print("  ❌", e)
        return 1
    print("\nكلُّ الفحوص سليمة. ✅")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
