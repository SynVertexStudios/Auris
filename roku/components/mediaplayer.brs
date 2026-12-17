' -----------------------------------------------------------------------------
' Auris Roku Channel — modified file
'
' This file was modified from the original "Media Assistant" source:
'   Copyright 2025 Joseph Friend (Medieval Apple)
'   Licensed under the Apache License, Version 2.0
'   https://github.com/MedievalApple/Media-Assistant
'
' Modifications Copyright 2025 Goldensystem Studios
' Distributed under the Apache License, Version 2.0 (see LICENSE file).
' -----------------------------------------------------------------------------
sub init()
    m.top.backgroundURI = "pkg:/images/background.png"

    m.video = m.top.findNode("videoPlayer")
    m.debuglabel = m.top.findNode("infoRectangle")
    m.debugtext = m.top.findNode("infoLabel")
    m.videotime = m.top.findNode("CurTime")
    m.videototal = m.top.findNode("TotalTime")
    m.albumfade = m.top.findNode("AlbumFade")
    m.albumstate = m.top.findNode("state")
    m.audioui = m.top.findNode("AudioUI")
    m.sourcelogo = m.top.findNode("SourceLogo")

    m.bg = m.top.findNode("Bg")

    m.albumname = m.top.findNode("AlbumName")
    m.songname = m.top.findNode("SongName")
    m.artistname = m.top.findNode("ArtistName")
    m.albumart = m.top.findNode("AlbumArt")
    m.statepill = m.top.findNode("StatePill")
    m.formatpill = m.top.findNode("FormatPill")

    m.landingpage = m.top.findNode("LandingPage")

    ' --- Aurora Glass: painéis e estado salvo
    m.settingsPanel = m.top.findNode("settingsPanel")
    m.aboutPanel = m.top.findNode("aboutPanel")
    m.currentArt = ""
    m.currentAlbum = ""
    m.currentFormat = ""
    m.sourcelogo.visible = false

    ' --- Aurora Glass: barra ondulada
    m.waveInactiveClip = m.top.findNode("WaveInactiveClip")
    m.waveActiveClip = m.top.findNode("WaveActiveClip")
    m.waveLiveClip = m.top.findNode("WaveLiveClip")
    m.thumb = m.top.findNode("Thumb")
    m.waveAnim = m.top.findNode("WaveAnim")

    m.barX = 128
    m.barY = 530
    m.barWidth = 1024
    m.barHeight = 36
    m.progressWidth = 0
    m.isLiveMode = false
    m.statusKind = ""

    m.defaultCover = "pkg:/images/ag_cover_default.png"
    m.radioCover = "pkg:/images/ag_cover_radio.png"

    ' Recortes fixos (clippingRect em coordenadas da cena: os grupos ficam em [0,0])
    barRect = { x: m.barX, y: m.barY, width: m.barWidth, height: m.barHeight }
    m.waveInactiveClip.clippingRect = barRect
    m.waveLiveClip.clippingRect = barRect
    InitLyrics()
    SetProgress(0)
    Relayout()

    m.InputTask=createObject("roSgNode","inputTask")
    m.InputTask.observefield("inputData","handleInputEvent")
    m.InputTask.control="RUN"

    m.settingsPanel.observeField("changed", "onSettingChanged")
    m.settingsPanel.observeField("action", "onSettingsAction")
    m.settingsPanel.observeField("closed", "onPanelClosed")
    m.aboutPanel.observeField("closed", "onAboutClosed")

    SetupLanding()

    m.video.observeField("state", "controlvideoplay")
    m.video.observeField("position", "trackvideoprogress")

    m.top.SignalBeacon("AppLaunchComplete")

    handleDeepLink(m.global.deeplink)
end sub

Function handleDeepLink(deeplink as object)
    m.overrideControls = false

    m.parsedDeeplink = Invalid
    m.queuedDeeplink = Invalid

    m.queueError = false

    m.seek = 0
    m.noSeeking = false

    if deeplink = Invalid
        m.debugtext.text = tr("Deeplink Error: An internal error has occurred while processing that Deeplink!")
        m.debuglabel.visible = true
        m.debuglabel.setFocus(true)
    elseif deeplink.t = "v" and deeplink.u <> Invalid and deeplink.u <> ""
        m.debuglabel.visible = false
        m.landingpage.visible = false
        m.parsedDeeplink = deeplink
        playvideo()
        m.debugtext.text = m.parsedDeeplink.u
    elseif deeplink.t = "a" and deeplink.u <> Invalid and deeplink.u <> ""
        m.debuglabel.visible = false
        m.landingpage.visible = false
        m.sourcelogo.visible = false
        m.audioui.visible = true
        m.parsedDeeplink = deeplink
        playaudio()
        m.debugtext.text = m.parsedDeeplink.u
    else
        if deeplink.t = "m"
            m.debugtext.text = tr("Media Type Error: Metadata can only be used if media is already playing")
            m.debuglabel.visible = true
        else if deeplink.a <> ""
            m.debugtext.text = tr("Action Error: Actions can only be used if media is already playing")
            m.debuglabel.visible = true
        elseif deeplink.enqueue = true
            m.debugtext.text = tr("Media Queue Error: There was an issue processing the queued media")
            m.debuglabel.visible = true
            m.queueError = true
        elseif deeplink.u = ""
            m.debugtext.text = tr("Media URL Error: There was no media URL provided")
            m.debuglabel.visible = true
        elseif deeplink.u = Invalid
            ' This is what shows the Landing Page (agora ela já explica tudo; sem barra de aviso)
            m.debuglabel.visible = false
        elseif deeplink.t <> Invalid and deeplink.u <> Invalid
            m.debugtext.text = tr("Media Type Error: The Media Type provided is unknown")
            m.debuglabel.visible = true
        else
            m.debugtext.text = tr("Deeplink Error: The request didn't contain valid data")
            m.debuglabel.visible = true
        end if
        if (deeplink.u = Invalid and deeplink.a = "" and deeplink.t <> "m")
            m.top.setFocus(true)
        else
            m.debuglabel.setFocus(true)
        end if
    end if
