#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
يبني `app/src/main/assets/azkar.json` من المراجَع من «قبس مختار».

المدخلات:
  content/qabas/reviewed/bab_*.json     أبوابُ «قبس» المراجَعة بالصور
  content/qabas/reviewed/kabir_*.json   أبوابُ التعوّذ من «الصحيح المسند»
  content/qabas/quran.json            نصّ الآيات بالرسم العثماني المشكول

المخرجات: فئات التطبيق، وأولها جلستا «أذكار الصباح» و«أذكار المساء»
المبنيّتان من حقل `time`، ثم أبواب الكتاب كما هي.

حُرّاس لا يُتجاوزون:
  * حذف الحركات من `zikrVocalized` يجب أن يطابق `zikr` حرفًا بحرف.
  * كل `quran_ref` يجب أن يوجد في `quran.json`، ولا يُكتب حرف قرآن هنا.
  * المدخل الذي لا ذكر فيه ولا آية لا يدخل جلسةً، ويبقى في بابه.
  * `quran_portion` حدودُه مفاتيحُ بحثٍ على المصحف لا نصّ؛ فإن لم تُطابق رُفض البناء.
  * `notes` حواشي الكتاب نفسِه، تُعرض خلف التفاصيل. ولا تُكتب فيها حاشيةٌ من عندنا.
  * `quran_role` = "evidence": آيةٌ استدلّ بها الكتاب، تُعرض نوعَ "quote" بلا عدّاد
    ولا تدخل جلسةً. و"recited": آيةٌ أمر الكتاب بقراءتها، فتُعرض ذكرًا يُتلى.

التشغيل:  python3 tools/build_qabas.py  [--check]
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REVIEWED = ROOT / "content" / "qabas" / "reviewed"
QURAN = ROOT / "content" / "qabas" / "quran.json"
OUT = ROOT / "app" / "src" / "main" / "assets" / "azkar.json"

import lafz_jalala

HARAKAT = "ً-ْٰۖ-ۭ"
BOOK = {"title": "قبس مختار من صحيح الأذكار", "author": "مصطفى بن العدوي"}

# أي باب يظهر على بطاقات الصفحة الرئيسية
FEATURED = {
    "أذكار الصباح والمساء": "morning_evening",
    "أذكار النوم قراءة المعوذات والنفث بها": "sleep",
    "الذكر بعد الصلاة": "after_prayer",
}


# محارفُ لا تُعرض: الدائرة المنقَّطة التي تُستعمل لإظهار حركةٍ وحدها (طُبعت في
# ص١٧٣ أثرًا من الخطّ)، وعلامات الاتجاه، ومسافاتٌ خفيّة. تُمسك هنا لا على الهاتف.
FORBIDDEN = {
    "\u25cc": "دائرة منقَّطة (U+25CC)",
    "\u200e": "علامة اتجاه (U+200E)",
    "\u200f": "علامة اتجاه (U+200F)",
    "\u00a0": "مسافة غير فاصلة (U+00A0)",
    "\ufffd": "محرف بديل (U+FFFD)",
}


def check_forbidden(text: str, where: str, errs: list[str]) -> None:
    for ch, name in FORBIDDEN.items():
        if ch in text:
            errs.append(f"{where}: {name} في نصٍّ معروض — لا يُعرض، فأزِله من ملفّ المراجعة")


def strip_harakat(s: str) -> str:
    """يجرّد التشكيل ويُبقي شدّةَ لفظ الجلالة (قرارُ «اللّه» بالشدّة)."""
    return lafz_jalala.fix(re.sub(f"[{HARAKAT}ـ]", "", s))


def load_quran() -> dict[int, dict[int, str]]:
    q = json.loads(QURAN.read_text(encoding="utf-8"))
    out: dict[int, dict[int, str]] = {}
    for key, v in q.items():
        if key.startswith("_"):
            continue
        # قد تُنقل من السورة الواحدة مواضع متفرّقة (البقرة: الكرسي والخواتم)،
        # فتُدمج ولا يُستبدل ما سبق
        out.setdefault(v["surah"], {}).update(
            {a["ayah"]: a["text"] for a in v["ayat"]})
    return out


