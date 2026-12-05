# Aurora Glass para o canal (fork do Media Assistant)

Tela de áudio nova (tema azul Aurora Glass) + `start` e seek absoluto. **Não foi testado numa Roku** (veja "Verifique primeiro").

## O que mudou
- `components/mediaplayer.xml` e `.brs`: nova tela de áudio (card de vidro, capa com moldura arredondada à esquerda, álbum/música/artista/status ao lado, barra ondulada embaixo, etiqueta de formato). Landing page, vídeo e diálogos continuam como estavam.
- `components/GlassPill.xml` e `.brs` (novo): pílula de vidro que se ajusta ao texto.
- `source/main.brs` e `components/inputTask.brs`: aceitam `start` e `p`.
- `images/ag_*`: gráficos do tema (gerados por `tools/gen_assets.py`; mude a paleta lá e rode de novo).

## Como aplicar no seu fork
1. Copie `components/`, `source/` e `images/` por cima do fork (mesmas pastas). Não precisa mexer no `manifest`.
2. Compacte o **conteúdo** do fork em um .zip (com o `manifest` na raiz) e instale por `http://IP_DA_ROKU` (modo desenvolvedor). O ID do canal é `dev`.
3. Teste (troque IP e URLs; todas as URLs precisam estar codificadas):

```
# toca já a partir dos 60 s
curl -d '' "http://IP_DA_ROKU:8060/launch/dev?u=URL_CODIFICADA&t=a&songFormat=mp3&songName=Aurora&artistName=Luna%20Vega&albumName=Midnight%20Echoes&albumArt=URL_DA_CAPA&duration=222&start=60"

# seek absoluto (segundos) com a música já tocando
curl -d '' "http://IP_DA_ROKU:8060/input?a=seek&p=120"
```

## Novos parâmetros
- `start=<segundos>`: posição inicial (ContentNode `playStart`).
- `a=seek&p=<segundos>`: seek absoluto via `/input`.
Os dois só funcionam se o stream for "seekable" (servidor com Range; FLAC/MP3 crus sim; AAC transcodificado em chunks pode ignorar).

## Verifique primeiro (partes que dependem do aparelho)
1. **Onda recortada pelo progresso** (`clippingRect` em `WaveActiveClip`). Se a onda ativa aparecer inteira ou sumir, é aqui.
2. **Onda andando** (nó `Animation` com 3 interpoladores).
3. **Pílulas** (`callFunc("setText")` mede o texto e devolve a largura).
4. **Capa sem vazar nos cantos** e **brilho ambiente** (`loadWidth/loadHeight` no `Bg`; se ficar estranho, desligue "Album Art Background" nas configurações).
5. Títulos longos rolando (`ScrollingLabel` com `maxWidth`).

## Licença
O fork continua sob Apache-2.0: mantenha o `LICENSE`, os avisos de copyright (inclua o seu em `about.xml`) e registre que modificou o projeto. Troque nome e logo "Media Assistant" (`images/logo.png`, textos da landing page e do `about.xml`).

## Prévias
`preview_playing.png` e `preview_paused.png` são **aproximações** feitas por script (fonte Inter, não a M PLUS Rounded do canal). A Roku real pode diferir.
