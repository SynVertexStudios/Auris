sub init()
    m.capL = m.top.findNode("capL")
    m.mid = m.top.findNode("mid")
    m.capR = m.top.findNode("capR")
    m.lbl = m.top.findNode("lbl")

    m.pillHeight = 36
    m.pad = 16
    m.maxText = 540
    m.top.visible = false
    applyStyle()
end sub

sub applyStyle()
    prefix = "ag_pill"
    textColor = "0xDCEBFFFF"
    if m.top.accent = true
        prefix = "ag_pillA"
        textColor = "0xBFF3FFFF"
    end if
    m.capL.uri = "pkg:/images/" + prefix + "_l.png"
    m.mid.uri = "pkg:/images/" + prefix + "_m.png"
    m.capR.uri = "pkg:/images/" + prefix + "_r.png"
    m.lbl.color = textColor
end sub

function setText(text as String) as Integer
    if text = ""
        m.top.visible = false
        return 0
    end if

    m.top.visible = true
    m.lbl.width = 0
    m.lbl.text = text

    textW = m.lbl.boundingRect().width
    if textW > m.maxText
        textW = m.maxText
        m.lbl.width = m.maxText ' passa do limite: o Label corta com reticências
    end if

    total = Int(textW) + (m.pad * 2)
    if total < 36 then total = 36

    m.capL.translation = [0, 0]
    m.mid.translation = [18, 0]
    m.mid.width = total - 36
    m.capR.translation = [total - 18, 0]
    m.lbl.translation = [Int((total - textW) / 2), 0]

    return total
end function
