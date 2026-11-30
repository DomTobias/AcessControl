# Desenvolvimento do Aplicativo Android Access Control — Backend VoIP + Interface

## 0. Como trabalhar neste projeto

Siga esta ordem e não pule etapas:

1. **Análise técnica** (seções 3 e 4) → apresentar os entregáveis da seção 12 e **aguardar minha aprovação**.
2. **Implementação** da interface (seção 2) e do backend (seções 5 a 9), separados em camadas.
3. **Testes no emulador do Android Studio** (seção 10) → entregar relatório.
4. **Testes no meu celular**: eu instalo, testo e envio logs e observações. Você analisa os erros e propõe melhorias (seção 11).

**Regra principal:** não comece a programar antes de confirmar tecnicamente que a comunicação entre o aplicativo próprio, o 3CX e o leitor Intelbras é viável. Se encontrar alguma limitação, apresente alternativas **antes** de alterar a arquitetura.

Nunca invente comandos, códigos DTMF, parâmetros de configuração ou comportamentos de equipamento. Tudo o que não estiver confirmado em documentação oficial deve ser marcado como **"a validar no equipamento real"**.

---

## 1. Objetivo do projeto

O aplicativo será um **interfone inteligente** para comunicação com o leitor facial **Intelbras SS 5531 MF EX**.

O visitante aciona o botão de chamada do leitor, o aplicativo recebe a ligação, mostra áudio e vídeo em tempo real e permite **liberar a porta** diretamente pelo aplicativo.

**Modelo de uso:** cada celular representa **um setor** (ex.: RH). Cada setor tem **um ramal** e **uma porta**. O leitor daquela porta chama o ramal daquele setor.

---

## 2. Interface visual (já definida — implementar fielmente, sem redesenhar)

A interface foi definida em um protótipo visual. Reproduza-a em **Kotlin + Jetpack Compose**, com dados vindos do backend. **Não crie telas, cores ou componentes novos** além do necessário para estados de erro e permissões, sempre no mesmo estilo.

### 2.1 Identidade visual

| Elemento | Valor |
|---|---|
| Tema | Somente escuro |
| Fundo principal | `#0E1014` (tela de chamada: `#0A0C0F`) |
| Superfície (cards) | `#161A20` |
| Bordas | `#232830` / `#2A3038` |
| Texto principal | `#E8EAED` |
| Texto secundário | `#9AA1AC` / `#B6BCC6` |
| Verde (autorizar / online) | `#22C55E` (texto sobre verde: `#06140B`; fundo suave `#13261A`) |
| Vermelho (negar / offline) | `#EF4444` (fundo suave `#2A1416`, texto `#F87171`) |
| Âmbar (atenção / instável) | `#FBBF24` (fundo suave `#2E2410`) |
| Tipografia | Inter (textos), Space Grotesk (títulos), JetBrains Mono (horários, IPs, ramal) |
| Cantos | 12–22 dp; botões redondos de chamada 80 dp |
| Área de toque mínima | 44 dp; botões principais de 52 a 80 dp |
| Ícones | Traço fino, minimalistas (sem emojis) |

### 2.2 Telas

**Tela 1 — Login por ramal**
- Logotipo (escudo com cadeado) e o nome "Access Control".
- Campo **Ramal** (numérico) e campo **Senha** (com botão mostrar/ocultar). Exemplo: ramal `101`, senha `Rh`.
- Aviso: "Este celular será vinculado ao setor RH · ramal 101".
- Botão **Entrar**.
- Investigar como o ramal/senha do app se relaciona com as credenciais SIP do 3CX (número do ramal, Auth ID, senha SIP, servidor). Se não forem iguais, propor como provisionar as credenciais SIP uma única vez e de forma segura, sem expô-las ao usuário.

**Tela 2 — Início do setor**
- Saudação + nome do setor ("Recursos Humanos") + selo do ramal.
- Status: "Pronto para receber chamadas" (verde) quando o registro SIP estiver ativo. Estados equivalentes para *registrando*, *sem rede* e *falha de registro*.
- Card "Porta deste setor": nome da porta, estado da fechadura e status dos equipamentos (vídeo porteiro e fechadura: Online / Instável / Offline).
- Últimas chamadas (resultado + horário) e o link "Ver tudo".
- Navegação inferior: Início, Histórico, Sair.

