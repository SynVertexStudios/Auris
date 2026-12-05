sub init()
    m.top.visible = false
    m.index = 0

    m.top.findNode("title").text = tr("Settings")
    m.top.findNode("subtitle").text = tr("Changes apply right away.")
    m.top.findNode("hint").text = tr("OK to change  -  Back to close")

    ' chave do registro (seção "Settings"), título, descrição, padrão
    m.defs = [
        { key: "artBg", kind: "toggle", def: true, title: tr("Ambient glow"), desc: tr("Tint the background with the album art") },
        { key: "albumName", kind: "toggle", def: true, title: tr("Show album name"), desc: tr("Display the album above the song title") },
        { key: "formatBadge", kind: "toggle", def: true, title: tr("Show audio format"), desc: tr("FLAC, MP3 or AAC badge next to the time") },
        { key: "waveAnim", kind: "toggle", def: true, title: tr("Animated progress wave"), desc: tr("Turn off if the animation feels slow") },
        { key: "screenSaver", kind: "toggle", def: false, title: tr("Allow screen saver"), desc: tr("Let the TV dim while music plays") },
        { key: "about", kind: "button", def: false, title: tr("About"), desc: tr("Version, licenses and credits") }
    ]

    m.rows = []
    for i = 0 to m.defs.count() - 1
        row = m.top.findNode("row" + i.toStr())
        row.title = m.defs[i].title
        row.description = m.defs[i].desc
        row.kind = m.defs[i].kind
        m.rows.push(row)
    end for
end sub

function open() as Void
    for i = 0 to m.defs.count() - 1
        if m.defs[i].kind = "toggle"
            m.rows[i].checked = GetSetting(m.defs[i].key, m.defs[i].def)
        end if
    end for
    m.index = 0
    updateFocus()
    m.top.visible = true
    m.top.setFocus(true)
end function

sub updateFocus()
    for i = 0 to m.rows.count() - 1
        m.rows[i].focused = (i = m.index)
    end for
end sub

sub closePanel()
    m.top.visible = false
    m.top.closed = true
end sub

function onKeyEvent(key as String, press as Boolean) as Boolean
    if not press then return true

    if key = "up"
        if m.index > 0
            m.index = m.index - 1
            updateFocus()
        end if
    else if key = "down"
        if m.index < m.rows.count() - 1
            m.index = m.index + 1
            updateFocus()
        end if
    else if key = "OK"
        def = m.defs[m.index]
        if def.kind = "button"
            m.top.action = def.key
        else
            newValue = not m.rows[m.index].checked
            m.rows[m.index].checked = newValue
            SetSetting(def.key, newValue)
            m.top.changed = { key: def.key, value: newValue }
        end if
    else if key = "back"
        closePanel()
    end if

    ' consome todas as teclas enquanto a tela está aberta
    return true
end function

function GetSetting(key as String, default as Boolean) as Boolean
    sec = CreateObject("roRegistrySection", "Settings")
    if sec.Exists(key)
        return (sec.Read(key) = "true")
    end if
    return default
end function

sub SetSetting(key as String, value as Boolean)
    sec = CreateObject("roRegistrySection", "Settings")
    if value
        sec.Write(key, "true")
    else
        sec.Write(key, "false")
    end if
    sec.Flush()
end sub