end Function

sub handleInputEvent(msg)
    ? "in handleInputEvent()"
    if type(msg) = "roSGNodeEvent" and msg.getField() = "inputData"
        deeplink = msg.getData()
        if deeplink <> invalid
            if (deeplink.enqueue = true)
                m.queuedDeeplink = deeplink
            elseif (deeplink.t = "m" and m.audioui.visible = true)
                if (deeplink.u = Invalid or deeplink.u = "")
                    updateMetadata(deeplink)
                else
                    if (deeplink.u <> Invalid and deeplink.u <> "")
                        deeplink.t = "a"
                        handleDeepLink(deeplink)
                    end if
                end if
            elseif (deeplink.a = "s")
                if (m.queuedDeeplink <> Invalid)
                        m.video.control = "stop"
                        handleDeepLink(m.queuedDeeplink)
                end if
            elseif (deeplink.a = "seek")
                ' NOVO: /input?a=seek&p=<segundos>  (seek absoluto, sem precisar reenviar a música)
                seekToSeconds(deeplink.p)
            elseif (deeplink.u <> Invalid and deeplink.u <> "")
                handleDeepLink(deeplink)
            end if
        end if
    end if
end sub

sub seekToSeconds(target)
    if target = Invalid then return
    state = m.video.state
    if (state = "playing" or state = "paused" or state = "buffering")
        duration = TrueDuration()
        if (duration > 0 and target > duration) then target = duration
        m.seek = target
        m.video.seek = target
        m.videotime.text = ConvertSec(target)
        if (duration > 0) then SetProgress(target / duration)
    end if
end sub

sub updateMetadata(deeplink)
    SetAlbumName(deeplink.albumName)
    m.songname.text = deeplink.songName
    m.artistname.text = deeplink.artistName
    
    ' NOVO: Lógica para exibir o nome real em vez do AAC
    fmtToDisplay = deeplink.songFormat
    if (deeplink.origFormat <> Invalid and deeplink.origFormat <> "")
        fmtToDisplay = deeplink.origFormat
    end if
    SetFormatPill(fmtToDisplay)

    if (deeplink.albumArt <> "")
        if (deeplink.albumArt = "default")
            m.albumart.uri = m.defaultCover
            SetBg("")
        else if (m.albumart.uri <> deeplink.albumArt)
            m.albumart.uri = deeplink.albumArt
            SetBg(deeplink.albumArt)
        end if
    end if
    if (deeplink.timeOffset <> Invalid)
        m.parsedDeeplink.timeOffset = deeplink.timeOffset
    end if
    if (deeplink.duration <> Invalid)
        m.parsedDeeplink.duration = deeplink.duration
    end if
    if (deeplink.isLive <> Invalid)
        m.parsedDeeplink.isLive = deeplink.isLive
    end if

    ' letras: se a URL mudou (ou chegou só agora), busca
    newLyricsUrl = LyricsUrlOf(deeplink)
    if (newLyricsUrl <> "" and newLyricsUrl <> m.lyricsUrl) then RequestLyrics(newLyricsUrl)
end sub

sub playaudio()
    audiocontent = createObject("RoSGNode", "ContentNode")

    audiocontent.url = m.parsedDeeplink.u
    audiocontent.streamformat = m.parsedDeeplink.songFormat

    if (m.parsedDeeplink.start <> Invalid and m.parsedDeeplink.start > 0)
        audiocontent.playStart = m.parsedDeeplink.start
    end if

    m.video.content = audiocontent

    SetAlbumName(m.parsedDeeplink.albumName)
    m.songname.text = m.parsedDeeplink.songName
    m.artistname.text = m.parsedDeeplink.artistName
    
    ' NOVO: Lógica para exibir o nome real em vez do AAC
    fmtToDisplay = m.parsedDeeplink.songFormat
    if (m.parsedDeeplink.origFormat <> Invalid and m.parsedDeeplink.origFormat <> "")
        fmtToDisplay = m.parsedDeeplink.origFormat
    end if
    SetFormatPill(fmtToDisplay)

    if (m.parsedDeeplink.albumArt <> "")
        m.albumart.uri = m.parsedDeeplink.albumArt
        SetBg(m.parsedDeeplink.albumArt)
    else
        m.albumart.uri = m.defaultCover
        SetBg("")
    end if

    SetBarLive(false)
    SetProgress(0)
    m.albumfade.visible = false
    if (m.parsedDeeplink.start <> Invalid and m.parsedDeeplink.start > 0)
        m.videotime.text = ConvertSec(m.parsedDeeplink.start)
    else
        m.videotime.text = ConvertSec(0)
    end if
    if (m.parsedDeeplink.duration <> Invalid and m.parsedDeeplink.duration > 0)
        m.videototal.text = ConvertSec(m.parsedDeeplink.duration)
    else
        m.videototal.text = ConvertSec(0)
    end if
    SetStatus("buffering")

    m.video.enableTrickPlay = false
    m.overrideControls = true

    m.video.control = "play"
    if (GetSettings("screenSaver", "false") = True)
        m.video.disableScreenSaver = false
    else
        m.video.disableScreenSaver = true
    end if
    m.video.visible = false
    m.video.setFocus(true)

    ' Letras: começa no Caso A (tela de sempre) e só muda se a letra chegar e for válida
    RequestLyrics(LyricsUrlOf(m.parsedDeeplink))
