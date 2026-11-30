# 02 — Análise do Intelbras SS 5531 MF EX

> Data da consulta: 30/11/2026. Só fontes oficiais Intelbras. Itens não documentados estão marcados **[A VALIDAR]**.

## Documentos consultados
| ID | Documento | Versão/data | URL |
|---|---|---|---|
| D1 | Manual Interface Web 2.0 (linha SS 55xx) | "Versão 5.26", firmware a partir de V3.002.00IB000.0.R.20260716 | https://manuais.intelbras.com.br/manual-interface-web-linha-bio-t/pt-BR/manual_unificado_web_2.0_pt-BR.html |
| D2 | Datasheet SS 5531 MF EX | publicado em 07/2026 | https://backend.intelbras.com/sites/default/files/2026-07/Datasheet%20SS%205531%20MF%20EX.pdf |
| D3 | Changelog Interface Web 2.0 — Série SS 55xx | 28/04/2026, fw V3.002.00IB000.0.R.260416 | https://backend.intelbras.com/sites/default/files/2026-04/CHANGELOG%20Interface%20Web_2_0_Serie_SS%2055xx_20260416.pdf |
| D4 | Tutorial técnico "Comunicação SIP — Registro SIP" | 07/2025 | https://backend.intelbras.com/sites/default/files/2025-07/Comunica%C3%A7%C3%A3o%20SIP%20-%20Registro%20SIP_0.pdf |
| D5 | Manual Interface Web SS 5531/5541 MF W | "Versão 1.00" (interface anterior; mesma família) | https://manuais.intelbras.com.br/manual-interface-web-linha-bio-t/pt-BR/manual_SS5531_SS5541_MFW_pt-BR.html |

> D3 confirma que a **Interface Web 2.0 vale para o SS 5531 MF EX**. **Recomendação:** atualizar o leitor para o firmware mais recente da série antes dos testes (as correções de DTMF/SIP abaixo dependem disso).

## SIP e registro no 3CX
| Item | Valor | Fonte |
|---|---|---|
| Protocolo | "SIP padrão"; IPv4/IPv6, RTP, TCP, UDP | D2 |
| Contas SIP | **até 2 servidores SIP simultâneos** (SIP1 e SIP2) | D4 p.2, D3 (250625) |
| Tipo de servidor | "Servidor de terceiros" (ramal em PABX externo) ou modo VTO/Intercom | D4 p.12, D5 |
| Campos | IP ou domínio, porta, usuário (ramal), senha, porta cliente (5062–65535), tempo de registro | D4 p.12 |
| Tempo de registro | 5 a 1200 s (fw 251201) | D3 |
| Usuário SIP | até 16 caracteres no número de registro (fw 251201) | D3 |
| **Auth ID separado do usuário** | **não há campo "Auth ID" no facial** (apenas Usuário + Senha) | D4 p.12 |
| Porta RTP configurável | sim (fw 20260211) | D3 |
| STUN | configurável (fw 20260211) | D3 |
| Transporte UDP/TCP/TLS | **não documentado** → [A VALIDAR] | — |
| SRTP | **não documentado** → [A VALIDAR] (assumir RTP sem criptografia) | — |
| 3CX como servidor | **não listado** entre os compatíveis → [A VALIDAR] | D5 |
| Na central | "Verifique se a função Reinvite e ALG está desabilitada na central para cada ramal" | D5 |

⚠️ **Conflito relevante com o 3CX:** o facial só tem **Usuário + Senha**, sem campo para o Auth ID. O 3CX gera um Auth ID diferente do número do ramal. Opções **[A VALIDAR]**: (1) informar o **Auth ID** no campo Usuário (a chamada sai com o Auth ID como origem, e o 3CX identifica o ramal pelo Auth ID); (2) ajustar o Auth ID do ramal do leitor no 3CX para ser igual ao número (o fórum relata que isso gera alerta de segurança; exige senha forte e restrição à LAN).

## Botão de chamada e destino
| Item | Valor | Fonte |
|---|---|---|
| Destino | campo **"Portaria"**: número chamado pela tecla Portaria, por chamada direta ou pela entrada de alarme usada como botão → configurar `101` | D4 p.13, D5 |
| Tempo de campainha | 10 a 120 s; se não for atendida, o leitor encerra a chamada | D5 |
| Duração da chamada SIP | campo configurável (30 a 300 s quando habilitado) | D3 (260416), D1 |
| Transferência por não atendimento | existe (até 600 s) — **deixar desativada** | D3 |

