sub init()
    m.bg = m.top.findNode("bg")
    m.lblTitle = m.top.findNode("lblTitle")
    m.lblDesc = m.top.findNode("lblDesc")
    m.toggle = m.top.findNode("toggle")
    m.chevron = m.top.findNode("chevron")
end sub

sub onTitle()
    m.lblTitle.text = m.top.title
end sub

sub onDescription()
    m.lblDesc.text = m.top.description
end sub

sub onKind()
    isButton = (m.top.kind = "button")
    m.toggle.visible = not isButton
    m.chevron.visible = isButton
end sub

sub onChecked()
    if m.top.checked
        m.toggle.uri = "pkg:/images/ag_toggle_on.png"
    else
        m.toggle.uri = "pkg:/images/ag_toggle_off.png"
    end if
end sub

sub onFocused()
    if m.top.focused
        m.bg.uri = "pkg:/images/ag_row_focus.png"
    else
        m.bg.uri = "pkg:/images/ag_row.png"
    end if
end sub
