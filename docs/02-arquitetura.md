# 02 — Arquitetura (implementada)

> Arquitetura final em `analise/07-arquitetura-recomendada.md`; decisões aprovadas em `analise/README.md`.

## Visão em camadas

```
┌─────────────────────────────────────────────┐
│ ui/  (Jetpack Compose)                      │  observa estados, dispara intenções
├─────────────────────────────────────────────┤
│ call/  CallManager + máquina de estados     │  StateFlow<CallState>
├──────────────┬──────────────┬───────────────┤
│ sip/         │ media/       │ door/         │
│ registro,    │ áudio, vídeo,│ DTMF, debounce│
│ INVITE, BYE  │ toque        │ validação     │
├──────────────┴──────────────┴───────────────┤
│ security/  credenciais (Keystore)           │
│ history/   histórico local                  │
└─────────────────────────────────────────────┘
        │ SIP/RTP
        ▼
     3CX  ◄────SIP/RTP────►  Intelbras SS 5531 MF EX
```

## Regras
- A **UI nunca chama a biblioteca SIP diretamente**. Ela observa `StateFlow` e envia ações (`abrirPorta()`, `recusar()`, `ouvir()`, `falar()`).
- `sip/` fica atrás de uma interface (ex.: `SipEngine`), para que a biblioteca (PJSIP, Linphone ou outra) possa ser trocada.
- Um **foreground service** só durante a chamada; integração com **ConnectionService/Telecom** (ou o mecanismo recomendado atual).
- Uma chamada ativa por vez.

## Decisões (aprovadas)
| Decisão | Escolha |
|---|---|
| Biblioteca SIP | PJSIP 2.15.1 (pjsua2) |
| Vídeo antes da decisão | atendimento automático silencioso |
| Modo DTMF | RFC 2833 com `#código#` |
| Push com app fechado | serviço em primeiro plano permanente (sem push) |
| Mídia direta vs. via 3CX | direta na LAN (PBX delivers audio desligado) — a validar |