**Tela 3 — Chamada recebida (tela central do app)**
- Topo: "Chamada de vídeo porteiro" e um botão de som do toque (silenciar/ativar).
- **Imagem da câmera ao vivo** em destaque (~300 dp de altura), com o selo "AO VIVO", o relógio e a identificação da câmera.
- Nome da porta, a origem ("Vídeo porteiro Intelbras → ramal 101") e a contagem regressiva "expira em XX s".
- Dois botões de áudio: **Ouvir áudio** (liga o som do porteiro, com indicador de nível) e **Falar** (abre o microfone e liga também o áudio). Ao acionar qualquer um, o toque para.
- **Não existe botão "Atender"**. Há apenas dois botões redondos:
  - **Recusar** (vermelho): encerra a chamada **sem** enviar comando de abertura.
  - **Abrir porta** (verde): abre a folha de confirmação "Confirmar abertura?" com **Cancelar** e **Confirmar**. Só ao confirmar, o comando de abertura é enviado.
- Resultados: "Porta liberada", "Acesso recusado" e "Chamada não atendida" (expirou), com os botões "Voltar ao início" e "Simular nova chamada" (este último **somente no build de debug**).
- **Toque:** toque de celular tradicional ("trrrim · trrrim") seguido da voz **"Tem alguém na portaria"**, em ciclo de ~5 s, até haver resposta ou o tempo expirar. Use **arquivos de áudio próprios em `res/raw`** (toque + voz gravada), não TTS, para soar igual em todos os aparelhos.

**Tela 4 — Histórico do setor**
- Totais: autorizados, negados e expirados.
- Filtros: Todos, Autorizados, Negados, Expirados.
- Cada item: porta, resultado, responsável (ramal), data, hora e duração da chamada.
- Nesta etapa, o histórico fica **apenas local no aparelho** (armazenamento leve; sem banco de dados em servidor).

> A tela "Em chamada" que existe no protótipo **não faz parte do fluxo** e não deve ser implementada.

### 2.3 Diferenciar comando enviado de porta aberta

A interface deve diferenciar **"Comando de abertura enviado"** de **"Abertura confirmada"**. Só mostre "Porta liberada" como confirmado se existir um retorno real do equipamento. Caso contrário, mostre "Comando enviado" e deixe claro que não houve confirmação.

---

## 3. Análise obrigatória — 3CX

Tenho uma conta e uma central 3CX já configuradas. Quero reaproveitar essa infraestrutura com **meu próprio aplicativo Android**.

Investigue na documentação oficial (e indique a versão consultada):

- É possível registrar meu aplicativo diretamente como um ramal SIP do 3CX?
- É possível usar as credenciais de um ramal 3CX em um aplicativo próprio, sem os aplicativos oficiais 3CX?
- O 3CX permite o registro de clientes SIP de terceiros? Com que restrições de versão, licença, edição ou configuração?
- É possível receber chamadas originadas pelo leitor Intelbras (registrado como ramal ou tronco no 3CX)?
- É possível comunicação **bidirecional de áudio e vídeo** passando pelo 3CX? O 3CX repassa o vídeo ou faz transcodificação?
- Quais codecs e protocolos são compatíveis (áudio e vídeo)?
- O 3CX repassa o **DTMF** do app até o leitor? Em qual modo (RFC 2833/4733, SIP INFO, inband)?
- Basta um cliente SIP ou é necessária alguma API do 3CX?
- Como o 3CX trata **push** para clientes de terceiros com o app fechado? Se não houver suporte, quais alternativas existem sem serviço pago?
- É possível configurar o 3CX para não ficar no caminho da mídia (mídia direta entre leitor e app na rede local), reduzindo a latência?

Analise **separadamente**: (a) SIP direto e (b) APIs oficiais do 3CX.

**Prioridade:** a solução mais simples, estável e econômica, sem custos adicionais e sem depender de serviços pagos. Não presuma que qualquer ramal 3CX pode ser usado livremente por um cliente SIP externo.

---

## 4. Análise obrigatória — Intelbras SS 5531 MF EX

Consulte prioritariamente manuais oficiais, documentação de integração e especificações técnicas.

Investigue:

- Configuração e funcionamento do SIP, e o registro do equipamento no 3CX.
- Funcionamento do botão de chamada e a configuração do servidor SIP, do ramal e do destino da chamada.
- Codecs de áudio e vídeo suportados, resolução e taxa de quadros do vídeo na chamada.
- Protocolo de transmissão de áudio e vídeo (RTP/SRTP).
- Configuração de DTMF e diferenças entre RFC 2833/RFC 4733 e SIP INFO.
- **Formato exato do comando de abertura** e a configuração necessária no leitor para aceitá-lo.
- Limitações durante a chamada, tempo de resposta e comportamento após o acionamento da fechadura.
- Se o equipamento oferece algum **retorno** de que a fechadura foi acionada (para a seção 2.3).
- Se o equipamento envia mídia antes do atendimento (**early media / 183 Session Progress**) e se possui outro fluxo de vídeo (ex.: RTSP), apenas se documentado.

### 4.1 Ponto crítico: vídeo antes de decidir

A tela 3 mostra o vídeo **antes** de o usuário escolher Abrir porta ou Recusar, e não tem botão "Atender". Avalie e compare, com base na documentação:

1. **Early media** (vídeo/áudio antes do atendimento), se o leitor e o 3CX suportarem.
2. **Atendimento automático silencioso** quando a tela 3 abre: microfone e áudio desligados até o usuário tocar em Ouvir/Falar. Avalie o impacto no leitor (ele vai considerar a chamada atendida?) e no tempo de expiração.
3. **Fluxo de vídeo separado**, somente se o equipamento documentar essa opção.

Recomende uma opção, com vantagens e riscos, **antes** de implementar.

---

## 5. Fluxo esperado

1. O visitante pressiona o botão de chamada do leitor.
2. O leitor faz uma chamada SIP para o ramal do setor no 3CX.
3. O app, registrado nesse ramal, recebe a chamada, inclusive com a tela bloqueada ou o app em segundo plano.
4. O app toca o toque próprio e abre a tela 3 (notificação de chamada em tela cheia quando bloqueado).
5. O vídeo do visitante aparece o mais rápido possível (estratégia definida na seção 4.1).
6. O usuário pode ouvir e falar (comunicação bidirecional).
7. **Abrir porta** → confirmação → envio do DTMF correto durante a chamada → tela de resultado.
8. **Recusar** → encerra a chamada sem enviar comando de abertura.
9. Sem resposta dentro do tempo → "Chamada não atendida", encerrada e registrada no histórico.

---

## 6. Backend — funcionalidades

Implemente:

- Registro e manutenção da conexão SIP com o 3CX, com reconexão automática após perda de rede ou troca Wi-Fi ↔ 4G.
- Recebimento, atendimento, rejeição e encerramento de chamadas, e identificação do estado da chamada.
- Transmissão e recepção de áudio e vídeo.
- Controle de microfone e alto-falante (Ouvir / Falar).
- Envio de DTMF durante a chamada.
- Tratamento de chamadas perdidas, desconexões e chamadas duplicadas (uma chamada ativa por vez).
- Funcionamento em segundo plano respeitando as regras atuais do Android: **ConnectionService/Telecom** (ou o mecanismo recomendado atual), foreground service do tipo adequado **somente durante a chamada**, notificação de chamada com intent de tela cheia e as permissões exigidas pela versão do Android.
- Notificação de chamada recebida com o app fechado, quando tecnicamente possível sem serviço pago. Apresente as opções e limitações.

### 6.1 Biblioteca SIP

Avalie **PJSIP** e alternativas adequadas ao Android (ex.: Linphone SDK, baresip e outras). Compare:

| Critério | O que comparar |
|---|---|
| Estabilidade | Maturidade e uso em produção |
| Manutenção | Releases recentes, comunidade |
| Compatibilidade | Vídeo, codecs, DTMF, ICE/STUN, SRTP, Android atual |
| Licença | GPL / comercial: impacto para um app próprio |
| Peso | Tamanho no APK por ABI, consumo de memória e bateria |
| Latência | Controle de jitter buffer, aceleração de hardware de vídeo |

**Não** implemente uma solução improvisada que use apenas requisições HTTP para simular uma chamada SIP.

---

## 7. Desempenho: app leve, áudio e vídeo praticamente instantâneos

### 7.1 App leve