def quran_names() -> dict[int, str]:
    q = json.loads(QURAN.read_text(encoding="utf-8"))
    return {v["surah"]: v["name"] for k, v in q.items() if not k.startswith("_")}


# محارفُ الضبط والرسم العثماني، تُطرح عند مطابقة حدود الجزء المسوق
_MARKS = "".join(chr(x) for x in (
    list(range(0x64B, 0x660)) + [0x670, 0x657, 0x65E, 0x6D6, 0x6D7, 0x6D8, 0x6D9,
    0x6DA, 0x6DB, 0x6DC, 0x6DF, 0x6E0, 0x6E1, 0x6E2, 0x6E5, 0x6E6, 0x6E7, 0x6E8,
    0x6EA, 0x6EB, 0x6EC, 0x6ED, 0x6DD]))


def _bare_word(w: str) -> str:
    w = "".join(ch for ch in w if ch not in _MARKS)
    for a, b in (("ٱ", "ا"), ("أ", "ا"), ("إ", "ا"), ("آ", "ا"), ("ٓ", "")):
        w = w.replace(a, b)
    return w


def cut_portion(text: str, bound: dict, ref: str, errs: list[str]) -> str:
    """
    يقتصر على ما ساقه الكتاب من الآية، بحدودٍ سجّلها المراجع من الصورة.

    والحدودُ **مفاتيحُ بحثٍ لا نصّ**: تُطابَق على كلمات المصحف مجرَّدةً، ويُقتطع
    النصُّ المشكولُ نفسه بين الموضعين. فلا يدخل المخرجَ حرفٌ إلا من المصحف،
    وإن لم تُطابق الحدودُ رُفض البناء ولم يُعرض نصٌّ ناقصٌ بالصمت.
    """
    words = text.split()
    bare = [_bare_word(w) for w in words]
    start, end = _bare_word(bound["from"]), _bare_word(bound["to"])
    if bare.count(start) != 1 or bare.count(end) != 1:
        errs.append(
            f"حدُّ الجزء المسوق من {ref} غير فريد في المصحف: "
            f"«{bound['from']}» ({bare.count(start)} مرّة) و«{bound['to']}» ({bare.count(end)} مرّة)"
        )
        return ""
    i, j = bare.index(start), bare.index(end)
    if i > j:
        errs.append(f"حدُّ الجزء المسوق من {ref} مقلوب: «{bound['from']}» بعد «{bound['to']}»")
        return ""
    return " ".join(words[i:j + 1])


def render_refs(refs: list[str], ayat, names, errs: list[str],
                portions: dict | None = None) -> tuple[str, str]:
    """نصّ الآيات كما في المصحف، ولا يُكتب منه حرف هنا."""
    portions = portions or {}
    parts, labels = [], []
    for r in refs:
        s, _, rng = r.partition(":")
        lo, _, hi = rng.partition("-")
        s, lo, hi = int(s), int(lo), int(hi or lo)
        got = []
        for a in range(lo, hi + 1):
            if a not in ayat.get(s, {}):
                errs.append(f"آية غير موجودة في quran.json: {s}:{a}")
                return "", ""
            got.append(ayat[s][a])
        body = " ".join(got)
        bound = portions.get(r)
        if bound:
            body = cut_portion(body, bound, r, errs)
            if not body:
                return "", ""
            # الكتاب نفسه يبدأ بثلاث نقطٍ حيث أسقط صدر الآية
            if bound.get("lead"):
                body = "… " + body
        parts.append("﴿" + body + "﴾")
        if lo == 1 and hi == len(ayat[s]):
            labels.append(names[s])
        else:
            span = ar_digits(lo) if lo == hi else f"{ar_digits(lo)}-{ar_digits(hi)}"
            labels.append(f"{names[s]} {span}")
    return "\n".join(parts), "، ".join(labels)


