# Auris Roku Channel

Canal Roku do **Auris**, um player de música que recebe streams de áudio via Deep Links (ECP) do aplicativo Auris para Android.

## Aviso de fork

Este projeto é um **fork** do [Media Assistant](https://github.com/MedievalApple/Media-Assistant) criado por Joseph Friend (Medieval Apple), originalmente licenciado sob a Apache License 2.0.

**Modificações feitas neste fork:**
- Nova interface "Aurora Glass" (layout, barra ondulada, pílulas de vidro)
- Suporte a letras sincronizadas (LRC) e texto puro
- Transcodificação forçada para AAC no lado do Android
- Correções de reprodução e tratamento de erros
- Remoção de referências à marca "Media Assistant"

## Licença

Este projeto é distribuído sob a **Apache License 2.0**. Veja o arquivo [LICENSE](LICENSE) para o texto completo.

O código original do Media Assistant também está sob Apache 2.0. Consulte o repositório original para mais detalhes.

## Créditos de terceiros

- **Media Assistant** — Joseph Friend (Medieval Apple) — Apache 2.0
- **Fonte M PLUS Rounded 1c** — Coji Morishita (M+ Fonts Project) — SIL Open Font License 1.1

## Instalação (sideload)

1. Ative o modo desenvolvedor na Roku.
2. Faça o upload do `.zip` do canal via `http://IP_DA_ROKU`.
3. No app Auris para Android, aponte o ID do canal para `dev`.

## Uso

O canal recebe comandos ECP do app Android (`/launch/782875`, `/input`, parâmetros `u`, `t=a`, `songFormat`, `enqueue`, `lyricsUrl`, etc.).

## Estrutura

- `source/` — ponto de entrada
- `components/` — cenas e diálogos (SceneGraph)
- `images/` — assets visuais
- `manifest` — metadados do canal