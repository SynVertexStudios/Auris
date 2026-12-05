"""
Gera os PNG/JPG do tema Aurora Glass (azul) para o canal Roku.
Rode:  python3 tools/gen_assets.py   (precisa de Pillow e numpy)
Saída: ../images/ag_*.png|jpg  (copie para a pasta images/ do canal)

Tudo é desenhado em 1x para a grade 1280x720 do canal (ui_resolutions=hd),
com supersampling para as bordas ficarem suaves. Mexa na PALETA abaixo para trocar o tom.
"""
import math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops, ImageFont

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "images")
os.makedirs(OUT, exist_ok=True)
SS = 4

# ---------------------------------------------------------------- PALETA
NAVY_0 = (5, 11, 34)
NAVY_1 = (9, 30, 88)
NAVY_2 = (4, 9, 28)
CYAN = (34, 211, 238)
SKY = (56, 189, 248)
AZURE = (59, 130, 246)
INDIGO = (99, 102, 241)
TEAL = (45, 212, 191)
ICE = (226, 244, 255)
ROSE = (255, 98, 128)


def save(img, name, **kw):
    path = os.path.join(OUT, name)
    img.save(path, **kw)
    print("ok", name, img.size)


def linear_gradient(w, h, stops, angle=135):
    """stops: [(pos, (r,g,b[,a]))]; angle em graus (0 = esq->dir, 90 = cima->baixo)."""
    stops = [(p, tuple(c) + ((255,) if len(c) == 3 else ())) for p, c in stops]
    a = math.radians(angle)
    dx, dy = math.cos(a), math.sin(a)
    ys, xs = np.mgrid[0:h, 0:w].astype(np.float32)
    proj = xs * dx + ys * dy
    corners = [0, (w - 1) * dx, (h - 1) * dy, (w - 1) * dx + (h - 1) * dy]
    t = (proj - min(corners)) / max(1e-6, (max(corners) - min(corners)))
    out = np.zeros((h, w, 4), np.float32)
    pos = [s[0] for s in stops]
    for c in range(4):
        out[..., c] = np.interp(t, pos, [s[1][c] for s in stops])
    return out


def rr_mask(w, h, r, inset=0.0, ss=SS):
    m = Image.new("L", (w * ss, h * ss), 0)
    i = inset * ss
    ImageDraw.Draw(m).rounded_rectangle((i, i, w * ss - 1 - i, h * ss - 1 - i),
                                        radius=max(0, (r - inset)) * ss, fill=255)
    return m.resize((w, h), Image.LANCZOS)


def rgba(rgb, alpha_arr):
    h, w = alpha_arr.shape
    arr = np.zeros((h, w, 4), np.uint8)
    arr[..., 0], arr[..., 1], arr[..., 2] = rgb
    arr[..., 3] = np.clip(alpha_arr, 0, 255).astype(np.uint8)
    return Image.fromarray(arr, "RGBA")


# ---------------------------------------------------------------- fundo
def make_bg():
    W, H = 1280, 720
    base = linear_gradient(W, H, [(0, NAVY_0), (0.5, NAVY_1), (1, NAVY_2)], angle=58)[..., :3] / 255.0

    def blob(cx, cy, rx, ry, rot, color, alpha, blur):
        tmp = Image.new("L", (int(rx * 2), int(ry * 2)), 0)
        ImageDraw.Draw(tmp).ellipse((0, 0, rx * 2 - 1, ry * 2 - 1), fill=255)
        tmp = tmp.rotate(rot, expand=True, resample=Image.BICUBIC)
        layer = Image.new("L", (W, H), 0)
        layer.paste(tmp, (int(cx - tmp.width / 2), int(cy - tmp.height / 2)), tmp)
        layer = layer.filter(ImageFilter.GaussianBlur(blur))
        a = (np.asarray(layer, np.float32) / 255.0 * alpha)[..., None]
        return a, np.array(color, np.float32) / 255.0

    out = base
    for spec in [
        (210, 120, 520, 115, -18, CYAN, 0.50, 80),
        (880, 80, 470, 105, 12, AZURE, 0.55, 90),
        (1130, 540, 430, 170, -26, INDIGO, 0.45, 100),
        (250, 650, 470, 115, 8, TEAL, 0.28, 90),
        (640, 360, 400, 270, 0, (30, 80, 200), 0.28, 140),
    ]:
        a, col = blob(*spec)
        out = 1 - (1 - out) * (1 - col * a)  # screen
    rng = np.random.default_rng(7)
    out = np.clip(out + rng.normal(0, 0.006, out.shape), 0, 1)
    save(Image.fromarray((out * 255).astype(np.uint8), "RGB"), "ag_bg.jpg", quality=92)


