# 01 — Visão geral

## Objetivo
Interfone inteligente: o visitante aperta o botão do leitor Intelbras SS 5531 MF EX, o leitor faz uma chamada SIP para o ramal do setor no 3CX e o app Android do setor:

1. toca (toque próprio + voz "Tem alguém na portaria");
2. mostra o vídeo ao vivo;
3. permite ouvir e falar com o visitante;
4. permite **Abrir porta** (com confirmação, via DTMF) ou **Recusar**.

## Atores
| Ator | Papel |
|---|---|
| Visitante | Aciona o botão de chamada no leitor |
| Leitor SS 5531 MF EX | Origina a chamada SIP; aciona a fechadura ao receber o comando |
| 3CX | Central SIP já existente: ramais, roteamento |
| App Access Control | Cliente SIP próprio, registrado no ramal do setor |
| Usuário do setor | Decide abrir ou recusar |

## Fora do escopo nesta etapa
- API Cloudflare
- Banco de dados em servidor
- Outra central (Asterisk/FreeSWITCH), salvo necessidade comprovada
- Serviços pagos
- Funcionalidades além do fluxo de chamada e liberação