end sub

' Brilho ambiente: capa reduzida (loadWidth/loadHeight no XML) esticada atrás do card
sub SetBg(uri As String)
    m.currentArt = uri
    if (GetSettings("artBg", true) = True and uri <> "")
        m.bg.visible = true
        m.bg.uri = uri
    else
        m.bg.visible = false
    end if
end sub

sub SetAlbumName(albumName As String)
    m.currentAlbum = albumName
    if (GetSettings("albumName", true) = True and albumName <> "")
        m.albumname.callFunc("setText", albumName)
    else
        m.albumname.callFunc("setText", "")
    end if
    Relayout()
end sub

' Etiqueta de formato no centro, entre os tempos (como o Auris faz)
sub SetFormatPill(fmt as String)
    m.currentFormat = fmt
    label = FormatLabel(fmt)
    if (GetSettings("formatBadge", true) = False) then label = ""
    w = m.formatpill.callFunc("setText", label)
    if (w > 0)
        m.formatpill.translation = [Int(640 - (w / 2)), 576]
    end if
end sub

function FormatLabel(fmt as String) as String
    f = LCase(fmt)
    if (f = "") then return ""
    if (f = "mp3") then return "MP3"
    if (f = "aac") then return "AAC"
    if (f = "flac") then return "FLAC"
    if (f = "mp4" or f = "m4a") then return "M4A"
    if (f = "wav") then return "WAV"
    return UCase(f)
end function

' "playing" | "paused" | "buffering" | "live" | ""
sub SetStatus(kind as String)
    if (kind = m.statusKind) then return
    m.statusKind = kind
    if (kind = "playing")
        m.statepill.accent = true
        m.statepill.callFunc("setText", tr("Playing"))
    elseif (kind = "live")
        m.statepill.accent = true
        m.statepill.callFunc("setText", tr("Live"))
    elseif (kind = "paused")
        m.statepill.accent = false
        m.statepill.callFunc("setText", tr("Paused"))
    elseif (kind = "buffering")
        m.statepill.accent = false
        m.statepill.callFunc("setText", tr("Buffering"))
    else
        m.statepill.callFunc("setText", "")
    end if
    Relayout()
end sub

' Empilha álbum / título / artista / status e centraliza na altura da capa (y 120..480)
sub Relayout()
    ' Casos B/C (letras): artista e álbum somem, o título sobe e o estado vai para cima dele
    if (m.lyricsMode <> "none")
        m.albumname.visible = false
        m.artistname.visible = false
        m.songname.translation = [540, 150]
        if (m.statepill.visible) then m.statepill.translation = [540, 108]
        return
    end if

    blocks = []
    if (m.albumname.visible) then blocks.push({ node: m.albumname, h: 36, gap: 18 })
    blocks.push({ node: m.songname, h: 58, gap: 4 })
    blocks.push({ node: m.artistname, h: 38, gap: 22 })
    if (m.statepill.visible) then blocks.push({ node: m.statepill, h: 36, gap: 0 })

    total = 0
    for each b in blocks
        total = total + b.h + b.gap
    end for
    total = total - blocks[blocks.count() - 1].gap

    y = 120 + Int((360 - total) / 2)
    for each b in blocks
        b.node.translation = [540, y]
        y = y + b.h + b.gap
    end for
end sub

' ---------------------------------------------------------------- barra ondulada

' fraction: 0..1. Recorta a onda ativa e move o marcador.
sub SetProgress(fraction as Dynamic)
    f = fraction * 1.0
    if (f < 0) then f = 0
    if (f > 1) then f = 1
    w = Int(f * m.barWidth)
    m.progressWidth = w
    ' largura 0 desligaria o recorte (mostraria a onda inteira), então escondemos o grupo
    if (w > 0)
        m.waveActiveClip.clippingRect = { x: m.barX, y: m.barY, width: w, height: m.barHeight }
    end if
    m.waveActiveClip.visible = (w > 0 and not m.isLiveMode)
    m.thumb.translation = [m.barX + w - 22, m.barY - 16]
end sub

sub SetBarLive(isLive as Boolean)
    if (m.isLiveMode = isLive) then return
    m.isLiveMode = isLive
    m.waveLiveClip.visible = isLive
    m.waveInactiveClip.visible = not isLive
    m.thumb.visible = not isLive
    if (isLive)
        m.waveActiveClip.visible = false
    else
        m.waveActiveClip.visible = (m.progressWidth > 0)
    end if
