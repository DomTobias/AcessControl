# 08 — Desempenho: app leve e mídia instantânea

## App leve
- Kotlin + Compose, mínimo de dependências (justificar cada uma).
- Release com R8/minify + shrinkResources; App Bundle / APK por ABI.
- Biblioteca SIP compilada só com os codecs e módulos usados.
- Baseline Profile para abertura do app e da tela de chamada.
- Inicialização preguiçosa; sem wake locks permanentes nem polling.
- Foreground service apenas durante a chamada.

## Mídia com baixa latência
- Registro SIP sempre pronto (estratégia de keep-alive documentada).
- Pré-aquecer o pipeline de mídia no INVITE (decodificador, superfície e áudio), enquanto o toque soa.
- Sem transcodificação; H.264 por hardware (MediaCodec) se confirmado; G.711/Opus conforme compatibilidade.
- Jitter buffer pequeno e adaptativo.
- Mídia direta em rede local, se o 3CX permitir.
- Vídeo em SurfaceView; áudio em MODE_IN_COMMUNICATION com AEC/NS do aparelho.

## Métricas (logar em debug, em ms)
| Métrica | Meta inicial | Emulador | Celular |
|---|---|---|---|
| INVITE → toque | < 500 | 16–35 (sim.) | |
| INVITE → 1º quadro de vídeo | < 1000 | 772–817 (sim.) | |
| Ouvir/Falar → áudio ativo | < 300 | só com PJSIP real | |
| Confirmar → DTMF enviado | < 200 | 35 (sim.) | |
| Tamanho do APK release (arm64 / v7a) | registrar | 9,45 / 6,99 MB | |
| Memória em repouso / em chamada | registrar | 36 MB PSS / a medir | |

## Implementado
- PJSIP compilado sem SRTP/TLS/Opus/G.722/Speex/GSM/iLBC/OpenH264/FFmpeg; `.so` com strip (`tools/pjsip/`).
- R8 + shrinkResources + APK por ABI; fontes com subconjunto latino (~360 KB no total); ícones desenhados como vetor.
- Baseline Profile inicial escrito à mão (`app/src/main/baseline-prof.txt`). Para gerar um perfil medido, adicione um módulo Macrobenchmark (`androidx.baselineprofile`) e rode-o num celular real.
- Mídia: só PCMA/PCMU, clock 8 kHz (sem reamostragem), jitter buffer 40/20–120/300 ms, AEC do aparelho, áudio pré-aberto no atendimento (Ouvir/Falar mudam só o nível).
- Keep-alive: SIP sobre TCP (CRLF a cada 90 s do PJSIP) + re-REGISTER (expires 300 s); sem polling no app; a sonda de rede do card só roda com a tela Início visível.
