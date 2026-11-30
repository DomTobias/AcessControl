# 06 — Comparação de bibliotecas SIP para Android

> Versões exatas e tamanhos serão confirmados no momento do build. Os números de tamanho são **estimativas** a medir (seção 7.1).

| Critério | **PJSIP (pjsua2)** | **Linphone SDK** | **baresip (libbaresip)** | API `android.net.sip` |
|---|---|---|---|---|
| Estabilidade | muito madura, usada em produção há ~20 anos | madura (Belledonne), usada no app Linphone | madura no desktop; no Android, menos usada (app baresip-studio) | **descontinuada** (removida dos aparelhos novos) |
| Manutenção | releases regulares (série 2.x, Teluu) | releases frequentes | ativa, mantida pela comunidade | — |
| Vídeo H.264 | sim; **MediaCodec** (HW) nativo no Android + OpenH264 opcional | sim, MediaCodec | suporte a vídeo no Android limitado **[a validar]** | não |
| DTMF | RFC 2833 **e** SIP INFO (escolha por chamada) | RFC 2833, SIP INFO | RFC 2833, SIP INFO | só áudio |
| ICE/STUN/SRTP | sim (cada um opcional na compilação) | sim | sim | — |
| Licença | **GPLv2 ou comercial** | **GPLv3 ou comercial** | **BSD-3** | — |
| Peso (por ABI, só o necessário) | ~3–6 MB compilando só G.711 + H.264/MediaCodec **[estimativa]** | ~15–25 MB (AAR completo, pouco recortável) **[estimativa]** | ~2–5 MB **[estimativa]** | — |
| Controle de latência | jitter buffer configurável (min/max/prefetch), pacote de áudio (ptime), AEC on/off | configurável, menos granular | configurável | — |
| Integração com Android | camada Java via SWIG; Telecom/ConnectionService feitos por nós | traz integração com Telecom, mas é opinativa e mais pesada | JNI próprio | — |

## Licença: impacto
- **GPL (PJSIP/Linphone):** se o APK for **distribuído a terceiros**, o código-fonte do app precisa ser oferecido sob GPL. Para **uso interno** da empresa (celulares próprios dos setores) isso normalmente não é "distribuição". Se o app for vendido ou entregue a clientes, avaliar a licença comercial. **Decisão sua.**
- **BSD (baresip):** sem esse impacto, mas com mais risco no vídeo no Android.

## Recomendação: **PJSIP (pjsua2)**
- Compila **só o necessário** (sem G.729/Opus/G.722/Speex/iLBC/GSM, sem SRTP/ICE se não precisar, sem captura de vídeo) → APK pequeno.
- **Decodificação H.264 por hardware (MediaCodec)** e renderização em `Surface`/`SurfaceView`.
- Permite escolher **RFC 2833 ou SIP INFO** por chamada (útil para o fallback do DTMF).
- Jitter buffer configurável para a LAN.
- Fica isolada atrás da interface `SipEngine` (`sip/`), então trocar para Linphone/baresip não mexe na UI nem na máquina de estados.

**Plano de build:** os `.so` são compilados uma vez (NDK, script em `tools/build-pjsip.sh`) para **arm64-v8a** e **armeabi-v7a** (aparelhos) e **x86_64** (emulador), e entram como `jniLibs` versionados. **Sem dependências Maven extras** para SIP.
