#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
يتحقّق أنّ كلّ خطٍّ يُعرض به نصُّ الذكر يرسم **كلّ محرفٍ** في المحتوى.

لماذا: «ريدكس برو» خطٌّ جميلٌ للواجهة، ولا يرسم ﷺ (U+FDFA) ولا علاماتَ الرسم
العثماني (U+06E1 وU+06DA وU+06E5 …). فلو عُرضت به آيةٌ لظهرت مرابعُ فارغة في
تطبيقٍ وقفٍ مطلوبٌ فيه صفرُ أخطاء. فالواجهة بريدكس، ونصُّ الذكر بخطٍّ مُختبَرٍ هنا.

التشغيل: python3 tools/check_fonts.py     (يرجع ١ إن سقط خطٌّ محرفًا)
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

try:
    from fontTools.ttLib import TTFont
except ImportError:
    sys.exit("fonttools مطلوب: pip install fonttools")

ROOT = Path(__file__).resolve().parent.parent
FONTS = ROOT / "app/src/main/res/font"
CONTENT = ROOT / "app/src/main/assets/azkar.json"

# الخطوط المعروضة بها نصوصُ الكتاب (ZikrFont في data/Appearance.kt)
ZIKR_FONTS = [
    "noto_sans_arabic_regular.ttf",
    "noto_sans_arabic_bold.ttf",
    "amiri_regular.ttf",
    "amiri_bold.ttf",
    "scheherazade_regular.ttf",
    "scheherazade_bold.ttf",
]

# خطُّ الواجهة: لا يُعرض به نصُّ ذكرٍ، فيكفيه حروفُ الواجهة
UI_FONTS = ["readex_regular.ttf", "readex_medium.ttf", "readex_semibold.ttf", "readex_bold.ttf"]

# محارفُ تُحوَّل عن خطّ الواجهة إلى الخطّ الذي يرسمها، بدالّة uiFamily في ui/theme/Theme.kt.
# فلا يُطلب من ريدكس أن يرسمها، ويُطلب من بديله أن يرسمها كلّها.
ROUTED = {0xFDFA}  # ﷺ
ROUTED_FALLBACK = "noto_sans_arabic_regular.ttf"

SKIP = {0x0A, 0x20}  # سطرٌ جديد ومسافة


def content_codepoints() -> set[int]:
    lib = json.loads(CONTENT.read_text(encoding="utf-8"))
    cps: set[int] = set()
    for cat in lib.get("categories", []):
        cps.update(ord(ch) for ch in cat.get("title", ""))
        for it in cat.get("items", []):
            for field in ("zikr", "text", "fadl", "subheading", "matn", "grade", "source", "ref"):
                cps.update(ord(ch) for ch in it.get(field, "") or "")
    return cps - SKIP


def ui_codepoints() -> set[int]:
    """حروفُ الواجهة: عناوين الأبواب وأسماء الثيمات، ولا نصّ ذكر."""
    lib = json.loads(CONTENT.read_text(encoding="utf-8"))
    cps = {ord(ch) for cat in lib.get("categories", []) for ch in cat.get("title", "")}
    cps.update(ord(ch) for ch in "أوراد الإعدادات بحث أورادي المفضلة تمّ اضغط من مرّة اكتمل ٠١٢٣٤٥٦٧٨٩:·—")
    return cps - SKIP


def check(names: list[str], needed: set[int], label: str) -> list[str]:
    problems = []
    for name in names:
        path = FONTS / name
        if not path.exists():
            problems.append(f"{label}: الخطّ غير موجود: {name}")
            continue
        cmap = set(TTFont(path).getBestCmap())
        missing = sorted(needed - cmap)
        if missing:
            shown = ", ".join(f"U+{c:04X} {chr(c)!r}" for c in missing[:12])
            more = f" (و{len(missing) - 12} غيرها)" if len(missing) > 12 else ""
            problems.append(f"{label}: {name} يسقط {len(missing)} محرفًا: {shown}{more}")
        else:
            print(f"✅ {name}")
    return problems


ALLOWED_RES_SUFFIXES = {".xml", ".ttf", ".ttc", ".otf"}


def check_res_dir() -> list[str]:
    """مجلّد res لا يقبل إلا موارد. وملفٌّ غيرها يُفشل البناء في mergeDebugResources،
    ولا يظهر ذلك إلا على جهازٍ فيه Android SDK — فيُمسك هنا."""
    strays = [
        p for p in FONTS.iterdir()
        if p.is_file() and p.suffix.lower() not in ALLOWED_RES_SUFFIXES
    ]
    return [
        f"ملفٌّ غيرُ موردٍ في res/font يُفشل البناء: {p.name}"
        f" (انقله إلى docs/ — لا يقبل res إلا {'، '.join(sorted(ALLOWED_RES_SUFFIXES))})"
        for p in strays
    ]


def main() -> int:
    zikr = content_codepoints()
    print(f"محارف المحتوى: {len(zikr)}")
    problems = check_res_dir()
    problems += check(ZIKR_FONTS, zikr, "خطّ ذكر")
    ui = ui_codepoints()
    problems += check(UI_FONTS, ui - ROUTED, "خطّ واجهة")
    needed_routed = ui & ROUTED
    if needed_routed:
        problems += check([ROUTED_FALLBACK], needed_routed, "بديل الواجهة")
    if problems:
        print("\n".join("❌ " + p for p in problems))
        return 1
    print("كلّ الخطوط ترسم ما يُعرض بها.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
