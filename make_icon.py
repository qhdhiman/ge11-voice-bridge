#!/usr/bin/env python3
"""
「酷我桥接」图标 v8 —— 黑色麦克风，无外框，透明底。

v7 问题：麦体太长（0.26 宽 × 0.69 高，宽高比 0.38），瘦高不协调。
v8 修正：麦体加宽压扁，整体宽高比 ~0.70（经典麦克风比例），
        麦头胶囊 + U 形麦箍 + 短支柱 + 底座，全部紧凑居中。

只出 hdpi(72) + xhdpi(96)：GE11 lcd_density=240 取 hdpi。
"""
import os
from PIL import Image, ImageDraw

SIZES = {"hdpi": 72, "xhdpi": 96}

INK_DAY = (0, 0, 0, 255)        # 白天模式：黑色线稿（浅底）
INK_NIGHT = (255, 255, 255, 255) # 夜间模式：白色线稿（深底）


def draw_icon(size, ink=INK_DAY):
    S = size * 4
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    lw = int(S * 0.058)
    cx = S * 0.5
    INK = ink

    # ---------- 麦头胶囊（加宽压扁：宽 0.26S，高 0.35S）----------
    mw, mh = S * 0.130, S * 0.175
    top, bot = S * 0.190, S * 0.190 + 2 * mh          # 0.190 → 0.540
    d.rounded_rectangle([cx - mw, top, cx + mw, bot],
                        radius=mw, outline=INK, width=lw)

    # ---------- 麦箍 U 弧（宽 0.43S，包住麦头下部）----------
    aw = S * 0.215
    at, ab = S * 0.330, S * 0.660                     # ab = 弧最低点
    d.arc([cx - aw, at, cx + aw, ab], start=12, end=168, fill=INK, width=lw)

    # ---------- 短支柱 ----------
    d.line([cx, ab, cx, S * 0.800], fill=INK, width=lw)

    # ---------- 底座 ----------
    bw = S * 0.130
    d.line([cx - bw, S * 0.800, cx + bw, S * 0.800], fill=INK, width=lw)

    return img.resize((size, size), Image.LANCZOS)


def main():
    base = os.path.dirname(os.path.abspath(__file__))
    root = os.path.join(base, "app", "src", "main", "res")
    for dens, px in SIZES.items():
        # 只输出默认（白天黑线稿）变体。
        # ⚠️ 不要加 -night 资源：GE11（API19 + BDStar 魔改）不更新 uiMode，
        #    night 变体永不被选中，且实测导致桌面资源解析失败、图标空白（2026-11-23）。
        p = os.path.join(root, "mipmap-%s" % dens, "ic_launcher.png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        draw_icon(px, INK_DAY).save(p, "PNG", optimize=True)
        print("  %s  %dpx  %d B" % (p, px, os.path.getsize(p)))

    draw_icon(512).save(os.path.join(base, "icon_preview_512.png"), "PNG")

    # 桌面模拟：浅/深面板，48px 实际尺寸
    small = draw_icon(48).resize((64, 64), Image.LANCZOS)
    light = Image.new("RGBA", (240, 80), (232, 230, 238, 255))
    dark = Image.new("RGBA", (240, 80), (30, 33, 40, 255))
    for c in (light, dark):
        for x in (8, 88, 168):
            c.paste(small, (x, 8), small)
    canvas = Image.new("RGBA", (240, 176), (0, 0, 0, 0))
    canvas.paste(light, (0, 0))
    canvas.paste(dark, (0, 96))
    canvas.save(os.path.join(base, "icon_compare.png"), "PNG")
    print("  previews written")


if __name__ == "__main__":
    main()