- Kotlin + Jetpack Compose, **sem bibliotecas desnecessárias**. Justifique cada dependência.
- Release com **R8/minify** e **shrinkResources** ativados; publicar como **App Bundle** (ou APK por ABI), para não carregar bibliotecas nativas de todas as arquiteturas.
- Compilar a biblioteca SIP **só com os codecs e módulos usados** (sem codecs, transportes ou recursos sobrando).
- **Baseline Profile** para abertura rápida do app e da tela de chamada.
- Inicialização preguiçosa: nada pesado no `Application.onCreate`, exceto o necessário para o registro SIP.
- Sem wake locks permanentes, sem polling e sem serviço em primeiro plano fora de chamadas. Em repouso, o consumo de bateria deve ser mínimo.
- Imagens/ícones em vetor; sem fontes ou assets não utilizados.
- Meta: informar o tamanho final do APK por ABI e o uso de memória em repouso e em chamada.

### 7.2 Áudio e vídeo com mínima latência

- **Manter o registro SIP ativo e pronto** para que a chamada chegue sem atraso de reconexão. Explique a estratégia de keep-alive escolhida e o custo em bateria.
- **Pré-aquecer o pipeline de mídia ao receber o INVITE**: preparar decodificador de vídeo, superfície de renderização e áudio enquanto o toque soa, sem esperar a ação do usuário.
- **Evitar transcodificação**: negociar codecs que o leitor, o 3CX e o celular suportam nativamente. Priorize os de menor latência confirmados na seção 4 (ex.: G.711 ou Opus em rede local; H.264 com **decodificação por hardware via MediaCodec**).
- **Jitter buffer pequeno e adaptativo**, ajustado para rede local, sem cortes de áudio.
- **Mídia direta** entre leitor e app quando estiverem na mesma rede, se o 3CX permitir (seção 3).
- Renderizar o vídeo em `SurfaceView` (ou equivalente de menor latência), sem cópias desnecessárias de quadros.
- Áudio em `MODE_IN_COMMUNICATION`, com cancelamento de eco e supressão de ruído do próprio aparelho quando disponíveis.
- NAT: STUN/ICE apenas se necessários; em rede local, evitar etapas que atrasem o início da mídia.
- **Medir e registrar** (logs de debug), em ms:
  - INVITE recebido → toque iniciado
  - INVITE recebido → primeiro quadro de vídeo
  - toque em Ouvir/Falar → áudio ativo
  - Abrir porta confirmado → DTMF enviado
- Metas iniciais (ajustáveis após os testes): toque em menos de 500 ms após o INVITE; primeiro quadro de vídeo em menos de 1 s; áudio ativo em menos de 300 ms após o toque em Ouvir/Falar.

---

## 8. Liberação da porta (DTMF)

A liberação acontece durante a chamada VoIP, usando DTMF, **se a documentação confirmar** essa possibilidade.

Implemente:

- Integração com o botão **Abrir porta** e a confirmação da tela 3.
- Envio do código DTMF correto, no modo confirmado (RFC 4733 ou SIP INFO).
- Confirmação visual de "comando enviado", separada de "abertura confirmada" (seção 2.3).
- Proteção contra acionamentos duplicados: botão desativado após o envio e debounce.
- Bloqueio da liberação quando não houver chamada válida e estabelecida.
- Tratamento de falha no envio, com mensagem clara e opção de tentar novamente enquanto a chamada estiver ativa.

**Segurança:**
- O código de abertura não pode aparecer em logs, telas ou mensagens de erro.
- Armazenar código e credenciais com **Android Keystore / EncryptedSharedPreferences** (ou a alternativa recomendada atual).
- Avaliar como impedir acionamentos não autorizados (ex.: exigir o desbloqueio do aparelho para liberar com a tela bloqueada).

---

## 9. Segurança e estabilidade

- Armazenamento seguro das credenciais SIP e proteção dos dados de autenticação.
- Tratamento de NAT e conectividade externa.
- Reconexão após perda de rede.
- Controle correto do ciclo de vida da chamada (sem chamadas "fantasmas" nem áudio preso após o encerramento).
- Prevenção de chamadas duplicadas.
- Permissões de câmera, microfone e notificações solicitadas no momento certo, com tratamento de recusa.
- Funcionamento com a tela bloqueada e em segundo plano, conforme as regras do Android.
- **Não** expor na internet a interface administrativa do leitor nem portas desnecessárias.

---

## 10. Testes no emulador do Android Studio (obrigatório antes do celular)

Toda a implementação deve ser testada primeiro no **emulador do Android Studio**.

