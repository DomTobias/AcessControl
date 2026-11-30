# 03 — Compatibilidade de áudio e vídeo

| Camada | Leitor SS 5531 MF EX | 3CX V20 | App (Android) | Escolha |
|---|---|---|---|---|
| Áudio | PCMA, PCMU | PCMA, PCMU, G.722, Opus… | PCMA, PCMU (nativos na lib SIP) | **PCMA** (prioridade) / PCMU |
| Vídeo | H.264 (perfil/nível a validar) | repasse sem transcodificação **[A VALIDAR]** | H.264 por **MediaCodec** (decodificação por hardware) | **H.264**, só **recepção** |
| DTMF | RFC 2833 / SIP INFO | relay RFC 2833 | RFC 4733 e SIP INFO | **RFC 2833/4733** |
| Transporte de mídia | RTP (SRTP não documentado) | RTP | RTP | RTP na LAN |

## Transcodificação
- **Áudio:** nenhuma, se os ramais do leitor e do setor tiverem PCMA/PCMU habilitados no 3CX. Opus/G.722 não ajudam: o leitor não os oferece.
- **Vídeo:** o 3CX não transcodifica vídeo. Ou repassa ou o vídeo não chega. **Risco principal → [A VALIDAR] no primeiro teste.**

## Direção do vídeo
O leitor **não exibe** vídeo recebido (manual D5). O app oferece vídeo **`a=recvonly`**: só decodifica, não captura câmera. Menos CPU, bateria, banda e permissões.

## Latência esperada (estimativa, a medir)
| Trecho | Estimativa em LAN Wi-Fi |
|---|---|
| Sinalização INVITE → app | 10–50 ms (registro já ativo) |
| Áudio G.711 (pacote 20 ms + jitter buffer 40–60 ms + saída) | ~80–150 ms ponta a ponta |
| 1º quadro H.264 | depende do **intervalo entre quadros-chave (I-frame/GOP)** do leitor. Se o primeiro I-frame só vier após 1–2 s, o vídeo demora isso. Mitigação: o app pede quadro-chave via **RTCP PLI/FIR** ou SIP INFO `picture_fast_update` logo ao começar a receber. **[A VALIDAR]** se o leitor atende |
| Mídia via 3CX (PBX delivers audio) | +5–20 ms na LAN, mais CPU no 3CX |

## Riscos
1. 3CX não repassar vídeo entre ramais SIP → plano B em `07-arquitetura-recomendada.md`.
2. Perfil H.264 do leitor (ex.: High ou resolução 1080×1920) não suportado pelo decodificador do celular → reduzir o stream do leitor para 720P/VGA no menu de vídeo.
3. NAT/4G: fora da LAN só com SBC/VPN (seção 01).