# ---------------------------------------------------------------- card de vidro
def make_card():
    W, H, R = 1120, 580, 44
    outer = np.asarray(rr_mask(W, H, R), np.float32) / 255.0
    inner = np.asarray(rr_mask(W, H, R, inset=1.6), np.float32) / 255.0
    border = np.clip(outer - inner, 0, 1)

    fill = linear_gradient(W, H, [(0, (150, 195, 255, 40)), (1, (70, 120, 255, 16))], angle=90)
    hl = linear_gradient(W, H, [(0, (255, 255, 255, 26)), (0.28, (255, 255, 255, 0)), (1, (255, 255, 255, 0))], angle=90)
    fill_a = np.clip(fill[..., 3] + hl[..., 3], 0, 255) * outer
    fill_img = rgba((160, 200, 255), fill_a)

    bgrad = linear_gradient(W, H, [(0, (255, 255, 255, 150)), (0.5, (190, 220, 255, 55)), (1, (120, 170, 255, 70))], angle=40)
    border_img = rgba((225, 241, 255), bgrad[..., 3] * border)
    save(Image.alpha_composite(fill_img, border_img), "ag_card.png")


# ---------------------------------------------------------------- moldura da capa
# Geometria: janela 360x360 em (36,36) raio 22; aro externo inset 26 raio 30 (10px).
# O canto do quadrado da capa (36,36) fica DENTRO do aro externo (dist 28.3 <= 30), então nada vaza.
def make_cover_frame():
    C = 432
    big = Image.new("L", (C * SS, C * SS), 0)
    ImageDraw.Draw(big).rounded_rectangle((26 * SS, 26 * SS, (C - 26) * SS - 1, (C - 26) * SS - 1), radius=30 * SS, fill=255)
    win = Image.new("L", (C * SS, C * SS), 0)
    ImageDraw.Draw(win).rounded_rectangle((36 * SS, 36 * SS, (C - 36) * SS - 1, (C - 36) * SS - 1), radius=22 * SS, fill=255)
    big = big.resize((C, C), Image.LANCZOS)
    win = win.resize((C, C), Image.LANCZOS)
    rim = np.clip(np.asarray(big, np.float32) - np.asarray(win, np.float32), 0, 255)

    g = linear_gradient(C, C, [(0, (232, 248, 255)), (0.42, (112, 172, 255)), (1, (30, 66, 168))], angle=45)
    rim_img = Image.fromarray(np.dstack([g[..., :3].astype(np.uint8), rim.astype(np.uint8)]), "RGBA")

    # brilho externo suave (nunca sobre a janela, para não tingir a capa)
    glow = Image.new("L", (C, C), 0)
    ImageDraw.Draw(glow).rounded_rectangle((32, 44, C - 32, C - 16), radius=32, fill=255)
    glow = glow.filter(ImageFilter.GaussianBlur(14))
    ga = np.asarray(glow, np.float32) * 0.62 * (1 - np.asarray(win, np.float32) / 255.0)
    glow_img = rgba((40, 125, 255), ga)

    # fio de luz na borda externa
    edge_outer = np.asarray(rr_mask(C, C, 38, inset=0, ss=SS).crop((0, 0, C, C)), np.float32)
    ring = Image.new("L", (C * SS, C * SS), 0)
    d = ImageDraw.Draw(ring)
    d.rounded_rectangle((26 * SS, 26 * SS, (C - 26) * SS - 1, (C - 26) * SS - 1), radius=30 * SS, outline=255, width=int(1.4 * SS))
    ring = np.asarray(ring.resize((C, C), Image.LANCZOS), np.float32) * 0.55
    ring_img = rgba((255, 255, 255), ring)

    out = Image.alpha_composite(Image.alpha_composite(glow_img, rim_img), ring_img)
    save(out, "ag_cover_frame.png")


# ---------------------------------------------------------------- pílulas (3 fatias)
def make_pill(prefix, fill_rgba, border_rgba):
    W, H, R = 200, 36, 18
    outer = np.asarray(rr_mask(W, H, R), np.float32) / 255.0
    inner = np.asarray(rr_mask(W, H, R, inset=1.0), np.float32) / 255.0
    border = np.clip(outer - inner, 0, 1)
    top = linear_gradient(W, H, [(0, (255, 255, 255, 22)), (1, (255, 255, 255, 0))], angle=90)[..., 3]
    fa = (fill_rgba[3] + top) * outer
    img = Image.alpha_composite(rgba(fill_rgba[:3], fa), rgba(border_rgba[:3], border_rgba[3] * border))
    save(img.crop((0, 0, 18, 36)), f"{prefix}_l.png")
    save(img.crop((96, 0, 100, 36)), f"{prefix}_m.png")
    save(img.crop((182, 0, 200, 36)), f"{prefix}_r.png")