- Use um AVD com uma versão recente do Android e outro com a versão mínima suportada.
- Documente a configuração do emulador: câmera (virtual ou webcam do PC), microfone do PC e rede.
- Considere que o emulador fica atrás da NAT do próprio emulador. Documente como ele alcança o 3CX e quais limitações de mídia/RTP isso causa.
- Para testar sem o leitor real, use **outro cliente SIP** registrado no 3CX para simular o leitor (chamada com vídeo e recepção de DTMF). Indique a ferramenta usada e como configurá-la.
- Teste e registre o resultado de cada cenário:
  - [ ] Login e registro SIP; perda e retorno da rede
  - [ ] Chamada recebida com o app aberto, em segundo plano e fechado
  - [ ] Chamada com a tela bloqueada
  - [ ] Toque + voz "Tem alguém na portaria" e silenciar
  - [ ] Vídeo antes da decisão (estratégia da seção 4.1)
  - [ ] Ouvir e Falar (áudio bidirecional)
  - [ ] Abrir porta → confirmação → DTMF recebido pelo cliente simulador
  - [ ] Recusar → encerra sem DTMF
  - [ ] Expiração → "Chamada não atendida"
  - [ ] Duas chamadas seguidas e chamada durante outra
  - [ ] Histórico local atualizado corretamente
  - [ ] Tempos medidos da seção 7.2
- Entregue um **relatório do emulador**: o que funcionou, o que falhou, os tempos medidos e o que depende do equipamento real.

---

## 11. Testes no meu celular e ciclo de melhorias

Depois do emulador, eu vou instalar o app no meu celular e testar com o 3CX e o leitor real.

Prepare:

- **APK de debug** e **APK de release**, com instruções de instalação (ADB ou instalação direta).
- **Logs de diagnóstico** no build de debug: tags claras por módulo (SIP, mídia, chamada, DTMF, UI), níveis configuráveis da biblioteca SIP e **nenhuma senha ou código DTMF** nos logs.
- Instruções de como coletar logs (`adb logcat` com filtros prontos) e, se viável, uma opção de exportar os logs no build de debug.
- Um roteiro curto de teste para eu seguir no celular (os mesmos cenários da seção 10).

Quando eu enviar logs, prints e observações:

1. Analise os erros encontrados e identifique a causa provável de cada um.
2. Proponha correções e melhorias, separando: **erro**, **desempenho**, **estabilidade** e **experiência de uso**.
3. Aplique as correções aprovadas com mudanças pontuais, sem quebrar a interface nem o que já funciona.
4. Informe exatamente quais arquivos foram alterados.

---

## 12. Entregáveis da análise (antes de implementar)

1. Análise da documentação oficial do 3CX (com versão).
2. Análise da documentação oficial do Intelbras SS 5531 MF EX.
3. Confirmação sobre a possibilidade de registrar um app próprio como ramal SIP.
4. Confirmação da compatibilidade de áudio e vídeo (codecs, transcodificação, latência esperada).
5. Confirmação do funcionamento do DTMF para abertura (modo, configuração, comando).
6. Estratégia recomendada para o vídeo antes da decisão (seção 4.1).
7. Comparação das bibliotecas e tecnologias (seção 6.1).
8. Arquitetura recomendada, com vantagens e limitações.
9. Estratégia de leveza e baixa latência (seção 7), com metas.
10. Lista de requisitos que só podem ser validados no equipamento real.

---

## 13. Organização do código

- Projeto Android em Kotlin, com camadas separadas:
  - `ui/` — telas Compose da seção 2 (sem lógica de SIP)
  - `call/` — estado e ciclo de vida da chamada (máquina de estados)
  - `sip/` — integração com a biblioteca SIP (isolada atrás de uma interface, para poder trocar a biblioteca)
  - `media/` — áudio, vídeo, toque
  - `door/` — envio de DTMF e regras de liberação
  - `security/` — credenciais e armazenamento seguro
  - `history/` — histórico local
- Documentar a configuração necessária no **3CX**, no **leitor Intelbras** e no **app** (README).
- A interface só conversa com o backend por meio de estados observáveis (ex.: `StateFlow`), nunca chamando a biblioteca SIP diretamente.

---

## 14. Restrições

- Não reconstruir nem redesenhar a interface definida na seção 2.
- Não criar outra central telefônica.
- Não usar Asterisk ou FreeSWITCH sem demonstrar uma necessidade real.
- Não depender do aplicativo oficial 3CX se for possível usar SIP diretamente.
- Não adicionar serviços pagos sem necessidade.
- Não desenvolver API Cloudflare nesta etapa.
- Não desenvolver banco de dados em servidor nesta etapa.
- Não criar funcionalidades fora do objetivo.