end sub

sub SetWave(running as Boolean)
    if (running and GetSettings("waveAnim", true) = False) then running = false
    if (running)
        if (m.waveAnim.state = "paused")
            m.waveAnim.control = "resume"
        else if (m.waveAnim.state <> "running")
            m.waveAnim.control = "start"
        end if
    else
        if (m.waveAnim.state = "running")
            m.waveAnim.control = "pause"
        end if
    end if
end sub

sub playvideo()
    videocontent = createObject("RoSGNode", "ContentNode")

    videocontent.title = m.parsedDeeplink.videoName
    videocontent.url = m.parsedDeeplink.u
    videocontent.streamformat = m.parsedDeeplink.videoFormat

    videocontent.subtitletracks = [{
        Language: "en-US",
        Description: "Subtitles",
        TrackName: m.parsedDeeplink.videoSubs
    }]

    m.video.content = videocontent

    m.video.enableTrickPlay = true
    m.video.trickPlayBar.filledBarBlendColor = "#38BDF8"

    m.video.control = "play"
    m.video.visible = true
    m.video.setFocus(true)
end sub

sub trackvideoprogress()
    if (m.lyricsMode = "synced")
        TRY
            UpdateLyricsSync(CurrentLyricPos())
        CATCH e
            print("lyrics sync failed")
        END TRY
    end if

    TRY
        if (m.video.state = "playing" or m.video.state = "paused")
            if (m.parsedDeeplink.isLive = true and m.parsedDeeplink.isLive <> Invalid)
                SetLive()
            else
                ' REGRA DE OURO: O Roku mente sobre a duração de streams AAC.
                ' A duração do celular (m.parsedDeeplink.duration) é a verdade absoluta.
                duration = m.parsedDeeplink.duration
                
                ' Se por algum motivo o celular não mandou (ou mandou 0), aí usa a do player
                if (duration = Invalid or duration <= 0)
                    duration = m.video.duration
                end if

                ' Se os dois forem inválidos, aí sim é Live de verdade
                if (duration = Invalid or duration <= 0)
                    SetLive()
                else
                    SetBarLive(false)
                    curTime = m.video.position

                    if (m.parsedDeeplink.timeOffset <> Invalid)
                        m.noSeeking = true
                        curTime = m.video.position + m.parsedDeeplink.timeOffset
                    else
                        m.noSeeking = false
                    end if

                    ' Se o player do Roku estiver tentando tocar além do que deveria
                    ' (porque ele achou que era um arquivo longo), trava no final
                    if (curTime > duration)
                        curTime = duration
                    end if

                    m.videototal.text = ConvertSec(duration)
                    SetProgress(curTime / duration)
                    m.videotime.text = ConvertSec(curTime)
                end if
            end if
        end if
    CATCH e
        print("Something failed during video progress track")
        SetLive()
    END TRY
end sub

function ConvertSec(seconds as Dynamic) as String
    total = Int(seconds)
    if (total < 0) then total = 0
    h = total \ 3600
    mn = (total \ 60) mod 60
    s = total mod 60

    sStr = s.toStr()
    if (s < 10) then sStr = "0" + sStr

    if (h > 0)
        mStr = mn.toStr()
        if (mn < 10) then mStr = "0" + mStr
        return h.toStr() + ":" + mStr + ":" + sStr
    end if
    return mn.toStr() + ":" + sStr
end function

sub SetLive()
    m.noSeeking = true
    m.videototal.text = ""
    m.videotime.text = tr("Live")
    SetBarLive(true)
    if (m.albumart.uri = m.defaultCover)
        m.albumart.uri = m.radioCover
    end if
    SetStatus("live")
end sub

Function GetSettings(key As String, default) As Dynamic
     sec = CreateObject("roRegistrySection", "Settings")
     if sec.Exists(key)
        value = sec.Read(key)
        if (value = "true")
            return true
        elseif (value = "false")
            return false
        else
            return value
        end if
     end if
     ' padrões podem vir como texto ("true"/"false"); sempre devolvemos Boolean nesses casos
     if (type(default) = "String" or type(default) = "roString")
        if (default = "true") then return true
        if (default = "false") then return false
     end if
     return default
End Function

sub controlvideoplay()
    state = m.video.state
    if (state = "playing")
        m.albumfade.visible = false
        if (m.isLiveMode)
            SetStatus("live")
        else
            SetStatus("playing")
        end if
        SetWave(true)
    elseif (state = "paused")
        SetStatus("paused")
        SetWave(false)
    elseif (state = "buffering")
        SetStatus("buffering")
    elseif (state = "error")
        SetStatus("")
        SetWave(false)
        errMsg = m.video.errorMsg
        if (errMsg = Invalid) then errMsg = ""
        m.debugtext.text = tr("Playback Error") + ": " + errMsg
        m.debuglabel.visible = true
    end if
    if (state = "finished")
        print("FINISHED PLAYBACK PRINTING QUEUE")
        print(m.queuedDeeplink)
        if (m.queuedDeeplink <> Invalid)
            m.video.control = "stop"
            if (m.queuedDeeplink.holdQueue <> Invalid)
                ' Using deeplink before 2nd parse possibly improper?
                if (m.queuedDeeplink.holdQueue = true)
                    print("HOLDING QUEUE UNTILL SIGNAL")
                else
                    handleDeepLink(m.queuedDeeplink)
                end if
            else
                handleDeepLink(m.queuedDeeplink)
            end if
        else
            SetStatus("")
            SetWave(false)
        end if
        ' m.video.visible = false
    end if
