# 07 — Configuração do Intelbras SS 5531 MF EX

> Fontes e detalhes: `docs/analise/02-intelbras-ss5531.md`. Só o que está documentado; o resto está marcado **[A VALIDAR]**.

## 0. Firmware
Atualize para a versão mais recente da **Interface Web 2.0** da série SS 55xx (o changelog de 28/04/2026 é a V3.002.00IB000.0.R.260416). A V…251201 corrigiu o `*` em RFC 2833 e o ruído de conforto. Depois de atualizar, a Intelbras recomenda restaurar o padrão de fábrica.

## 1. SIP — *Intercomunicação → SIP*
| Campo | Valor |
|---|---|
| Conta | SIP1 · Ativar |
| SIP (servidor no facial) | **desmarcado** (o facial é cliente do 3CX) |
| Tipo de Servidor | Servidor de terceiros |
| IP ou Domínio / Porta | IP do 3CX / porta SIP (5060) |
| Usuário / Senha | ver `06-configuracao-3cx.md` §2 (Auth ID) |
| Tempo de registro | 60–120 s |
| Porta RTP | padrão (anote, para liberar no firewall interno se houver) |

Conferir: "Conta SIP1" fica **verde**.

## 2. Chamada — *Intercomunicação → Configuração Local*
| Campo | Valor |
|---|---|
| Portaria | **101** (ramal do setor) |
| Desbloquear 1 por DTMF | código numérico de **4 a 9 dígitos** (o mesmo de `dtmf.code`) |
| Modo DTMF | **RFC 2833** |
| Tempo de campainha | 60 s |
| Duração da chamada SIP | **maior que** a expiração do app (app: 30 s → leitor: ≥ 60 s) |
| Transferência por não atendimento | desativada |

> O app envia `#código#` (RFC 2833), como manda o manual. Não cadastre `*` no código.

## 3. Vídeo — *Áudio e Vídeo*
- O stream da chamada não está documentado **[A VALIDAR]**. Se o vídeo não abrir ou travar no celular, reduza para **720P ou VGA** e 2 Mbps.
- *Área de interesse* (SIP): ajuste para enquadrar o rosto do visitante.

## 4. O que o app NÃO usa
- RTSP/ONVIF (o manual restringe ao TVIP 3000).
- API HTTP/CGI do leitor, pelo menos nesta etapa. Uma possível confirmação de abertura por API fica como melhoria futura, se aprovada.