def ar_digits(n: int) -> str:
    return str(n).translate(str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩"))


QABAS = "قبس مختار من صحيح الأذكار"


def source_line(page: int, book: str = QABAS) -> str:
    return f"{book}، ص{ar_digits(page)}"


def grade_line(e: dict) -> str:
    syms = "، ".join(e.get("symbols", []))
    return f"{e.get('grade','')} [{syms}]" if syms else e.get("grade", "")


def make_item(e: dict, iid: str, ayat, names, errs,
              evening: bool = False, in_session: bool = False,
              book: str = QABAS) -> dict | None:
    voc, plain = e["zikrVocalized"], e["zikr"]
    for field in ("zikr", "zikrVocalized", "fadl", "heading", "grade"):
        check_forbidden(e.get(field) or "", f"المدخل {e['n']} ({field})", errs)
    if strip_harakat(voc) != plain:
        errs.append(f"المدخل {e['n']}: التشكيل لا يطابق المجرّد حرفًا بحرف")
        return None
    if evening and e.get("variants", {}).get("evening"):
        v = e["variants"]["evening"]
        if strip_harakat(v["zikrVocalized"]) != v["zikr"]:
            errs.append(f"المدخل {e['n']}: صيغة المساء لا يطابق تشكيلها مجرّدها")
            return None
        voc = v["zikrVocalized"]

    text, ref, named = "", "", ""
    if e.get("quran_ref"):
        text, ref = render_refs(e["quran_ref"], ayat, names, errs,
                                e.get("quran_portion"))
        # المتلوّ هو الآيات نفسها؛ ولفظ الحديث الذي سمّاها يصير عنوانًا لها
        if text:
            named, voc = voc, ""

    body = voc or text
    if not body:
        # لا ذكر محكيّ ولا آية: يسقط من الجلسة، ويبقى في بابه بفضله
        if in_session:
            return None
        body = e.get("fadl") or ""
        if not body:
            return None
        page = e.get("page_small") or e.get("page_kabir") or 0
        return {
            "id": iid, "type": "text", "num": e.get("_display_num", e["n"]),
            "page": page, "subheading": e.get("heading", ""),
            "zikr": "", "text": body, "count": 0, "fadl": "",
            "grade": grade_line(e), "source": source_line(page, book),
            "notes": [n for n in (e.get("notes") or []) if isinstance(n, str) and n.strip()],
            "ref": "",
        }
    # آيةٌ ساقها الكتاب استدلالًا لا أمرًا بقراءتها: تُعرض مُعزاةً، ولا تُعدّ،
    # ولا تدخل جلسةً — لئلّا توضع في موضع «قل هذا».
    is_quote = bool(text) and not voc and e.get("quran_role") == "evidence"
    if is_quote and in_session:
        return None
    return {
        "id": iid,
        "type": "quote" if is_quote else ("ayah" if (text and not voc) else "hadith"),
        "num": e.get("_display_num", e["n"]),
        "page": e.get("page_small") or e.get("page_kabir") or 0,
        "subheading": e.get("heading", "") or named,
        "zikr": body,
        "count": 0 if is_quote else (e.get("count") or 0),
        "fadl": e.get("fadl") or "",
        "grade": grade_line(e),
        "source": source_line(e.get("page_small") or e.get("page_kabir") or 0, book),
        # حواشي الكتاب: تُعرض خلف «إظهار المصدر والتخريج»، ولا تدخل نصَّ الذكر
        "notes": [n for n in (e.get("notes") or []) if isinstance(n, str) and n.strip()],
        "ref": ref,
    }


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="تحقّق بلا كتابة")
    a = ap.parse_args()

    ayat, names, errs = load_quran(), quran_names(), []
    # أبوابُ «قبس» أوّلًا بترتيب صفحاتها، ثم أبوابُ التعوّذ المنقولةُ من
    # «الصحيح المسند» بترتيب صفحاتها — فيبقى ترتيبُ قبسٍ كما هو، ويأتي المزيد بعده.
    babs = []
    for f in sorted(REVIEWED.glob("bab_*.json")):
        babs.append((f.stem, json.loads(f.read_text(encoding="utf-8"))))
    if not babs:
        sys.exit("لا أبواب مراجَعة في content/qabas/reviewed.")
    kabir = []
    for f in sorted(REVIEWED.glob("kabir_*.json")):
        kabir.append((f.stem, json.loads(f.read_text(encoding="utf-8"))))

    def first_page(b: dict) -> int:
        return (b.get("pages_small") or b.get("pages_kabir") or [0])[0]

    # ترقيمٌ عامّ بترتيب الصفحات: حقل n في ملفات المراجعة محلّيٌّ لكل باب
    # ويتصادم بين بابين إذا وجد مراجعٌ مدخلًا زائدًا، فلا يصلح للعرض.
    babs.sort(key=lambda sb: (first_page(sb[1]), sb[0]))
    kabir.sort(key=lambda sb: (first_page(sb[1]), sb[0]))
    babs += kabir
    seq = 0
    for _stem, b in babs:
        for e in b["entries"]:
            seq += 1
            e["_display_num"] = seq

    cats, morning, evening = [], [], []
    for stem, b in babs:
        book = b.get("source_book") or QABAS
        items = []
        for i, e in enumerate(b["entries"], 1):
            it = make_item(e, f"{stem}-{i}", ayat, names, errs, book=book)
            if it:
                items.append(it)
            # مدخلٌ في باب «أذكار الصباح والمساء» لم يُنصَّ على وقته: عنوانُ بابه
            # نفسُه نصُّ الكتاب في وقته، فلا يسقط من الجلستين. وكان يسقط قبلًا.
            t = e.get("time")
            if t in (None, "", "unspecified") and b["bab"] == "أذكار الصباح والمساء":
                errs.append(
                    f"المدخل {e['n']} في «{b['bab']}» بلا وقتٍ منصوص: "
                    "عالِجه في ملفّ المراجعة بـtime=both أو morning أو evening، "
                    "ولا يُترك unspecified فيسقط من الجلستين"
                )
            if t in ("morning", "both"):
                m = make_item(e, f"m-{e['n']}", ayat, names, errs, in_session=True, book=book)
                if m:
                    morning.append(m)
            if t in ("evening", "both"):
                v = make_item(e, f"e-{e['n']}", ayat, names, errs,
                              evening=True, in_session=True, book=book)
                if v:
                    evening.append(v)
        cats.append({
            "id": stem.replace("bab_", "c").replace("kabir_", "k"),
            "title": b["bab"],
            "bookTitle": b["bab"],
            "page": first_page(b),
            "featured": FEATURED.get(b["bab"]),
            "items": items,
        })

    sessions = []
    if morning:
        sessions.append({"id": "morning", "title": "أذكار الصباح", "bookTitle": "",
                         "page": 0, "featured": "morning", "items": morning})
    if evening:
        sessions.append({"id": "evening", "title": "أذكار المساء", "bookTitle": "",
                         "page": 0, "featured": "evening", "items": evening})

    lib = {"version": 2, "book": BOOK, "categories": sessions + cats}

    print(f"أبواب: {len(cats)}   أذكار الصباح: {len(morning)}   المساء: {len(evening)}")
    print(f"مداخل جملةً: {sum(len(c['items']) for c in cats)}")
    if errs:
        print("\nأخطاء:")
        for e in errs:
            print("  -", e)
        sys.exit("لم يُكتب شيء.")
    if a.check:
        print("التحقّق سليم، ولم يُكتب شيء (--check).")
        return
    OUT.write_text(json.dumps(lib, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"\nكُتب: {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
