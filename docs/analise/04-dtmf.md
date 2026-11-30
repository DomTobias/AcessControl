# 04 — DTMF para abertura

## O que está confirmado (fontes em `02-intelbras-ss5531.md`)
- O leitor aceita DTMF em **SIP INFO**, **RFC 2833** ou ambos.
- Código cadastrado em **"Desbloquear 1 por DTMF"**, até **9 dígitos**.
- **Em RFC 2833 o código deve ser enviado entre `#`**: código `123` → `#123#` (manual SS 5531/5541, literal).
- SIP INFO tem atraso documentado de **2–5 s** até o acionamento.
- O firmware V3.002…251201 corrigiu o reconhecimento de `*` em RFC 2833.

## O que depende do 3CX
- O 3CX faz relay de **RFC 2833** e não converte entre métodos (fórum 3CX).
- O repasse de **SIP INFO** pelo 3CX não está documentado.

## Recomendação
| Item | Valor |
|---|---|
| Modo no leitor | **RFC 2833** |
| Modo no app | **RFC 4733** (`telephone-event/8000`, payload negociado no SDP; o leitor usa 101 por padrão nos tutoriais) |
| Código | **somente dígitos** `0–9`, de 4 a 9 dígitos. Evitar `*`, que precisou de correção de firmware |
| Sequência enviada | `#` + código + `#` |
| Duração por dígito | 100–160 ms, com intervalo de 60–100 ms (valores típicos de RFC 4733) **[A VALIDAR]** |
| Fallback | se RFC 2833 falhar no teste real, testar SIP INFO (aceitando o atraso de 2–5 s) |

**[A VALIDAR no equipamento]:** (1) se `#código#` aciona com o leitor atrás do 3CX; (2) se o leitor exige o `#` final ou um tempo máximo entre dígitos; (3) o que acontece com a chamada depois da abertura.

## Regras no app (seção 8 do PROMPT)
- O botão "Abrir porta" só fica ativo com a chamada **CONFIRMED** (mídia estabelecida).
- Após o envio: botão bloqueado e debounce. Resultado "**Comando enviado**", nunca "Porta liberada" sem confirmação real.
- Se o envio falhar: mensagem clara e "Tentar novamente" enquanto a chamada estiver ativa.
- O código fica cifrado (Android Keystore, AES-GCM). Nunca aparece em log, tela ou erro. O log registra só "DTMF enviado (n dígitos), t=XX ms".
- Com a tela bloqueada: exigir desbloqueio do aparelho antes de confirmar (`KeyguardManager.requestDismissKeyguard`).
