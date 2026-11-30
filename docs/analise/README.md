# Análise técnica — entregáveis e decisões

| Arquivo | Conteúdo |
|---|---|
| `01-3cx.md` | 3CX V20: clientes de terceiros, mídia, DTMF, push |
| `02-intelbras-ss5531.md` | SS 5531 MF EX: SIP, codecs, DTMF `#código#`, ausência de retorno de abertura |
| `03-compatibilidade-midia.md` | G.711 + H.264 sem transcodificação; latência esperada |
| `04-dtmf.md` | RFC 2833 com `#código#` |
| `05-video-antes-decisao.md` | atendimento automático silencioso |
| `06-comparacao-bibliotecas.md` | PJSIP × Linphone × baresip |
| `07-arquitetura-recomendada.md` | camadas, Telecom, serviço, provisionamento |
| `08-estrategia-desempenho.md` | leveza e latência |

## Decisões aprovadas (30/11/2026)
| Decisão | Escolha |
|---|---|
| Receber com o app fechado | **Serviço em primeiro plano permanente** + isenção de bateria (exceção aprovada à regra 7.1) |
| Licença | **Uso interno** → PJSIP sob GPL |
| Vídeo antes da decisão | **Atendimento automático silencioso** |
| Credenciais | **Arquivo `provision.json` via ADB**, cifrado no Keystore |

Pendente do usuário: versão/edição do 3CX, on-premise ou hospedado, uso fora da LAN, gravação nos ramais.
