# 05 — Telas

## 1. Login por ramal (`ui/login`)
- Logotipo (escudo + cadeado), "Access Control" e o subtítulo "Acesse com o ramal do seu setor".
- Campo **Ramal** (numérico, fonte mono) e campo **Senha** (com mostrar/ocultar). Exemplo: `101` / `Rh`.
- Aviso verde: "Este celular será vinculado ao setor RH · ramal 101".
- Botão **Entrar** (verde, 56 dp).
- Estados: carregando, credencial inválida, sem rede, falha de registro.

## 2. Início do setor (`ui/home`)
- "Boa tarde, setor" + **Recursos Humanos** + selo do ramal `101`.
- Status do registro: *Pronto para receber chamadas* / registrando / sem rede / falha.
- Card **Porta deste setor**: nome, localização, estado da fechadura e equipamentos (vídeo porteiro, fechadura) com Online / Instável / Offline.
- **Últimas chamadas** (3 itens) + "Ver tudo".
- Navegação inferior: Início · Histórico · Sair.
- Botão "Simular chamada" **somente em debug**.

## 3. Chamada recebida (`ui/call`)
- Topo: "Chamada de vídeo porteiro" e o botão de som do toque.
- **Vídeo ao vivo** (~300 dp): selo AO VIVO, relógio, "CAM · Porta do RH" e indicador de nível de áudio.
- "Porta do RH", "Vídeo porteiro Intelbras → ramal 101" e "Chamando · expira em XX s".
- **Ouvir áudio** e **Falar** (botões de alternância; ativar qualquer um para o toque).
- Sem botão "Atender". Dois botões redondos: **Recusar** (vermelho) e **Abrir porta** (verde).
- Abrir porta → folha inferior "Confirmar abertura?" → Cancelar / Confirmar.
- Resultados: Porta liberada / Comando enviado (sem confirmação) / Acesso recusado / Chamada não atendida.
- Toque: "trrrim · trrrim" + voz "Tem alguém na portaria", em ciclo de ~5 s (arquivos em `res/raw`).

## 4. Histórico (`ui/history`)
- Totais: Autorizados, Negados, Expirados.
- Filtros: Todos, Autorizados, Negados, Expirados.
- Item: porta, resultado, responsável (ramal), data, hora e duração.
- Armazenamento **local** apenas.

## Não implementar
- A tela "Em chamada" que existia no protótipo (removida do fluxo).
