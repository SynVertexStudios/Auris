"""Prévia APROXIMADA da tela inicial e das configurações (fonte Inter; textos em pt_BR). Não é um render real da Roku."""
import os
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
IMG = os.path.join(HERE, "..", "images")
def L(n): return Image.open(os.path.join(IMG, n)).convert("RGBA")
def F(sz, bold=False): return ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-%s.otf" % ("Bold" if bold else "Medium"), sz)

def pill(c, cx, y, text, accent=False):
    f = F(19); d = ImageDraw.Draw(c)
    w = int(d.textlength(text, font=f)); tot = max(36, w + 32); x = int(cx - tot / 2)
    p = "ag_pillA" if accent else "ag_pill"
    c.alpha_composite(L(p + "_l.png"), (x, y)); c.alpha_composite(L(p + "_m.png").resize((tot - 36, 36)), (x + 18, y)); c.alpha_composite(L(p + "_r.png"), (x + tot - 18, y))
    d.text((x + tot / 2, y + 18), text, font=f, fill=(190, 243, 255, 255) if accent else (220, 235, 255, 255), anchor="mm")

def wrap(d, text, font, width):
    words, lines, cur = text.split(), [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if d.textlength(t, font=font) <= width: cur = t
        else: lines.append(cur); cur = w
    return lines + [cur]

def landing():
    c = L("ag_bg.jpg") if False else Image.open(os.path.join(IMG, "ag_bg.jpg")).convert("RGBA")
    c.alpha_composite(L("ag_card.png"), (80, 72))
    d = ImageDraw.Draw(c)
    d.text((128, 140), "SEU LOGO", font=F(34, True), fill=(112, 228, 255, 255), anchor="lm")      # placeholder do logo.png
    d.text((128, 222), "Pronto para tocar", font=F(40, True), fill=(245, 250, 255, 255), anchor="lm")
    y = 258
    for line in wrap(d, "O celular e esta TV precisam estar na mesma rede Wi-Fi.", F(21), 572):
        d.text((128, y + 12), line, font=F(21), fill=(168, 210, 255, 255), anchor="lm"); y += 27
    steps = ["Abra o Auris no celular", "Toque no botão de transmitir e escolha esta TV", "Escolha uma música e aproveite"]
    for i, t in enumerate(steps):
        top = 328 + i * 76
        c.alpha_composite(L("ag_step_row.png"), (128, top)); c.alpha_composite(L("ag_badge.png"), (142, top + 14))
        d.text((160, top + 32), str(i + 1), font=F(20, True), fill=(5, 16, 42, 255), anchor="mm")
        d.text((194, top + 32), t, font=F(21), fill=(234, 244, 255, 255), anchor="lm")
    c.alpha_composite(L("ag_landing_art.png"), (792, 120)); c.alpha_composite(L("ag_cover_frame.png"), (756, 84))
    pill(c, 972, 506, "Aguardando conexão", accent=True)
    d = ImageDraw.Draw(c)
    d.text((128, 600), "Esta TV: Sala - 192.168.0.20", font=F(18), fill=(143, 180, 232, 255), anchor="lm")
    d.rounded_rectangle((940, 584, 972, 616), 8, outline=(191, 230, 255, 255), width=2)
    d.text((956, 600), "OK", font=F(13, True), fill=(191, 230, 255, 255), anchor="mm")
    d.text((980, 600), "Configurações", font=F(18), fill=(191, 230, 255, 255), anchor="lm")
    return c

def settings(base):
    c = base.copy()
    c.alpha_composite(Image.new("RGBA", (1280, 720), (5, 11, 36, 208)))
    c.alpha_composite(L("ag_panel.png"), (260, 70)); d = ImageDraw.Draw(c)
    d.text((308, 123), "Configurações", font=F(36, True), fill=(245, 250, 255, 255), anchor="lm")
    d.text((308, 162), "As mudanças valem na hora.", font=F(19), fill=(168, 210, 255, 255), anchor="lm")
    rows = [("Brilho ambiente", "Tinge o fundo com as cores da capa", True), ("Mostrar nome do álbum", "Mostra o álbum acima do título da música", True),
            ("Mostrar formato do áudio", "Etiqueta FLAC, MP3 ou AAC ao lado do tempo", True), ("Onda de progresso animada", "Desligue se a animação ficar lenta", False),
            ("Permitir protetor de tela", "Deixa a TV escurecer enquanto a música toca", False), ("Sobre", "Versão, licenças e créditos", None)]
    for i, (t, ds, on) in enumerate(rows):
        y = 196 + i * 64
        c.alpha_composite(L("ag_row_focus.png" if i == 0 else "ag_row.png"), (308, y)); d = ImageDraw.Draw(c)
        d.text((332, y + 18), t, font=F(22), fill=(245, 250, 255, 255), anchor="lm")
        d.text((332, y + 41), ds, font=F(15), fill=(143, 180, 232, 255), anchor="lm")
        if on is None: d.text((308 + 625, y + 28), ">", font=F(26, True), fill=(191, 230, 255, 255), anchor="mm")
        else: c.alpha_composite(L("ag_toggle_on.png" if on else "ag_toggle_off.png"), (308 + 580, y + 12))
    d = ImageDraw.Draw(c)
    d.text((640, 613), "OK para alterar  -  Voltar para fechar", font=F(16), fill=(127, 166, 214, 255), anchor="mm")
    return c

base = landing()
base.convert("RGB").save(os.path.join(HERE, "..", "preview_landing.png"))
settings(base).convert("RGB").save(os.path.join(HERE, "..", "preview_settings.png"))
print("ok")
