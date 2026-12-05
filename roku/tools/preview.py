"""Prévia APROXIMADA da tela (não é um render real da Roku; a fonte aqui é Inter, no canal é M PLUS Rounded 1c)."""
import os, math
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

IMG = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "images")
def L(n): return Image.open(os.path.join(IMG, n)).convert("RGBA")
def font(sz, bold=False):
    p = "/usr/share/fonts/opentype/inter/Inter-%s.otf" % ("Bold" if bold else "Medium")
    return ImageFont.truetype(p, sz)

def fake_art(S=500):
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float32) / S
    r = 255 * (0.95 - 0.35 * ys); g = 255 * (0.35 + 0.35 * xs); b = 255 * (0.45 + 0.4 * (1 - xs) * ys)
    img = Image.fromarray(np.dstack([r, g, b]).clip(0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img); d.ellipse((120, 110, 380, 370), fill=(255, 214, 120)); d.rectangle((0, 380, S, S), fill=(40, 20, 70))
    return img

def pill(canvas, x, y, text, accent=False):
    f = font(19)
    w = int(ImageDraw.Draw(canvas).textlength(text, font=f))
    tot = max(36, w + 32); p = "ag_pillA" if accent else "ag_pill"
    l, m, r = L(p + "_l.png"), L(p + "_m.png").resize((tot - 36, 36)), L(p + "_r.png")
    canvas.alpha_composite(l, (x, y)); canvas.alpha_composite(m, (x + 18, y)); canvas.alpha_composite(r, (x + tot - 18, y))
    ImageDraw.Draw(canvas).text((x + tot / 2, y + 18), text, font=f, fill=(190, 243, 255, 255) if accent else (220, 235, 255, 255), anchor="mm")
    return tot

def render(progress=0.38, paused=False, ambient=True, out="preview.png", live=False):
    c = Image.open(os.path.join(IMG, "ag_bg.jpg")).convert("RGBA")
    art = fake_art()
    if ambient:
        small = art.resize((48, 27), Image.BILINEAR).resize((1280, 720), Image.BILINEAR).convert("RGB")
        tint = np.asarray(small, np.float32) * np.array([0.56, 0.72, 1.0], np.float32)   # blendColor azulado
        small = Image.fromarray(tint.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")
        small.putalpha(int(255 * 0.32)); c.alpha_composite(small)
        c.alpha_composite(Image.new("RGBA", (1280, 720), (5, 11, 36, int(255 * 0.22))))
    c.alpha_composite(L("ag_card.png"), (80, 72))
    c.alpha_composite(art.resize((360, 360)).convert("RGBA"), (128, 120))
    if paused:
        c.alpha_composite(Image.new("RGBA", (360, 360), (5, 11, 36, 158)), (128, 120))
        d = ImageDraw.Draw(c); d.rounded_rectangle((276, 258, 296, 342), 6, fill="white"); d.rounded_rectangle((320, 258, 340, 342), 6, fill="white")
    c.alpha_composite(L("ag_cover_frame.png"), (92, 84))
    d = ImageDraw.Draw(c)
    pill(c, 540, 192, "Midnight Echoes (Deluxe Edition)")
    d.text((540, 248), "Aurora Over the Sea", font=font(46, True), fill=(245, 250, 255, 255))
    d.text((540, 312), "Luna Vega", font=font(28), fill=(168, 210, 255, 255))
    pill(c, 540, 370, "Buffering" if False else ("Paused" if paused else "Playing"), accent=not paused)
    bx, by, bw = 128, 530, 1024
    wa = L("ag_wave_live.png" if live else "ag_wave_active.png"); wi = L("ag_wave_inactive.png")
    pw = bw if live else int(bw * progress)
    if not live: c.alpha_composite(wi.crop((0, 0, bw, 36)), (bx, by))
    c.alpha_composite(wa.crop((0, 0, pw, 36)), (bx, by))
    if not live: c.alpha_composite(L("ag_thumb.png"), (bx + pw - 22, by - 16))
    d = ImageDraw.Draw(c)
    d.text((128, 590), "LIVE" if live else "1:24", font=font(22), fill=(200, 225, 255, 255))
    if not live: d.text((1152, 590), "3:42", font=font(22), fill=(200, 225, 255, 255), anchor="ra")
    pill(c, 640 - 28, 578, "FLAC")
    c.convert("RGB").save(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", out))

render(out="preview_playing.png")
render(paused=True, out="preview_paused.png", progress=0.62)
