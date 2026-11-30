# 08 — Estratégia de leveza e baixa latência

## Leveza
| Medida | Detalhe |
|---|---|
| R8 + shrinkResources | release com `isMinifyEnabled = true`, `isShrinkResources = true` |
| App Bundle / APK por ABI | `splits.abi` para arm64-v8a, armeabi-v7a, x86_64 (emulador). Meta: **< 8 MB** (arm64), **[a medir]** |
| PJSIP mínimo | só PCMA/PCMU, `telephone-event`, H.264 via MediaCodec (decodificação), sem captura de vídeo, sem SRTP/ICE na 1ª versão (reativáveis se for preciso sair da LAN) |
| Fontes | só os pesos usados de Inter, Space Grotesk e JetBrains Mono (subset latino) |
| Ícones | vetoriais (`ImageVector` próprios), sem `material-icons-extended` |
| Inicialização | `Application.onCreate` só monta o `AppGraph` (lazy) e inicia o registro se o app já foi provisionado e logado |
| Baseline Profile | caminhos: abrir app → Início; notificação → tela 3 |

## Latência
| Medida | Detalhe |
|---|---|
| Registro sempre pronto | TCP persistente, keep-alive CRLF ~90–120 s, re-REGISTER antes do expires; reconexão por `ConnectivityManager.NetworkCallback` (Wi-Fi ↔ 4G) |
| Pré-aquecimento no INVITE | ao receber o INVITE: criar o decodificador/superfície, abrir o stream de áudio (mudo), carregar o toque, antes do 200 OK |
| Atendimento silencioso imediato | ver `05-video-antes-decisao.md` (vídeo sem esperar o usuário) |
| Quadro-chave rápido | pedir PLI/FIR (ou INFO `picture_fast_update`) ao começar a mídia |
| Sem transcodificação | PCMA/PCMU + H.264 de ponta a ponta |
| Jitter buffer | inicial ~40 ms, máx. ~120 ms, adaptativo (ajustar após medir) |
| Mídia direta | PBX delivers audio OFF na LAN |
| Áudio | `MODE_IN_COMMUNICATION`, AEC/NS do aparelho; Ouvir/Falar = mudar o mute local (sem renegociação) |

## Métricas (log de debug, tag `AC-PERF`)
| Métrica | Meta |
|---|---|
| INVITE → toque | < 500 ms |
| INVITE → 1º quadro de vídeo | < 1000 ms (depende do GOP do leitor) |
| Ouvir/Falar → áudio ativo | < 300 ms |
| Confirmar → DTMF enviado | < 200 ms |
| Memória em repouso / em chamada | registrar (meta inicial: < 60 MB / < 150 MB PSS) |
