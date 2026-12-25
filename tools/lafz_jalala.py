#!/usr/bin/env python3
"""يضع الشدّة على لام لفظ الجلالة «اللّه» في كلّ ما نكتبه ونعرضه.

قرارُ صاحب المشروع: **اسمُ الجلالة يُكتب «اللّه» بالشدّة في كلّ مكان.**
والشدّةُ هنا **من رسم الاسم لا من تشكيل النصّ** — كنقطِ الياء في §١ — فهي
تثبت في المجرَّد كما تثبت في المشكول، ولا تُعَدّ حركةً زِيدت على المطبوع.

**ولا يُمَسّ نصُّ المصحف** (`quran.json`، وكلُّ ما فيه ﴿ أو ألفُ الوصل ٱ):
فهو منقولٌ برمجيًّا من مصحف المدينة، وتغييرُ حرفٍ فيه أشدُّ من أيّ مخالفةٍ
تُصحَّح به.
"""
import re

SHADDA = "\u0651"
HARAKAT = "".join(chr(c) for c in list(range(0x64B, 0x660)) + [0x670, 0x6E1])
_MUSHAF = re.compile(r"[\u0671\uFD3E\uFD3F﴿﴾]")
_TOKEN = re.compile(r"\S+")
_LAM = re.compile(f"(لل)([{HARAKAT}]*)(ه)")


def bare(s: str) -> str:
    return re.sub(f"[{HARAKAT}\u0640]", "", s)


def fix(text: str) -> str:
    """يعيد النصّ وقد ثبتت الشدّة في لفظ الجلالة، وما عداه كما هو."""
    if not text or _MUSHAF.search(text):
        return text                      # نصُّ مصحفٍ — لا يُمَسّ

    def one(tok: str) -> str:
        if "لله" not in bare(tok):
            return tok
        def ins(m):
            marks = m.group(2)
            return m.group(1) + (marks if SHADDA in marks else SHADDA + marks) + m.group(3)
        return _LAM.sub(ins, tok)

    return _TOKEN.sub(lambda m: one(m.group(0)), text)


def strip_marks(text: str) -> str:
    """يجرّد التشكيل **ويُبقي** شدّةَ لفظ الجلالة — فهي رسمٌ لا حركة."""
    return fix(re.sub(f"[{HARAKAT}\u0640]", "", text))