end sub

function onKeyEvent(key as String, press as Boolean) as Boolean
    if press then
        if (m.overrideControls = true)
            if (m.lyricsMode = "plain")
                if (key = "up")
                    ScrollLyrics(-1)
                    return true
                else if (key = "down")
                    ScrollLyrics(1)
                    return true
                end if
            end if
            if key = "play"
                if (m.video.state = "playing")
                    m.video.control = "pause"
                    m.albumstate.uri = "pkg:/images/pause.png"
                    m.albumfade.visible = true
                    m.seek = m.video.position
                    m.video.disableScreenSaver = false
                elseif (m.video.state = "paused")
                    m.video.control = "resume"
                    m.seek = m.video.position
                    if (GetSettings("screenSaver", "false") = True)
                        m.video.disableScreenSaver = false
                    else
                        m.video.disableScreenSaver = true
                    end if
                endif
            endif
            if key = "replay" and m.noSeeking = false
                m.video.control = "play"
                m.seek = m.video.position
            endif
            if key = "fastforward" and m.noSeeking = false
                m.albumstate.uri = "pkg:/images/FF.png"
                m.albumfade.visible = true
                if (m.video.state = "playing")
                    m.seek = m.video.position
                    m.video.control = "pause"
                endif
                if(m.seek + 10 < TrueDuration())
                    m.seek = m.seek + 10
                else
                    m.seek = TrueDuration()
                endif
                m.videotime.text = ConvertSec(m.seek)
                if (TrueDuration() > 0) then SetProgress(m.seek / TrueDuration())
                m.video.seek = m.seek
            endif
            if key = "rewind" and m.noSeeking = false
                m.albumstate.uri = "pkg:/images/RW.png"
                m.albumfade.visible = true
                if (m.video.state = "playing")
                    m.seek = m.video.position
                    m.video.control = "pause"
                endif
                if(m.seek - 10 > 10)
                    m.seek = m.seek - 10
                else
                    m.seek = 0
                endif
                m.videotime.text = ConvertSec(m.seek)
                if (TrueDuration() > 0) then SetProgress(m.seek / TrueDuration())
                m.video.seek = m.seek
            endif
            if key = "OK"
                openSettings()
            end if
        elseif (m.landingpage.visible = true and key = "OK")
            openSettings()
        else
            if key = "back"
                if (m.video.state = "playing")
                    m.video.control = "stop"
                    ' m.video.visible = false
                End
                    return true
                end if
            end if
        endif
    end if

    return false
end function

' ================================================================ Aurora Glass: tela inicial, painéis, utilidades

' Duração "verdadeira": a que o celular mandou (o Roku erra em streams AAC) ou, na falta dela, a do player.
function TrueDuration() as Dynamic
    if (m.parsedDeeplink <> Invalid and m.parsedDeeplink.duration <> Invalid and m.parsedDeeplink.duration > 0)
        return m.parsedDeeplink.duration
    end if
    d = m.video.duration
    if (d = Invalid) then return 0
    return d
end function

sub SetupLanding()
    ' Nome do app do celular citado no passo 1. Troque se quiser.
    m.phoneApp = "Auris"

    m.landingLogo = m.top.findNode("LandingLogo")
    m.landingLogo.observeField("loadStatus", "onLandingLogoLoaded")

    m.top.findNode("LandingTitle").text = tr("Ready to play")
    m.top.findNode("LandingSub").text = tr("Your phone and this TV need to be on the same Wi-Fi network.")
    m.top.findNode("Step1Text").text = Substitute(tr("Open ^0 on your phone"), m.phoneApp)
    m.top.findNode("Step2Text").text = tr("Tap the cast button and choose this TV")
    m.top.findNode("Step3Text").text = tr("Pick a song and enjoy")
    m.top.findNode("LandingHint").text = tr("Settings")
    m.top.findNode("LandingDevice").text = DeviceLine()

    pill = m.top.findNode("LandingPill")
    pill.accent = true
    w = pill.callFunc("setText", tr("Waiting for connection"))
    pill.translation = [Int(972 - (w / 2)), 506]
end sub

' Ajusta o logo ao espaço (320x56) sem distorcer
sub onLandingLogoLoaded()
    if (m.landingLogo.loadStatus = "ready")
        bw = m.landingLogo.bitmapWidth
        bh = m.landingLogo.bitmapHeight
        if (bw > 0 and bh > 0)
            sc = 320 / bw
            if ((56 / bh) < sc) then sc = 56 / bh
            m.landingLogo.width = Int(bw * sc)
            m.landingLogo.height = Int(bh * sc)
        end if
    end if
end sub

