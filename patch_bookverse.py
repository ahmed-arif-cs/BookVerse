#!/usr/bin/env python3
"""BookVerse patch: official logo + gutenberg download fix. Run from project root."""
import re, sys
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(".").resolve()
logo_src = root / "assets/branding/BookVerse_Mint_Emblem.png"
res = root / "app/src/main/res"
shell = root / "app/src/main/java/com/agcompanies/bookverse/app/BookVerseShell.kt"
dm = root / "app/src/main/java/com/agcompanies/bookverse/features/library/data/DownloadManager.kt"
for p in (logo_src, shell, dm):
    if not p.exists():
        sys.exit(f"MISSING: {p}")

# ---------- 1. LOGO ASSETS ----------
img = Image.open(logo_src).convert("RGBA")
corner = img.getpixel((2, 2))
opaque_bg = corner[3] > 200
bg_hex = "#%02X%02X%02X" % corner[:3] if opaque_bg else "#F6FDFA"
if not opaque_bg:
    bbox = img.getchannel("A").getbbox()
    if bbox:
        img = img.crop(bbox)
side = max(img.size)
sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
sq.paste(img, ((side - img.width) // 2, (side - img.height) // 2), img)

# in-app logo + adaptive foreground art
(res / "drawable-nodpi").mkdir(parents=True, exist_ok=True)
sq.resize((512, 512), Image.LANCZOS).save(res / "drawable-nodpi/bookverse_logo.png")
sq.resize((1024, 1024), Image.LANCZOS).save(res / "drawable/ic_launcher_art.png")

# adaptive background colour
(res / "drawable/ic_launcher_background.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
    f'    <solid android:color="{bg_hex}" />\n</shape>\n', encoding="utf-8")

# legacy launcher icons (square + round)
bg_rgb = tuple(int(bg_hex[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
for folder, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    for name, round_ in (("ic_launcher.png", False), ("ic_launcher_round.png", True)):
        canvas = Image.new("RGBA", (px, px), bg_rgb)
        inner = sq.resize((int(px * 0.80), int(px * 0.80)), Image.LANCZOS)
        canvas.paste(inner, ((px - inner.width) // 2, (px - inner.height) // 2), inner)
        if round_:
            mask = Image.new("L", (px * 4, px * 4), 0)
            ImageDraw.Draw(mask).ellipse((0, 0, px * 4 - 1, px * 4 - 1), fill=255)
            mask = mask.resize((px, px), Image.LANCZOS)
            canvas.putalpha(mask)
        canvas.save(res / f"mipmap-{folder}" / name)
print(f"[logo] assets written, background {bg_hex}")

# ---------- 2. SHELL: placeholder -> real logo ----------
s = shell.read_text(encoding="utf-8")
old_box = s[s.index("                Surface(\n                    shape = RoundedCornerShape(AppRadii.Card),\n                    color = AppColors.Secondary,"):]
old_box = old_box[: old_box.index("                Column {")]
assert "logo_placeholder" in old_box and "MenuBook" in old_box, "logo block not found"
new_box = (
    "                Image(\n"
    "                    painter = painterResource(R.drawable.bookverse_logo),\n"
    "                    contentDescription = stringResource(R.string.app_name),\n"
    "                    contentScale = ContentScale.Fit,\n"
    "                    modifier = Modifier\n"
    "                        .size(48.dp)\n"
    "                        .clip(RoundedCornerShape(AppRadii.Card)),\n"
    "                )\n"
)
s = s.replace(old_box, new_box, 1)
old_txt = (
    "                    Text(\n"
    "                        text = stringResource(R.string.logo_placeholder),\n"
    "                        style = MaterialTheme.typography.labelSmall.copy(\n"
    "                            color = AppColors.PrimaryDark,\n"
    "                            letterSpacing = 0.8.sp,\n"
    "                        ),\n"
    "                    )\n"
)
assert old_txt in s, "placeholder text block not found"
s = s.replace(old_txt, "", 1)
for imp in ("androidx.compose.foundation.Image", "androidx.compose.ui.draw.clip",
            "androidx.compose.ui.layout.ContentScale", "androidx.compose.ui.res.painterResource"):
    if f"import {imp}\n" not in s:
        s = s.replace("\nimport ", f"\nimport {imp}\nimport ", 1)
shell.write_text(s, encoding="utf-8")
print("[shell] logo placeholder replaced")

# ---------- 3. DOWNLOAD FIX (HTTP 503 from gutenberg) ----------
d = dm.read_text(encoding="utf-8")
if "executeWithFallback" not in d:
    start = d.index("            val requestBuilder = Request.Builder().url(book.fileUrl)")
    end_marker = "            call.execute().use { response ->"
    end = d.index(end_marker) + len(end_marker)
    d = d[:start] + "            executeWithFallback(book, existingBytes).use { response ->" + d[end:]
    helper = '''
    private fun downloadUrlCandidates(book: Book): List<String> {
        val match = GUTENBERG_EBOOK_URL.matchEntire(book.fileUrl.trim()) ?: return listOf(book.fileUrl)
        val id = match.groupValues[1]
        return listOf(
            book.fileUrl,
            "https://www.gutenberg.org/cache/epub/$id/pg$id-images.epub",
            "https://www.gutenberg.org/cache/epub/$id/pg$id.epub",
        )
    }

    private fun executeWithFallback(book: Book, existingBytes: Long): okhttp3.Response {
        val urls = if (existingBytes > 0L) listOf(book.fileUrl) else downloadUrlCandidates(book)
        val attempts = if (urls.size > 1) 2 else 1
        var last: okhttp3.Response? = null
        for (url in urls) {
            for (attempt in 0 until attempts) {
                last?.close()
                val builder = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                if (existingBytes > 0L) {
                    builder.header("Range", "bytes=$existingBytes-")
                }
                val call = client.newCall(builder.build())
                activeCalls[book.id] = call
                val response = call.execute()
                if (response.code == 200 || response.code == 206) return response
                last = response
                if (response.code !in 500..599 && response.code != 429) break
                Thread.sleep(1500)
            }
        }
        return last!!
    }

    private fun validateContentType('''
    d = d.replace("\n    private fun validateContentType(", helper, 1)
    d = d.replace("    companion object {\n",
        '    companion object {\n'
        '        private const val USER_AGENT = "BookVerse-Android/1.0 (+https://github.com/ahmed-arif-cs/BookVerse)"\n'
        '        private val GUTENBERG_EBOOK_URL =\n'
        '            Regex("^https://www\\\\.gutenberg\\\\.org/ebooks/(\\\\d+)\\\\.epub.*$")\n\n', 1)
    dm.write_text(d, encoding="utf-8")
    print("[download] fallback + User-Agent added")
else:
    print("[download] already patched")
