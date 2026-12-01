#!/usr/bin/env python3
"""Builds the theme collection download page.

    python3 site/themes.py <folder>

<folder> holds pack/ (the 26.3 jars) and pack121/ (the 1.21.11 jars).
Writes <folder>/aicoder-themes.html from site/themes-template.html.
"""
import base64, html, io, json, os, sys, zipfile

root = sys.argv[1]
HERE = os.path.dirname(os.path.abspath(__file__))

# id, title, screenshot, 26.3 jar, 1.21.11 jar (or None), description, points
FAMILIES = [
    ("cyber", "賽博龐克", "#ff2a6d", "洋紅與青，切角玻璃，資料雨。", [
        ("cyber", "賽博龐克", "cyber.jpg", "AiCoder賽博龐克.jar", "AiCoder賽博龐克-1.21.11.jar", "單視窗三欄",
         "洋紅與青的切角玻璃視窗，六角形開關、分段滑桿，背景有資料雨和漂移的光點。",
         ["顏色、背景壓暗、資料雨都能在 GUI 分頁調整"]),
        ("columns", "多欄賽博龐克", "columns.jpg", "AiCoder多欄賽博龐克.jar", "AiCoder多欄賽博龐克-1.21.11.jar", "直立式",
         "每個分類一欄的版面，換成賽博龐克外觀，開關模組時有合成音效。",
         ["左鍵開關模組，右鍵開啟設定", "滑鼠停留會出現說明卡"]),
    ]),
    ("first", "第一個版本", "#2fe08f", "最早的青綠毛玻璃，形狀全部由著色器畫，邊框有流光。", [
        ("first", "第一個版本", "first.jpg", "AiCoder初版.jar", None, "單視窗三欄",
         "青綠毛玻璃視窗，背景三道極光光簾，圓形開關，底部有跳動的等化器。",
         ["兩個顏色、玻璃濃度、模糊強度都能在 GUI 分頁調整", "只有 26.3 版"]),
        ("firstcol", "初版直立式", "firstcol.jpg", "AiCoder初版直立式.jar", None, "直立式",
         "同樣的毛玻璃，換成每個分類一欄。沒有圓形開關，開啟的模組整列亮起。",
         ["左鍵開關模組，右鍵開啟設定", "欄位放不下時自動分成兩排", "只有 26.3 版"]),
    ]),
    ("glass", "液態玻璃", "#7b8cff", "圓角玻璃，兩種顏色漸層，面板裡可以放壁紙。", [
        ("glass", "液態玻璃", "glass.jpg", "AiCoder液態玻璃.jar", "AiCoder液態玻璃-1.21.11.jar", "單視窗三欄",
         "圓角玻璃視窗，兩種顏色由左上漸層到右下，玻璃裡有緩慢流動的光斑。",
         ["兩個顏色都能自己選，關掉 Color 就是透明玻璃", "面板裡可以顯示壁紙，也能放自己的圖"]),
        ("glasscol", "液態玻璃直立式", "glasscol.jpg", "AiCoder液態玻璃直立式.jar", "AiCoder液態玻璃直立式-1.21.11.jar", "直立式",
         "每個分類一欄，開關模組時有水滴落在玻璃上的聲音。",
         ["左鍵開關模組，右鍵開啟設定", "顏色、透明度、音效、壁紙都能調"]),
    ]),
    ("aurora", "極光玻璃", "#3fe0a8", "夜空、緩慢飄動的極光，玻璃面板透出後面的光。", [
        ("aurora", "極光玻璃", "aurora.jpg", "AiCoder極光玻璃.jar", "AiCoder極光玻璃-1.21.11.jar", "單視窗三欄",
         "分類、模組、設定在同一個視窗裡，面板邊框的漸層會慢慢轉動。",
         ["動態和背景模糊都能在 GUI 分頁關掉", "遊戲視窗較小時整個介面等比縮小"]),
        ("auroracol", "極光玻璃直立式", "auroracol.jpg", "AiCoder極光玻璃直立式.jar", "AiCoder極光玻璃直立式-1.21.11.jar", "直立式",
         "每個分類一欄，開啟的模組會亮起並緩慢呼吸，有水滴音效。",
         ["左鍵開關模組，右鍵開啟設定，停留時顯示說明卡"]),
    ]),
]


def zip_of(entries):
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_STORED) as z:
        for path, name in entries:
            z.write(path, name)
    return base64.b64encode(buf.getvalue()).decode()


def b64(path):
    return base64.b64encode(open(path, "rb").read()).decode()


files, all263, all121, bands = {}, [], [], []
for fid, ftitle, colour, fdesc, items in FAMILIES:
    cards = []
    for iid, title, shot, jar, jar121, layout, desc, points in items:
        p263 = os.path.join(root, "pack", jar)
        files[iid] = zip_of([(p263, jar)])
        all263.append((p263, jar))
        buttons = ['<button class="dl" data-key="%s" data-name="%s">下載 26.3 版</button>' % (iid, html.escape(jar[:-4] + ".zip"))]
        if jar121:
            p121 = os.path.join(root, "pack121", jar121)
            files[iid + "121"] = zip_of([(p121, jar121)])
            all121.append((p121, jar121))
            buttons.append('<button class="dl alt" data-key="%s121" data-status="%s" data-name="%s">下載 1.21.11 版</button>' % (iid, iid, html.escape(jar121[:-4] + ".zip")))
        kb = round(os.path.getsize(p263) / 1024)
        cards.append("""      <article class="item">
        <div class="body">
          <p class="tag">%s</p>
          <h3>%s</h3>
          <p>%s</p>
          <ul>%s</ul>
          <p class="file"><b>%s</b> · %d KB</p>
          <div class="actions">%s<span class="status" id="st-%s" role="status"></span></div>
        </div>
      </article>""" % (layout, title, desc, "".join("<li>%s</li>" % p for p in points), jar, kb, "".join(buttons), iid))
    bands.append("""<section class="band family" style="--c:%s">
  <div class="inner">
    <div class="fhead"><span class="sw"></span><h2>%s</h2><p>%s</p></div>
    <div class="items">
%s
    </div>
  </div>
</section>""" % (colour, ftitle, fdesc, "\n".join(cards)))

readme = ("AiCoder 主題合集\r\n\r\n把要用的 jar 放進 .minecraft/mods（需要 Fabric 與 Meteor Client）。\r\n\r\n"
          "賽博龐克、多欄賽博龐克、第一個版本、初版直立式會取代 Meteor 原本的主題，同一時間只能裝其中一個。\r\n"
          "液態玻璃、極光玻璃系列可以一起裝，在 Meteor 的 GUI 分頁選用。\r\n").encode("utf-8-sig")
for key, entries in (("all263", all263), ("all121", all121)):
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_STORED) as z:
        for path, name in entries:
            z.write(path, name)
        z.writestr("說明.txt", readme)
    files[key] = base64.b64encode(buf.getvalue()).decode()

page = open(os.path.join(HERE, "themes-template.html"), encoding="utf-8").read()
page = page.replace("%%FAMILIES%%", "\n\n".join(bands)).replace("%%FILES%%", json.dumps(files))
out = os.path.join(root, "aicoder-themes.html")
open(out, "w", encoding="utf-8").write(page)
print(out, len(page))
