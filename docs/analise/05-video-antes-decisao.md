# 05 — Vídeo antes da decisão (seção 4.1)

A tela 3 mostra o vídeo **antes** de Abrir porta/Recusar e não tem botão "Atender".

## Opções
| | 1. Early media (183) | 2. Atendimento automático silencioso | 3. Fluxo separado (RTSP) |
|---|---|---|---|
| Documentado no leitor? | **Não** | Atender é SIP padrão (200 OK) | RTSP "apenas para TVIP 3000" (D5) → **não** |
| Depende do 3CX? | Sim, precisa repassar 183 com SDP de vídeo — não documentado | Só do repasse de vídeo, que é necessário em qualquer caso | Não passa pelo 3CX |
| Funciona fora da LAN? | igual às outras | sim, via SBC/VPN | não, exigiria expor o leitor (**proibido**, seção 9) |
| Áudio do visitante sem querer? | não | não: microfone mudo e alto-falante mudo até Ouvir/Falar | — |
| Risco | quase certo de não funcionar | o leitor e o 3CX registram a chamada como **atendida** | credenciais do leitor no celular; fora do documentado |

## Recomendação: **Opção 2 — atendimento automático silencioso**
Fluxo:
1. O INVITE chega → o app responde `180 Ringing`, inicia o toque **local** e abre a tela 3.
2. Em seguida o app envia `200 OK` com áudio `sendrecv` (microfone **mudo** no app = silêncio enviado) e vídeo `recvonly`.
3. O vídeo começa a chegar e o app pede um quadro-chave (PLI/FIR).
4. **Ouvir/Falar** só liga localmente o alto-falante/microfone, **sem re-INVITE**. O áudio fica ativo em menos de 300 ms. O toque para.
5. Recusar → `BYE`. Expirar → `BYE` + "Chamada não atendida". Abrir porta → DTMF → `BYE` após o resultado.

**Vantagens:** só usa SIP padrão; vídeo o mais cedo possível; áudio instantâneo ao tocar em Ouvir/Falar; sem re-INVITE (a Intelbras pede reinvite desabilitado).

**Riscos e como tratar:**
| Risco | Tratamento |
|---|---|
| O leitor considera a chamada atendida: o "tempo de campainha" deixa de valer e passa a valer a **duração máxima da chamada SIP** | O app controla a expiração (ex.: **30 s**, configurável) e envia BYE. No leitor, configurar a duração da chamada SIP **maior** que a expiração do app |
| A tela do leitor mostra "em conversa" para o visitante | aceitável. **[A VALIDAR]** o que o leitor exibe |
| O CDR do 3CX registra "atendida" mesmo se o usuário não fizer nada | o histórico do app é a fonte da verdade (Expirado/Negado/Autorizado) |
| Ruído de conforto/silêncio | enviar silêncio G.711 (ou CN). O fw 251201 corrigiu o tratamento de CN pelo leitor |

**Variante de teste (só em debug):** enviar `183 Session Progress` com SDP e ver se o leitor manda mídia antes do 200 OK. Se funcionar, dá para migrar para early media sem mudar a UI. Fica fora do caminho principal.