' "Esta TV: Sala - 192.168.0.20" (o nome é o mesmo que o app mostra na lista)
function DeviceLine() as String
    name = ""
    ip = ""
    try
        di = CreateObject("roDeviceInfo")
        name = di.GetFriendlyName()
        addrs = di.GetIPAddrs()
        for each k in addrs
            if (ip = "") then ip = addrs[k]
        end for
    catch e
        print("DeviceLine failed")
    end try
    if (name = Invalid) then name = ""
    if (name = "" and ip = "") then return ""
    if (ip = "") then return Substitute(tr("This TV: ^0"), name)
    if (name = "") then return Substitute(tr("This TV: ^0"), ip)
    return Substitute(tr("This TV: ^0 - ^1"), name, ip)
end function

sub openSettings()
    m.settingsPanel.callFunc("open")
end sub

' Aplica na hora o que foi mexido nas configurações
sub onSettingChanged(msg)
    d = msg.getData()
    if (d = Invalid) then return
    k = d.key
    if (k = "artBg") then SetBg(m.currentArt)
    if (k = "albumName") then SetAlbumName(m.currentAlbum)
    if (k = "formatBadge") then SetFormatPill(m.currentFormat)
    if (k = "waveAnim")
        if (GetSettings("waveAnim", true) = False)
            SetWave(false)
        else if (m.video.state = "playing")
            SetWave(true)
        end if
    end if
    if (k = "screenSaver" and m.overrideControls = true and m.video.state = "playing")
        m.video.disableScreenSaver = not (GetSettings("screenSaver", false) = True)
    end if
end sub

sub onSettingsAction(msg)
    if (msg.getData() = "about")
        m.settingsPanel.visible = false
        m.aboutPanel.callFunc("open")
    end if
end sub

sub onAboutClosed()
    ' o "Sobre" abre a partir das configurações: volta para elas
    m.settingsPanel.callFunc("open")
end sub

sub onPanelClosed()
    restoreFocus()
end sub

sub restoreFocus()
    if (m.overrideControls = true or m.video.visible = true)
        FocusPlayer()
    elseif (m.landingpage.visible = true)
        m.top.setFocus(true)
    else
        m.debuglabel.setFocus(true)
    end if
end sub

' ================================================================ LETRAS (lyricsUrl)
'
' Caso A: sem letra / erro de rede  -> a tela fica exatamente como antes (m.lyricsMode = "none")
' Caso B: letra sincronizada (LRC)  -> m.lyricsMode = "synced": cards rolam sozinhos com a música
' Caso C: letra em texto puro       -> m.lyricsMode = "plain":  rolagem manual com Cima/Baixo

sub InitLyrics()
    m.lyricsMode = "none"
    m.lyrics = Invalid        ' { mode, lines: [ { t: segundos, s: texto } ] }
    m.lyricsCursor = 0        ' synced: índice da linha atual (-1 = antes da 1ª) | plain: índice da linha do topo
    m.lyricsAnchor = 3        ' slot em que o cursor aparece (synced = 3, centro | plain = 1, topo)
    m.lyricsToken = 0
    m.lyricsUrl = ""
    m.lyricsCacheUrl = ""
    m.lyricsCache = Invalid
    m.lyricsTask = Invalid
    m.lyricsLead = 0.2        ' mostra a linha 0,2 s antes (compensa a animação)
    m.lyricSlotH = 62         ' altura do card (56) + espaço (6)

    m.lyricViewport = m.top.findNode("LyricsViewport")
    m.lyricList = m.top.findNode("LyricsList")
    m.lyricScroll = m.top.findNode("LyricsScroll")
    m.lyricThumb = m.top.findNode("LyricThumb")
    m.lyricHint = m.top.findNode("LyricsHint")
    m.lyricTimer = m.top.findNode("LyricTimer")
    m.lyricAnim = m.top.findNode("LyricAnim")
    m.lyricInterp = m.top.findNode("LyricInterp")

    m.lyricViewport.clippingRect = { x: 540, y: 214, width: 612, height: 308 }
    m.lyricTimer.observeField("fire", "onLyricTimer")

    m.lyricSlots = []
    for k = 0 to 6
        m.lyricSlots.push({
            group: m.top.findNode("LyricSlot" + k.toStr()),
            bg: m.top.findNode("LyricBg" + k.toStr()),
            txt: m.top.findNode("LyricTxt" + k.toStr()),
            active: false
        })
    end for
end sub

function LyricsUrlOf(dl as Object) as String
    if (dl <> Invalid)
        if (dl.lyricsUrl <> Invalid and dl.lyricsUrl <> "") then return dl.lyricsUrl
    end if
    return ""
end function

' Sempre volta ao Caso A primeiro; só muda se a letra chegar e for válida.
sub RequestLyrics(url as String)
    m.lyricsToken = m.lyricsToken + 1

    ' mesma música tocando de novo (repetir faixa): reaproveita sem baixar
    if (url <> "" and url = m.lyricsCacheUrl and m.lyricsCache <> Invalid)
        m.lyricsUrl = url
        EnterLyricsMode(m.lyricsCache)
        return
    end if

    ExitLyricsMode()
    m.lyricsUrl = url
    if (url = "") then return

    if (m.lyricsTask <> Invalid)
        m.lyricsTask.unobserveField("result")
        m.lyricsTask.control = "STOP"
    end if
    task = CreateObject("roSGNode", "LyricsTask")
    task.token = m.lyricsToken
    task.url = url
    task.observeField("result", "onLyricsResult")
    m.lyricsTask = task
    task.control = "RUN"
