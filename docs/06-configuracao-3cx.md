# 06 — Configuração do 3CX

> Base: `docs/analise/01-3cx.md`. Itens marcados **[A VALIDAR]** dependem da sua versão do 3CX.

## Antes de começar
- Anote a versão/update do 3CX (V20 Update ?), a edição e se é **on-premise** ou **hospedado**.
- Hospedado ou celular fora da LAN: só com **SBC/VPN** (o 3CX não suporta STUN para telefones remotos).

## 1. Ramal do setor (ex.: 101 — RH)
1. *Admin → Users →* crie ou abra o usuário do ramal **101**, dedicado ao celular. Não use o mesmo ramal no app oficial 3CX.
2. Aba **IP Phone** → opção de configurar o telefone manualmente. Anote:
   - **Extension** → `sip.extension`
   - **Authentication ID** → `sip.authId`
   - **Password** → `sip.password`
   - **FQDN/IP e porta SIP** (normalmente 5060) → `sip.server` / `sip.port`
3. Codecs do ramal: **PCMA (G.711a)** e **PCMU (G.711u)** no topo.
4. Gravação de chamadas: **desligada** neste ramal, para a mídia poder ir direto.
5. Se existir, desmarque **"PBX delivers audio"** **[A VALIDAR]**.

## 2. Ramal do leitor (ex.: 190)
1. Crie outro usuário/ramal, também com telefone configurado manualmente.
2. O facial Intelbras só tem os campos **Usuário + Senha** (sem Auth ID). Teste nesta ordem **[A VALIDAR]**:
   - a) no campo *Usuário* do leitor, informe o **Authentication ID** do 3CX;
   - b) se não registrar, ajuste o Auth ID do ramal do leitor para ser igual ao número. Use senha forte e restrinja o ramal à LAN, porque o 3CX pode emitir alerta de segurança.
3. Codecs PCMA/PCMU. DTMF: **RFC 2833**.
4. Gravação desligada e "PBX delivers audio" desmarcado.

## 3. Roteamento
- O leitor chama **o número do ramal 101 diretamente**. Não use fila nem grupo: segundo relatos, vídeo não passa por filas.
- Desative a caixa postal/encaminhamento do 101 por "não atendido": o app atende em silêncio na hora.

## 4. Rede
- Desligue o **SIP ALG** do roteador/firewall (pedido explícito da Intelbras).
- Não exponha na internet a interface web do leitor nem as portas dele.

## 5. Transporte
- O app usa **TCP** por padrão (`"transport": "tcp"`), que tem keep-alive mais estável no celular. Se o 3CX recusar TCP, use `"udp"`.
