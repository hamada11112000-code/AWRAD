#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
ورقةُ تشكيلٍ للمدقّق الشرعيّ، وأداةُ إدخالِ ما يُشكّله.

**لماذا:** «الصحيح المسند» غيرُ مشكول، وأبوابُ التعوّذ المنقولةُ منه
(`reviewed/kabir_*.json`) نُقلت مجرَّدةً كما طُبعت. ولا يُشكّلها أحدٌ منّا:
التشكيلُ يُنقل من مصدرٍ مشكول أو يضعه مدقّقٌ شرعيّ، ولا يُخترع.
فقرّر صاحبُ المشروع أن يشكّلها المدقّق (الوجه «ج»).

    python3 tools/kabir_tashkeel.py            # يكتب ورقة التشكيل للمدقّق
    python3 tools/kabir_tashkeel.py --apply    # يُدخل ما شكّله، بعد التحقّق

**الحارس:** كلُّ نصٍّ مشكولٍ يُدخَل يجب أن يطابق مجرَّدُه النصَّ المطبوع
**حرفًا بحرف**. فإن زاد حرفٌ أو نقص رُفض الإدخالُ كلُّه وبُيِّن موضعُ الخلاف.
فلا يدخل التطبيقَ لفظٌ غُيِّر في أثناء التشكيل.
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REVIEWED = ROOT / "content" / "qabas" / "reviewed"
SHEET = ROOT / "content" / "qabas" / "KABIR_TASHKEEL.md"

HARAKAT = "".join(chr(c) for c in list(range(0x64B, 0x660)) + [0x670, 0x6E1])
MARK = "<<شكِّل هنا>>"


def strip_harakat(s: str) -> str:
    return re.sub(f"[{HARAKAT}ـ]", "", s)


def entries() -> list[tuple[Path, dict, dict]]:
    out = []
    for f in sorted(REVIEWED.glob("kabir_*.json")):
        b = json.loads(f.read_text(encoding="utf-8"))
        for e in b["entries"]:
            if e["zikr"].strip():
                out.append((f, b, e))
    return out


def write_sheet() -> None:
    L = [
        "# ورقةُ تشكيلٍ — أبوابُ التعوّذ من «الصحيح المسند»",
        "",
        "**إلى المدقّق الشرعيّ.**",
        "",
        "هذه اثنا عشرَ دعاءً نُقلت **من صور «الصحيح المسند»** (ص١٢٥–١٣٩) حرفًا",
        "حرفًا. والكتابُ **غيرُ مشكول**، ولم نشكّلها نحن لأنّ قاعدةَ المشروع تمنع",
        "اختراعَ التشكيل. فالمطلوبُ منك **تشكيلُها**.",
        "",
        "## كيف تملأ الورقة",
        "",
        f"تحت كلّ دعاءٍ سطرٌ فيه `{MARK}`. **احذف العلامةَ واكتب مكانها الدعاءَ**",
        "**مشكولًا**، في سطرٍ واحد.",
        "",
        "> ⚠ **لا تُغيّر حرفًا.** الحارسُ الآليّ يجرّد ما تكتبه من الحركات ثمّ",
        "> يطابقه بالمطبوع حرفًا بحرف، **ويرفض الإدخال كلَّه** إن اختلف حرفٌ",
        "> واحد. فإن رأيتَ أنّ المطبوع فيه خطأ **فاكتبه كما هو وبيِّن الخطأ**",
        "> في رسالةٍ على حدة، ولا تصحّحه هنا.",
        "",
        "> وصفحةُ كلّ دعاءٍ مذكورةٌ، وصورتُها تُولَّد بـ",
        "> `pdftoppm -r 300 -gray -png -f <ص> -l <ص> azkar.pdf out`",
        "",
        "---",
        "",
    ]
    for i, (f, b, e) in enumerate(entries(), 1):
        page = e.get("page_kabir") or b["pages_kabir"][0]
        L += [
            f"## {i}. {b['bab']}",
            "",
            f"- الملفّ: `{f.name}` · المدخل {e['n']} · **ص{page}** من الكبير",
            f"- الحكم في الكتاب: {e.get('grade') or '—'}",
            "",
            "**المطبوع (مجرَّدًا):**",
            "",
            f"> {e['zikr'].strip()}",
            "",
            "**المشكول:**",
            "",
            f"> {MARK}",
            "",
            "---",
            "",
        ]
    SHEET.write_text("\n".join(L), encoding="utf-8")
    print(f"كُتبت: {SHEET.relative_to(ROOT)}  ({len(entries())} دعاءً)")


def apply_sheet() -> int:
    if not SHEET.exists():
        print("لا ورقةَ تشكيل. شغّل الأداة بلا --apply أوّلًا.")
        return 1
    text = SHEET.read_text(encoding="utf-8")
    # كلُّ «المشكول:» يتبعه اقتباسٌ فيه السطر المكتوب
    filled = re.findall(r"\*\*المشكول:\*\*\s*\n\s*\n>\s*(.+)", text)
    rows = entries()
    if len(filled) != len(rows):
        print(f"عدد المواضع في الورقة {len(filled)} ولا يطابق {len(rows)} — لم يُدخل شيء.")
        return 1

    errs, ready = [], []
    for (f, b, e), voc in zip(rows, filled):
        voc = voc.strip()
        if MARK in voc:
            continue                                   # لم يُشكَّل بعد
        bare, want = strip_harakat(voc), e["zikr"].strip()
        if bare != want:
            i = next((k for k in range(min(len(bare), len(want))) if bare[k] != want[k]),
                     min(len(bare), len(want)))
            errs.append(
                f"{f.name} المدخل {e['n']}: المجرَّدُ لا يطابق المطبوع عند الحرف {i}\n"
                f"   المطبوع : …{want[max(0, i - 25):i + 25]}…\n"
                f"   المكتوب : …{bare[max(0, i - 25):i + 25]}…"
            )
            continue
        if not re.search(f"[{HARAKAT}]", voc):
            errs.append(f"{f.name} المدخل {e['n']}: لا حركةَ فيه — أهو مشكول؟")
            continue
        ready.append((f, b, e, voc))

    if errs:
        print("لم يُدخل شيء. المشاكل:\n" + "\n".join("❌ " + x for x in errs))
        return 1
    if not ready:
        print("لم يُشكَّل شيءٌ بعد في الورقة.")
        return 0

    for f, b, e, voc in ready:
        e["zikrVocalized"] = voc
        e.setdefault("flags", []).append(
            "**شُكِّل بيد المدقّق الشرعيّ** (قرار صاحب المشروع، الوجه «ج»): الكتابُ "
            "الكبير غيرُ مشكول، والمطبوعُ منقولٌ مجرَّدًا في `zikr`. وقد تُحقِّق آليًّا "
            "أنّ تجريدَ هذا التشكيل يطابق المطبوعَ حرفًا بحرف."
        )
        f.write_text(json.dumps(b, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"أُدخل تشكيلُ {len(ready)} دعاءً، وكلُّها طابق مجرَّدُها المطبوع. ✅")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--apply", action="store_true", help="أدخِل ما شكّله المدقّق")
    a = ap.parse_args()
    if a.apply:
        return apply_sheet()
    write_sheet()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