end sub

sub onLyricsResult(msg)
    r = msg.getData()
    if (r = Invalid) then return
    if (r.token <> m.lyricsToken) then return   ' resposta de uma música que já passou
    if (r.ok <> true) then return               ' falha de rede/HTTP: fica no Caso A

    TRY
        parsed = ParseLyrics(r.text)
    CATCH e
        print("lyrics parse failed")
        return
    END TRY
    if (parsed.mode = "none") then return       ' arquivo vazio/ilegível: Caso A

    m.lyricsCacheUrl = m.lyricsUrl
    m.lyricsCache = parsed
    EnterLyricsMode(parsed)
end sub

' Lê o texto e decide: LRC ([mm:ss.xx]) = sincronizada; senão texto puro.
function ParseLyrics(raw as String) as Object
    result = { mode: "none", lines: [] }
    if (raw = "") then return result

    text = raw
    if (Len(text) > 0 and Asc(Left(text, 1)) = 65279) then text = Mid(text, 2) ' tira o BOM
    text = CreateObject("roRegex", "\r\n|\r", "").ReplaceAll(text, chr(10))

    reStamp = CreateObject("roRegex", "\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]", "")
    reLine = CreateObject("roRegex", "^((?:\s*\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?\])+)\s*(.*)$", "")
    reMeta = CreateObject("roRegex", "^\[[A-Za-z]+:[^\]]*\]$", "")
    reOffset = CreateObject("roRegex", "^\[offset:\s*([+-]?\d+)\s*\]$", "i")
    reWord = CreateObject("roRegex", "<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>", "")

    synced = []
    plain = []
    offsetSec = 0.0

    for each rawLine in text.Split(chr(10))
        line = rawLine.Trim()
        if (reOffset.IsMatch(line))
            offsetSec = Val(reOffset.Match(line)[1]) / 1000
        else if (reLine.IsMatch(line))
            parts = reLine.Match(line)
            body = reWord.ReplaceAll(parts[2], "").Trim()
            ' uma linha pode ter vários tempos: [00:10.00][01:20.00]Refrão
            for each st in reStamp.MatchAll(parts[1])
                t = Val(st[1]) * 60 + Val(st[2])
                if (st.count() > 3)
                    if (st[3] <> Invalid and st[3] <> "") then t = t + Val("0." + st[3])
                end if
                synced.push({ t: t, s: body })
            end for
        else if (reMeta.IsMatch(line))
            ' [ar:..] [ti:..] [al:..] etc.: ignora
        else
            plain.push(line)
        end if
    end for

    if (synced.count() >= 2)
        for each ln in synced
            ln.t = ln.t - offsetSec
            if (ln.t < 0) then ln.t = 0
        end for
        synced.SortBy("t")
        if (synced.count() > 800) then synced = [] ' fora do normal: ignora
        if (synced.count() > 0)
            result.mode = "synced"
            result.lines = synced
        end if
        return result
    end if

    ' texto puro: tira brancos do começo/fim e junta parágrafos em branco repetidos
    lines = []
    lastBlank = true
    for each p in plain
        if (p = "")
            if (not lastBlank)
                lines.push({ t: -1, s: "" })
                lastBlank = true
            end if
        else
            lines.push({ t: -1, s: p })
            lastBlank = false
        end if
        if (lines.count() >= 600) then exit for
    end for
    while (lines.count() > 0 and lines[lines.count() - 1].s = "")
        lines.pop()
    end while

    if (lines.count() > 0)
        result.mode = "plain"
        result.lines = lines
    end if
    return result
end function

sub EnterLyricsMode(parsed as Object)
    m.lyrics = parsed
    m.lyricsMode = parsed.mode
    m.lyricTimer.control = "stop"
    m.lyricAnim.control = "stop"
    m.lyricList.translation = [0, 0]

    if (parsed.mode = "synced")
        m.lyricsAnchor = 3
        m.lyricsCursor = -1
        m.lyricHint.callFunc("setText", "")
        m.lyricScroll.visible = false
    else
        m.lyricsAnchor = 1
        m.lyricsCursor = 0
        hintW = m.lyricHint.callFunc("setText", tr("Up/Down to scroll"))
        m.lyricHint.translation = [1152 - hintW, 108]
        if (parsed.lines.count() <= 5) then m.lyricHint.callFunc("setText", "")
    end if

    m.lyricViewport.visible = true
    Relayout()
    RenderLyrics(0)

    if (parsed.mode = "synced")
        m.lyricTimer.control = "start"
        UpdateLyricsSync(CurrentLyricPos())
    else
        UpdateLyricScrollbar()
    end if

    ' texto puro: o foco vai para a cena para ela receber Cima/Baixo com certeza
    if (not m.settingsPanel.visible and not m.aboutPanel.visible) then FocusPlayer()
end sub

sub ExitLyricsMode()
    m.lyricTimer.control = "stop"
    m.lyricAnim.control = "stop"
    m.lyricList.translation = [0, 0]
    m.lyricViewport.visible = false
    m.lyricScroll.visible = false
    m.lyricHint.callFunc("setText", "")
    if (m.lyricsMode = "none") then return

    m.lyricsMode = "none"
    m.lyrics = Invalid
    m.artistname.visible = true
    SetAlbumName(m.currentAlbum) ' devolve a pílula do álbum (respeita a configuração) e refaz o layout
    if (not m.settingsPanel.visible and not m.aboutPanel.visible) then FocusPlayer()