## Mídia
| Item | Valor | Fonte |
|---|---|---|
| Áudio | **G.711a (PCMA), G.711u (PCMU)** | D5 ("Suporta uma conta SIP com os codecs G.711a, G.711u e H.264") |
| Vídeo | **H.264** | D5 |
| Câmera | 2 MP, 1080×1920 (retrato) | D2 |
| Formatos de stream | principal: D1/VGA/720P/1080P (2–10 Mbps); extra: D1/VGA/QVGA (512 kbps–2 Mbps) | D5 |
| **Qual stream vai na chamada SIP / FPS / perfil H.264** | **não documentado** → [A VALIDAR] na captura SDP | — |
| Área de interesse para SIP | configurável (fw 260416) | D3 |
| Vídeo do outro lado | "não há exibição de vídeo no dispositivo controlador de acesso" | D5 |
| Early media / 183 | **não documentado** → [A VALIDAR] | — |
| Auto-answer | não documentado para chamadas recebidas pelo facial (irrelevante aqui) | — |
| RTSP | o menu de vídeo cita RTSP/porta 554, mas o manual diz que RTSP "é suportado apenas pelos modelos de tela TVIP 3000 WIFI e TVIP 3000 UN" → **não considerar documentado para uso por terceiros** | D5 |
| ONVIF | existe usuário ONVIF; "não deve ser utilizado para monitoramento de vídeo contínuo" | D5 |

**Consequência importante:** como o facial **não exibe vídeo recebido**, o app **não precisa enviar vídeo** (só recebe). Isso dispensa a permissão de **câmera**, o codificador de vídeo e reduz o uso de banda e bateria.

## DTMF e abertura
| Item | Valor | Fonte |
|---|---|---|
| Modos | **SIP INFO**, **RFC 2833** ou ambos | D1, D3 (250625) |
| Comando | campo **"Desbloquear 1 por DTMF"** (e "Desbloquear 2" para a porta extra via XR 2201) | D4 p.13 |
| Tamanho | sequência de **até 9 dígitos** | D5 |
| **Formato em RFC 2833** | **é necessário discar `#` antes e depois** do código. Ex.: senha `123` → enviar `#123#` | D5 (literal) |
| Formato em SIP INFO | não documentado além do código cadastrado (tutorial usa `*1`) → [A VALIDAR] | D4 |
| Atraso SIP INFO | "pode variar de **2 a 5 segundos**" entre o comando e a execução | D5 |
| Correção relevante | fw 251201: "RFC 2833: correção do reconhecimento do caractere `*` para o comando de abertura" | D3 |
| Registro do evento | fw 251201+: exibição do evento de abertura por comando DTMF durante chamada SIP (no log do leitor) | D3 |

> Nunca registrar o código real em documento/log. No app ele será um segredo provisionado (ver `04-dtmf.md`).

## Retorno de "fechadura acionada" (seção 2.3)
- **Não há retorno via SIP** (nem tom, nem mensagem) documentado para quem enviou o DTMF. O "feedback" do leitor é só na tela/voz local. **[DOC D5]**
- Existem **estado do relé**, **sensor de porta** e **eventos em tempo real via API/CGI e Modo POST Eventos (HTTP)** (D1, D3). Em tese o app poderia confirmar a abertura consultando a API HTTP do leitor na LAN. Isso exigiria credenciais da API do leitor no celular e acesso de rede ao leitor. **Proposta:** nesta etapa, sempre mostrar **"Comando enviado"**. A confirmação via API fica como **melhoria opcional**, condicionada à sua aprovação e a testes.

## Limitações durante a chamada
- Tempo de campainha (10–120 s) e duração máxima da chamada SIP são do leitor. O app precisa respeitar o menor deles.
- O atraso de 2–5 s do SIP INFO pesa contra esse modo.
- O comportamento após o acionamento (se o leitor encerra a chamada ou não) **não está documentado** → [A VALIDAR].
- O reconhecimento facial durante a chamada SIP pode ser habilitado ou desabilitado (fw 20260211).
