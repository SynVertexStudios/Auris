sub init()
    m.top.functionName = "fetchLyrics"
end sub

sub fetchLyrics()
    result = { token: m.top.token, ok: false, text: "" }
    url = m.top.url

    if (url <> "")
        port = CreateObject("roMessagePort")
        xfer = CreateObject("roUrlTransfer")
        xfer.SetMessagePort(port)
        xfer.SetUrl(url)
        xfer.EnableEncodings(true)
        xfer.RetainBodyOnError(false)
        if (LCase(Left(url, 5)) = "https")
            xfer.SetCertificatesFile("common:/certs/ca-bundle.crt")
            xfer.InitClientCertificates()
        end if

        if (xfer.AsyncGetToString())
            msg = Wait(6000, port)
            if (type(msg) = "roUrlEvent")
                if (msg.GetResponseCode() = 200)
                    body = msg.GetString()
                    ' limite de segurança: letras reais têm poucos KB
                    if (body <> Invalid and Len(body) > 0 and Len(body) <= 300000)
                        result.ok = true
                        result.text = body
                    end if
                end if
            else
                xfer.AsyncCancel() ' timeout
            end if
        end if
    end if

    ' qualquer falha vira ok=false => a cena mantém a tela original (Caso A)
    m.top.result = result
end sub