# ---------------------------------------------------------------- onda do progresso
def make_wave(name, color, alpha, glow_alpha=0.0, w=1088, h=36, period=48, amp=5, stroke=6):
    pts = [(x * SS, (h / 2 + amp * math.sin(2 * math.pi * x / period)) * SS) for x in np.arange(0, w + 0.5, 0.5)]
    layer = Image.new("L", (w * SS, h * SS), 0)
    d = ImageDraw.Draw(layer)
    d.line(pts, fill=255, width=stroke * SS, joint="curve")
    r = stroke * SS / 2
    for (x, y) in (pts[0], pts[-1]):
        d.ellipse((x - r, y - r, x + r, y + r), fill=255)
    core = layer.resize((w, h), Image.LANCZOS)
    out = rgba(color, np.asarray(core, np.float32) * alpha)
    if glow_alpha > 0:
        glow = core.filter(ImageFilter.GaussianBlur(4.5))
        out = Image.alpha_composite(rgba(color, np.asarray(glow, np.float32) * glow_alpha), out)
    save(out, name)


# ---------------------------------------------------------------- marcador (thumb)
def make_thumb():
    W, H = 44, 68
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).rounded_rectangle((16, 16, 28, 52), radius=6, fill=255)
    glow = glow.filter(ImageFilter.GaussianBlur(6))
    out = rgba((90, 215, 255), np.asarray(glow, np.float32) * 0.9)
    pill = Image.new("L", (W * SS, H * SS), 0)
    ImageDraw.Draw(pill).rounded_rectangle((18 * SS, 15 * SS, 26 * SS, 53 * SS), radius=4 * SS, fill=255)
    pill = np.asarray(pill.resize((W, H), Image.LANCZOS), np.float32)
    out = Image.alpha_composite(out, rgba((245, 252, 255), pill))
    save(out, "ag_thumb.png")


# ---------------------------------------------------------------- capas padrão
def make_default_covers():
    S = 360
    g = linear_gradient(S, S, [(0, (80, 190, 255)), (0.5, (59, 110, 246)), (1, (88, 70, 220))], angle=50)
    base = Image.fromarray(g[..., :3].astype(np.uint8), "RGB").convert("RGBA")
    ov = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(ov)
    for r, a in ((150, 26), (112, 22), (76, 18)):
        d.ellipse((S / 2 - r, S / 2 - r, S / 2 + r, S / 2 + r), outline=(255, 255, 255, a), width=2)
    base = Image.alpha_composite(base, ov)

    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 210)
    note = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    nd = ImageDraw.Draw(note)
    nd.text((S / 2, S / 2 + 6), "\u266B", font=font, fill=(255, 255, 255, 235), anchor="mm")
    save(Image.alpha_composite(base, note).convert("RGB"), "ag_cover_default.png")

    radio = Image.alpha_composite(base, Image.new("RGBA", (S, S), (0, 0, 0, 0)))
    rd = ImageDraw.Draw(radio)
    cx, cy = S / 2, S / 2 + 10
    rd.ellipse((cx - 18, cy - 18, cx + 18, cy + 18), fill=(255, 255, 255, 240))
    for r in (56, 92, 128):
        box = (cx - r, cy - r, cx + r, cy + r)
        rd.arc(box, 215, 325, fill=(255, 255, 255, 235), width=11)
        rd.arc(box, 35, 145, fill=(255, 255, 255, 235), width=11)
    rd.rectangle((cx - 6, cy + 8, cx + 6, cy + 112), fill=(255, 255, 255, 235))
    save(radio.convert("RGB"), "ag_cover_radio.png")


if __name__ == "__main__":
    make_bg()
    make_card()
    make_cover_frame()
    make_pill("ag_pill", (170, 205, 255, 34), (214, 232, 255, 96))
    make_pill("ag_pillA", (60, 205, 255, 62), (140, 232, 255, 175))
    make_wave("ag_wave_active.png", (112, 228, 255), 1.0, glow_alpha=0.55)
    make_wave("ag_wave_inactive.png", (190, 220, 255), 0.30)
    make_wave("ag_wave_live.png", ROSE, 1.0, glow_alpha=0.5)
    make_thumb()
    make_default_covers()
