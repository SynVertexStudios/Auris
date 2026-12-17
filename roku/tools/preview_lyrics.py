"""Prévia APROXIMADA dos Casos B (sincronizada) e C (texto puro). Fonte Inter; não é um render real da Roku."""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
IMG = os.path.join(HERE, "..", "images")
def L(n): return Image.open(os.path.join(IMG, n)).convert("RGBA")
def F(sz, bold=False): return ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-%s.otf" % ("Bold" if bold else "Medium"), sz)

def fake_art(S=500):
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float32) / S
    img = Image.fromarray(np.dstack([255 * (0.95 - 0.35 * ys), 255 * (0.35 + 0.35 * xs), 255 * (0.45 + 0.4 * (1 - xs) * ys)]).clip(0, 255).astype(np.uint8), "RGB")
    d = ImageDraw.Draw(img); d.ellipse((120, 110, 380, 370), fill=(255, 214, 120)); d.rectangle((0, 380, S, S), fill=(40, 20, 70))
    return img

def pill(c, x, y, text, accent=False):
    f = F(19); d = ImageDraw.Draw(c)
    tot = max(36, int(d.textlength(text, font=f)) + 32); p = "ag_pillA" if accent else "ag_pill"
    c.alpha_composite(L(p + "_l.png"), (x, y)); c.alpha_composite(L(p + "_m.png").resize((tot - 36, 36)), (x + 18, y)); c.alpha_composite(L(p + "_r.png"), (x + tot - 18, y))
    d.text((x + tot / 2, y + 18), text, font=f, fill=(190, 243, 255, 255) if accent else (220, 235, 255, 255), anchor="mm"); return tot

def base():
    c = Image.open(os.path.join(IMG, "ag_bg.jpg")).convert("RGBA")
    art = fake_art()
    small = art.resize((48, 27), Image.BILINEAR).resize((1280, 720), Image.BILINEAR).convert("RGB")
    t = Image.fromarray((np.asarray(small, np.float32) * np.array([0.56, 0.72, 1.0])).clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")
    t.putalpha(int(255 * 0.32)); c.alpha_composite(t); c.alpha_composite(Image.new("RGBA", (1280, 720), (5, 11, 36, 56)))
    c.alpha_composite(L("ag_card.png"), (80, 72)); c.alpha_composite(art.resize((360, 360)).convert("RGBA"), (128, 120)); c.alpha_composite(L("ag_cover_frame.png"), (92, 84))
    return c

def bar(c, progress):
    bx, by, bw = 128, 530, 1024; pw = int(bw * progress)
    c.alpha_composite(L("ag_wave_inactive.png").crop((0, 0, bw, 36)), (bx, by)); c.alpha_composite(L("ag_wave_active.png").crop((0, 0, pw, 36)), (bx, by))
    c.alpha_composite(L("ag_thumb.png"), (bx + pw - 22, by - 16)); d = ImageDraw.Draw(c)
    d.text((128, 594), "1:24", font=F(22), fill=(200, 225, 255, 255), anchor="lm"); d.text((1152, 594), "3:42", font=F(22), fill=(200, 225, 255, 255), anchor="rm"); pill(c, 612, 576, "FLAC")

def cards(c, lines, anchor, synced, cursor):
    layer = Image.new("RGBA", (1280, 720), (0, 0, 0, 0))
    for k in range(7):
        idx = cursor + (k - anchor)
        if idx < 0 or idx >= len(lines) or lines[idx] == "": continue
        y = 214 + (k - 1) * 62
        active = synced and k == anchor
        op = 1.0
        if synced:
            d_ = abs(k - anchor); op = 1.0 if d_ == 0 else 0.6 if d_ == 1 else 0.32 if d_ == 2 else 0.0
        card = L("ag_lyric_card_active.png" if active else "ag_lyric_card.png")
        txt = Image.new("RGBA", card.size, (0, 0, 0, 0)); dd = ImageDraw.Draw(txt)
        dd.text((24, 28), lines[idx], font=F(22), fill=(255, 255, 255, 255) if active else (220, 235, 255, 255), anchor="lm")
        card.alpha_composite(txt)
        a = np.asarray(card, np.float32).copy(); a[..., 3] *= op; card = Image.fromarray(a.astype(np.uint8), "RGBA")
        if 214 <= y and y + 56 <= 522: layer.alpha_composite(card, (540, y))
    c.alpha_composite(layer)

def render(synced):
    c = base(); d = ImageDraw.Draw(c)
    pill(c, 540, 108, "Tocando", accent=True)
    d.text((540, 179), "Aurora Over the Sea", font=F(46, True), fill=(245, 250, 255, 255), anchor="lm")
    if synced:
        lines = ["Under a sky of silver light", "I count the stars like waves", "Every heartbeat finds a rhyme", "And the night begins to sing", "Hold me where the sea meets dawn", "Let the colors carry on", "We were never meant to fall"]
        cards(c, lines, 3, True, 3); bar(c, 0.38); name = "preview_lyrics_synced.png"
    else:
        lines = ["Verso 1: sob um céu de luz prateada", "eu conto as estrelas como ondas", "cada batida encontra uma rima", "", "Refrão: me segure onde o mar encontra o amanhecer", "deixe as cores seguirem adiante", "nunca fomos feitos para cair", "", "Verso 2: ...", "..."]
        cards(c, lines, 1, False, 0)
        c.alpha_composite(Image.new("RGBA", (4, 308), (255, 255, 255, 38)), (1166, 214)); c.alpha_composite(Image.new("RGBA", (4, 100), (112, 228, 255, 255)), (1166, 214))
        w = int(ImageDraw.Draw(c).textlength("Cima/Baixo para rolar", font=F(19))) + 32; pill(c, 1152 - w, 108, "Cima/Baixo para rolar")
        bar(c, 0.38); name = "preview_lyrics_plain.png"
    c.convert("RGB").save(os.path.join(HERE, "..", name))

render(True); render(False); print("ok")
