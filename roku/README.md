# Aurora Glass – parte 2: tela inicial, configurações e sobre

Continuação da tela de áudio. **Não foi testado numa Roku** (só montei e gerei prévias por script).
Base: os SEUS arquivos (`mediaplayer_1.brs` etc.), então as correções de duração e o `origFormat` foram mantidos.

## O que mudou
- **Tela inicial** (nada conectado): card de vidro com seu logo, "Pronto para tocar", 3 passos, arte com moldura, etiqueta "Aguardando conexão" e o rodapé "Esta TV: nome - IP" (útil para adicionar a Roku manualmente no Auris). O QR code do Media Assistant saiu.
- **Configurações** (OK, tocando ou na tela inicial): painel de vidro com interruptores que **valem na hora** (antes só na próxima música). Novas opções: *mostrar formato do áudio* e *onda animada*. A linha *Sobre* abre a tela de licenças.
- **Sobre**: texto rolável com os avisos de licença (Apache-2.0 do Media Assistant e SIL OFL da fonte). Edite `ownNotice` em `AboutPanel.brs` para citar suas modificações.
- **Avisos/erros**: agora uma faixa de vidro no topo (antes uma barra preta embaixo).
- **Idiomas**: `locale/pt_BR/translations.ts` (todos os textos usam `tr()`).
- `TrueDuration()`: seek (`a=seek`) e FF/RW usam a duração do celular, igual à sua correção.

## Como aplicar
1. Copie `components/`, `images/` e `locale/` por cima do fork.
2. **Apague** `components/settings.xml`, `settings.brs`, `about.xml`, `about.brs` (substituídos por `SettingsPanel` e `AboutPanel`).
3. **Não** sobrescreva `source/main.brs` nem `components/inputTask.*`: continuam os seus.
4. Se já existir `locale/pt_BR/translations.ts` no fork, junte os dois arquivos.
5. Empacote e instale como antes.

## Ajustes que você provavelmente quer fazer
- `mediaplayer.brs` > `SetupLanding()`: `m.phoneApp = "Auris"` (nome citado no passo 1).
- `images/logo.png`: aparece no card da tela inicial (ajustado a 320x56 mantendo a proporção).
- Texto "Aurora Glass interface and Auris integration." em `AboutPanel.brs`.

## Verifique primeiro
1. Tela inicial: o rodapé mostra nome e IP? (`roDeviceInfo.GetFriendlyName/GetIPAddrs`; se a TV não suportar, a linha some.)
2. Configurações: OK abre, cima/baixo navega, OK liga/desliga e o efeito aparece na hora; Voltar fecha e devolve o controle (play/pause) ao player.
3. Sobre: abre pela linha *Sobre*, rola com cima/baixo, Voltar volta às configurações.
4. Logo: se o seu `logo.png` ficar pequeno/grande, mude 320 e 56 em `onLandingLogoLoaded()`.

## Pendente no Auris (não mexi)
Enviar `start=` na transferência e `a=seek&p=` no slider (o canal já aceita).

## Prévias
`preview_landing.png` e `preview_settings.png` são aproximações (fonte Inter, não a M PLUS Rounded). As anteriores continuam em `preview_playing.png` e `preview_paused.png`.
