# 11 — Pendências a validar no equipamento real

| # | Item | Por que não está confirmado | Status |
|---|---|---|---|
| 1 | App próprio registrado como ramal SIP do 3CX (Auth ID + senha, "configurar manualmente") | 3CX não dá suporte oficial a terceiros; pode haver bloqueio por versão/edição/hospedagem | ⬜ |
| 2 | Leitor registrado no 3CX (sem campo Auth ID no facial) | 3CX não está na lista de servidores compatíveis da Intelbras | ⬜ |
| 3 | **3CX repassa vídeo H.264 entre ramais SIP** | não documentado na V20; relatos divergentes no fórum | ⬜ |
| 4 | Stream/resolução/FPS/perfil H.264 que o leitor usa na chamada SIP | não documentado | ⬜ |
| 5 | Leitor responde a PLI/FIR (quadro-chave rápido) | não documentado | ⬜ |
| 6 | Atendimento automático silencioso: o que o leitor mostra e quanto tempo mantém a chamada | não documentado | ⬜ |
| 7 | Early media (183) do leitor | não documentado | ⬜ |
| 8 | DTMF RFC 2833 `#código#` atravessando o 3CX aciona a fechadura | formato documentado; travessia pelo 3CX não | ⬜ |
| 9 | Comportamento do leitor após a abertura (encerra a chamada?) | não documentado | ⬜ |
| 10 | Retorno de "fechadura acionada" (via API/eventos HTTP do leitor) | sem retorno SIP; API não avaliada | ⬜ |
| 11 | Mídia direta com "PBX delivers audio" desligado (inclusive vídeo) | opção existe em updates V20; comportamento com vídeo não documentado | ⬜ |
| 12 | Transporte SIP do leitor (UDP/TCP) e SRTP | não documentado | ⬜ |
| 13 | Recebimento com app fechado/tela bloqueada (FGS + isenção de bateria) | depende do fabricante do celular | ⬜ |
| 14 | Reconexão após perda de rede / Wi-Fi ↔ 4G | depende de rede/SBC | ⬜ |
| 15 | Funcionamento fora da LAN | exige SBC/VPN | ⬜ |
| 16 | Métricas de latência dentro das metas | medir | ⬜ |
| 17 | Consumo de bateria em repouso | medir | ⬜ |
