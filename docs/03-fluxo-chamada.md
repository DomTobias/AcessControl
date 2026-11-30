# 03 — Fluxo da chamada

## Fluxo principal
1. Visitante pressiona o botão do leitor.
2. Leitor envia um INVITE SIP ao ramal do setor no 3CX.
3. App (registrado no ramal) recebe a chamada, mesmo em segundo plano ou com a tela bloqueada.
4. App toca o toque próprio e abre a **tela 3 — Chamada recebida**.
5. Vídeo aparece o mais rápido possível (estratégia definida na análise).
6. **Ouvir áudio** / **Falar** → áudio bidirecional; o toque para.
7. **Abrir porta** → confirmação → DTMF → resultado.
8. **Recusar** → encerra sem DTMF.
9. Sem resposta no tempo limite → "Chamada não atendida".

## Máquina de estados (proposta)

```
            ┌──────────┐
            │  IDLE    │◄───────────────────────────────┐
            └────┬─────┘                                │
        INVITE   │                                      │
            ┌────▼─────┐   timeout   ┌──────────┐       │
            │ RINGING  ├────────────►│ MISSED   ├───────┤
            └─┬──┬───┬─┘             └──────────┘       │
     Recusar  │  │   │ Abrir porta                      │
      ┌───────▼┐ │ ┌─▼───────────┐ Cancelar             │
      │DECLINED│ │ │ CONFIRMING  ├──────► RINGING       │
      └───┬────┘ │ └─────┬───────┘                      │
          │      │       │ Confirmar                    │
          │  Ouvir/Falar │                              │
          │  (áudio ativo,│  ┌──────────────┐           │
          │   mesmo estado)└►│ DOOR_COMMAND │           │
          │                  │ _SENT        │           │
          │                  └─────┬────────┘           │
          │      retorno do equip.?│                    │
          │                  ┌─────▼────────┐           │
          │                  │ DOOR_OPENED  │ (somente se│
          │                  │ _CONFIRMED   │  houver    │
          │                  └─────┬────────┘  retorno)  │
          └────────────────────────┴────────────────────┘
                         ENDED → IDLE
```

Estados de erro: `REGISTRATION_FAILED`, `NETWORK_LOST`, `MEDIA_FAILED`, `DTMF_FAILED`.

## Regras
- **Abrir porta** só fica disponível com chamada válida e estabelecida (ou no estado equivalente definido pela análise).
- Após enviar o DTMF, o botão fica bloqueado (anti-duplo acionamento).
- "Comando enviado" ≠ "Abertura confirmada".
- Encerramento sempre libera microfone, câmera, áudio e o foreground service.