end sub

sub FocusPlayer()
    if (m.lyricsMode = "plain")
        m.top.setFocus(true)
    else
        m.video.setFocus(true)
    end if
end sub

function LyricTextAt(idx as Integer) as Dynamic
    if (m.lyrics = Invalid) then return Invalid
    if (m.lyricsMode = "synced" and idx = -1) then return "..." ' antes da 1ª linha
    if (idx < 0 or idx >= m.lyrics.lines.count()) then return Invalid
    s = m.lyrics.lines[idx].s
    if (m.lyricsMode = "synced" and s = "") then return "..." ' pausa instrumental
    return s
end function

' dir: +1 = o conteúdo sobe uma linha, -1 = desce, 0 = sem animação
sub RenderLyrics(dir as Integer)
    synced = (m.lyricsMode = "synced")
    for k = 0 to 6
        slot = m.lyricSlots[k]
        txt = LyricTextAt(m.lyricsCursor + (k - m.lyricsAnchor))
        if (txt = Invalid)
            slot.group.visible = false
        else if (txt = "")
            slot.group.visible = false ' linha em branco do texto puro: só deixa o espaço
        else
            slot.group.visible = true
            slot.txt.text = txt

            isActive = (synced and k = m.lyricsAnchor)
            if (slot.active <> isActive)
                slot.active = isActive
                if (isActive)
                    slot.bg.uri = "pkg:/images/ag_lyric_card_active.png"
                    slot.txt.color = "0xFFFFFFFF"
                else
                    slot.bg.uri = "pkg:/images/ag_lyric_card.png"
                    slot.txt.color = "0xDCEBFFFF"
                end if
            end if

            op = 1.0
            if (synced)
                dist = Abs(k - m.lyricsAnchor)
                if (dist = 1)
                    op = 0.6
                else if (dist = 2)
                    op = 0.32
                else if (dist > 2)
                    op = 0.0
                end if
            end if
            slot.group.opacity = op
        end if
    end for

    if (dir <> 0)
        off = m.lyricSlotH * dir
        m.lyricList.translation = [0, off]
        m.lyricInterp.keyValue = [[0, off], [0, 0]]
        m.lyricAnim.control = "stop"
        m.lyricAnim.control = "start"
    end if
end sub

' ---- Caso B

function CurrentLyricPos() as Float
    p = m.video.position
    if (p = Invalid) then p = 0
    if (m.parsedDeeplink <> Invalid)
        if (m.parsedDeeplink.timeOffset <> Invalid) then p = p + m.parsedDeeplink.timeOffset
    end if
    return p * 1.0
end function

function FindLyricIndex(positionSeconds as Float) as Integer
    lo = 0
    hi = m.lyrics.lines.count() - 1
    ans = -1
    while (lo <= hi)
        middleIndex = Int((lo + hi) / 2)
        lyricLine = m.lyrics.lines[middleIndex]
        if (lyricLine.t <= positionSeconds)
            ans = middleIndex
            lo = middleIndex + 1
        else
            hi = middleIndex - 1
        end if
    end while
    return ans
end function

sub UpdateLyricsSync(positionSeconds as Dynamic)
    if (m.lyricsMode <> "synced" or m.lyrics = Invalid) then return
    idx = FindLyricIndex(positionSeconds + m.lyricsLead)
    if (idx = m.lyricsCursor) then return

    dir = 1
    if (idx < m.lyricsCursor) then dir = -1
    if (Abs(idx - m.lyricsCursor) > 1) then dir = 0 ' pulo grande (seek): sem animação
    m.lyricsCursor = idx
    RenderLyrics(dir)
end sub

sub onLyricTimer()
    if (m.lyricsMode <> "synced") then return
    TRY
        UpdateLyricsSync(CurrentLyricPos())
    CATCH e
        print("lyrics timer failed")
    END TRY
end sub

' ---- Caso C

sub ScrollLyrics(delta as Integer)
    if (m.lyrics = Invalid) then return
    maxCursor = m.lyrics.lines.count() - 5
    if (maxCursor < 0) then maxCursor = 0
    newCursor = m.lyricsCursor + delta
    if (newCursor < 0) then newCursor = 0
    if (newCursor > maxCursor) then newCursor = maxCursor
    if (newCursor = m.lyricsCursor) then return

    m.lyricsCursor = newCursor
    RenderLyrics(delta)
    UpdateLyricScrollbar()
end sub

sub UpdateLyricScrollbar()
    total = m.lyrics.lines.count()
    if (m.lyricsMode <> "plain" or total <= 5)
        m.lyricScroll.visible = false
        return
    end if
    m.lyricScroll.visible = true
    trackH = 308
    h = Int(trackH * 5 / total)
    if (h < 28) then h = 28
    maxCursor = total - 5
    y = 214 + Int((trackH - h) * m.lyricsCursor / maxCursor)
    m.lyricThumb.height = h
    m.lyricThumb.translation = [1166, y]
end sub
