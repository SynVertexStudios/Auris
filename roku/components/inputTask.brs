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
Sub Init()
    m.top.functionName = "listenInput"
End Sub

function ListenInput()
    port=createobject("romessageport")
    InputObject=createobject("roInput")
    InputObject.setmessageport(port)

    while true
      msg=port.waitmessage(500)
      if type(msg)="roInputEvent" then
        print "INPUT EVENT!"
        if msg.isInput()
            inputData = msg.getInfo()

            deeplink = Invalid

            if inputData <> Invalid
                deeplink = {
                    u: checkURL(inputData)
                    t: check("v", inputData.t)
                    a: check("", inputData.a)
                    videoName: check(tr("Unknown Video"), inputData.videoName)
                    albumName: check("", inputData.albumName)
                    songName: check(tr("Unknown Song"), inputData.songName)
                    artistName: check(tr("Unknown Artist"), inputData.artistName)
                    albumArt: check("", inputData.albumArt)
                    songFormat: check("", inputData.songFormat)
                    origFormat: check("", inputData.origFormat) ' NOVO AQUI
                    lyricsUrl: check("", inputData.lyricsUrl) ' NOVO: letras (LRC ou texto puro)
                    videoFormat: check("", inputData.videoFormat)
                    videoSubs: check("", inputData.videoSubs)
                    timeOffset: strToInt(inputData.timeOffset)
                    duration: strToInt(inputData.duration)
                    enqueue: strToBool(inputData.enqueue)
                    holdQueue: strToBool(inputData.holdQueue)
                    isLive: strToBool(inputData.isLive)
                    start: strToInt(inputData.start)
                    p: strToInt(inputData.p)
                }
            end if

            print "got input deeplink= "; deeplink
            m.top.inputData = deeplink

        end if
      end if
    end while
end function

Function checkURL(args)
    if args.u <> Invalid
        return args.u
    elseif args.contentid <> Invalid
        return args.contentId
    end if
        return Invalid
end function

Function check(placeholder, value)
    if value <> Invalid and value <> ""
        return value
    else
        return placeholder
    endif
end function

Function strToInt(value)
    if value <> Invalid and value <> ""
        iValue = StrToI(value)
        return iValue
    else
        return Invalid
    endif
end function

Function strToBool(value)
    if value <> Invalid and value <> ""
        fString = LCase(value)
        if fString = "true"
            return true
        else
            return false
        endif
    else
        return Invalid
    endif
end function