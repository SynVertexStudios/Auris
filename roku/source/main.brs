sub Main(args as Dynamic)
    print "[AURIS] Main iniciou"
    
    screen = CreateObject("roScreen", true)
    screen.Clear(&h000000FF)
    
    fontRegistry = CreateObject("roFontRegistry")
    bigFont = fontRegistry.GetDefaultFont(36, true, false)
    smallFont = fontRegistry.GetDefaultFont(20, false, false)
    
    port = CreateObject("roMessagePort")
    
    audio = CreateObject("roAudioPlayer")
    audio.SetMessagePort(port)
    
    input = CreateObject("roInput")
    input.SetMessagePort(port)
    
    drawStatus(screen, bigFont, smallFont, "Auris Receiver", "Aguardando...", &hFFFFFFFF)
    
    ' Se veio URL no launch, toca
    if args <> invalid and args.url <> invalid
        print "[AURIS] launch url: "; args.url
        playUrl(audio, screen, bigFont, smallFont, args.url)
    end if
    
    while true
        msg = wait(1000, port)
        if msg <> invalid then
            msgType = type(msg)
            
            if msgType = "roInputEvent" then
                if msg.IsInput() then
                    info = msg.GetInfo()
                    print "[AURIS] input: "; info
                    if info <> invalid and info.url <> invalid then
                        playUrl(audio, screen, bigFont, smallFont, info.url)
                    end if
                end if
                
            else if msgType = "roAudioPlayerEvent" then
                if msg.IsStatusMessage() then
                    status = msg.GetStatusMessage()
                    print "[AURIS] audio status: "; status
                    if status = "started" then
                        drawStatus(screen, bigFont, smallFont, "Tocando", "", &hFFFFFFFF)
                    else if status = "finished" or status = "partial" then
                        drawStatus(screen, bigFont, smallFont, "Finalizado", "", &hFFFFFFFF)
                    else if status = "error" then
                        drawStatus(screen, bigFont, smallFont, "Erro no audio", "", &hFFFF0000)
                    end if
                end if
            end if
        end if
    end while
end sub

sub playUrl(audio as Object, screen as Object, bigFont as Object, smallFont as Object, url as String)
    print "[AURIS] playUrl: "; url
    drawStatus(screen, bigFont, smallFont, "Carregando...", url, &hFFFFFFFF)
    
    audio.Stop()
    
    song = {
        Url: url
        Title: "Auris Track"
        ContentType: "audio/mpeg"
    }
    audio.AddContent(song)
    audio.Play()
end sub

sub drawStatus(screen as Object, bigFont as Object, smallFont as Object, line1 as String, line2 as String, color as Integer)
    screen.Clear(&h000000FF)
    screen.DrawText(line1, 50, 50, color, bigFont)
    if line2 <> "" then
        screen.DrawText(line2, 50, 120, &hFFFFFFFF, smallFont)
    end if
    screen.SwapBuffers()
end sub