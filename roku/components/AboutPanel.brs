sub init()
    m.top.visible = false
    m.body = m.top.findNode("body")
    m.top.findNode("title").text = tr("About")
    m.top.findNode("hint").text = tr("Up/Down to scroll  -  Back to close")
end sub

function open() as Void
    ai = CreateObject("roAppInfo")
    m.top.findNode("appInfo").text = ai.GetTitle() + "  v" + ai.GetVersion()
    m.body.text = buildText()
    m.top.visible = true
    m.body.setFocus(true)
end function

function buildText() as String
    nl = chr(10)

    ' Texto livre sobre as SUAS modificações. Edite aqui.
    ownNotice = tr("Aurora Glass interface and Auris integration.")

    t = tr("This channel is a modified version of Media Assistant.") + nl
    t = t + ownNotice + nl + nl

    t = t + "Media Assistant: Copyright 2025 Joseph Friend" + nl
    t = t + "https://github.com/MedievalApple/Media-Assistant" + nl + nl

    t = t + "Licensed under the Apache License, Version 2.0 (the " + chr(34) + "License" + chr(34) + "); you may not use this file except in compliance with the License. You may obtain a copy of the License at" + nl
    t = t + "http://www.apache.org/licenses/LICENSE-2.0" + nl + nl
    t = t + "Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on an " + chr(34) + "AS IS" + chr(34) + " BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the specific language governing permissions and limitations under the License." + nl + nl

    t = t + "M PLUS Rounded 1c" + nl
    t = t + "Designed by Coji Morishita, M+ Fonts Project" + nl
    t = t + "This Font Software is licensed under the SIL Open Font License, Version 1.1. This license is available with a FAQ at: https://openfontlicense.org"

    return t
end function

function onKeyEvent(key as String, press as Boolean) as Boolean
    if not press then return true
    if key = "back" or key = "OK"
        m.top.visible = false
        m.top.closed = true
    end if
    ' Cima/baixo são tratados pelo ScrollableText; o resto é consumido aqui
    return true
end function
