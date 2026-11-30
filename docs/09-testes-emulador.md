# 09 — Testes no emulador do Android Studio (relatório)

Data: 30/11/2026 · Build: 0.3.0 (debug e release) · PJSIP 2.15.1

## Configuração
| Item | Valor |
|---|---|
| AVD 1 (Android recente) | Pixel 7 · **Android 16 (API 36)** · x86_64 · Google Play |
| AVD 2 (versão mínima, API 29) | **não executado**: imagem de sistema API 29 não instalada nesta máquina (ver "Pendências") |
| Câmera | não usada (o app só recebe vídeo) |
| Microfone | microfone do PC (padrão do emulador) |
| Rede | NAT do emulador (10.0.2.x); o host fica em `10.0.2.2` |
| PABX | **sem acesso ao 3CX real** nesta etapa; `provision.json` de teste aponta para `10.0.2.2:5060` (sem central) |
| Simulador do leitor | **simulador interno do build de debug** (botão "Simular chamada" ou `adb shell am broadcast -n br.com.accesscontrol.debug/br.com.accesscontrol.debug.DebugSimulateReceiver`): percorre o mesmo fluxo do app com quadro de vídeo de teste e recepção de DTMF |

### Por que não houve chamada SIP real
O PROMPT prevê outro cliente SIP registrado **no 3CX** simulando o leitor. Este ambiente não tem acesso à sua central. O motor PJSIP foi validado até o registro (inicialização, TCP, retry, troca de rede). Chamada SIP real, mídia e DTMF atravessando o 3CX ficam para o próximo passo, no seu ambiente (roteiro abaixo).

### NAT do emulador (limitação para o teste com o 3CX)
- O emulador alcança o 3CX da LAN pelo NAT do próprio emulador. **SIP sobre TCP funciona**, porque o app abre a conexão.
- O **RTP de entrada** só chega se o 3CX encaminhar a mídia (*PBX delivers audio* **ligado** no ramal de teste), porque o SDP anuncia `10.0.2.15`, inalcançável. No emulador, ligue a opção. No celular real, desligue.

## Resultados
| # | Cenário | Resultado | Observações |
|---|---|---|---|
| 1 | Login e registro SIP | ✅ login / ⚠️ registro | Provisionamento cifrado, arquivo apagado, login local ok. PJSIP carrega e tenta registrar via TCP; sem central → "Falha de registro · 503" mostrado na tela e na notificação |
| 2 | Perda e retorno de rede | ✅ | "Sem rede" → ao voltar, novo REGISTER **imediato** (sem esperar o retry). Troca dados→Wi-Fi sem crash |
| 3 | Chamada com app aberto | ✅ | Tela 3 abre direto; notificação discreta (sem cobrir o vídeo) |
| 4 | Chamada com app em segundo plano | ✅ | Notificação flutuante "Tem alguém na portaria" com **Recusar / Ver chamada** (comportamento padrão do Android com o celular desbloqueado) |
| 5 | Chamada com app fechado | ✅ (serviço) | Serviço em primeiro plano permanente ativo (`types=specialUse`); BootReceiver religa após reiniciar. Matar o processo à força não foi testado |
| 6 | Chamada com a tela bloqueada | ✅ | Tela apagada → a chamada **acende a tela** e abre a tela 3 sobre o bloqueio |
| 6b | Abrir porta com o celular bloqueado (PIN) | ✅ | Pede o PIN; o DTMF só sai **depois** do desbloqueio |
| 7 | Toque + voz e silenciar | ✅ | Toque em 16–35 ms; "Som ativo"/"Ativar som"; Ouvir/Falar param o toque |
| 8 | Vídeo antes da decisão | ✅ (simulado) | Quadro de teste aparece sem tocar em nada; proporção preservada; selo AO VIVO, relógio, câmera |
| 9 | Ouvir e Falar | ✅ (simulado) | Estados e indicador de nível ok; áudio real depende do 3CX |
| 10 | Abrir porta → confirmação → DTMF | ✅ (simulado) | Folha "Confirmar abertura?" → `#código#` (6 dígitos) recebido pelo simulador; resultado **"Comando enviado"** (não "Porta liberada") |
| 11 | Recusar → sem DTMF | ✅ | Encerra sem DTMF; histórico "Negado" |
| 12 | Expiração | ✅ | 30 s → "Chamada não atendida", BYE, histórico "Expirado" |
| 13 | Duas chamadas seguidas / chamada durante outra | ✅ | Nova chamada logo após o resultado ok; 2ª chamada simultânea recusada (486), a 1ª segue |
| 14 | Histórico local | ✅ | Totais, filtros, período, data/hora/duração corretos |
| 15 | Tempos (seção 7.2) | ✅ parcial | Ver tabela abaixo |
| — | Build de release (R8) | ✅ | Encontrados e corrigidos 2 problemas de regras R8 × JNI do PJSIP |

## Tempos medidos (log `AC-PERF`, emulador, simulação)
| Métrica | Meta | Emulador |
|---|---|---|
| INVITE → toque | < 500 ms | **16–35 ms** |
| INVITE → 1º quadro de vídeo | < 1000 ms | **772–817 ms** (simulador; o real depende do quadro-chave do leitor) |
| Ouvir/Falar → áudio ativo | < 300 ms | só mede com PJSIP real (nível 0→1, sem renegociação) |
| Confirmar → DTMF enviado | < 200 ms | **35 ms** (simulador) |
| APK release arm64 / armeabi-v7a / x86_64 | registrar | **9,45 / 6,99 / 9,30 MB** |
| Memória em repouso (release) | < 60 MB | **36 MB PSS** |
| Memória em chamada | < 150 MB | a medir no celular (o simulador não decodifica H.264) |

## Defeitos encontrados e corrigidos durante o teste
| Defeito | Causa | Correção |
|---|---|---|
| Ícone de telefone deformado | flags de arco SVG compactas (`01`) mal lidas pelo PathParser | `expandArcFlags()` + teste |
| PJSIP não carregava | script copiava a `libpjsua2.so` de C#/Xamarin (sem JNI) | build só da variante Java + verificação de símbolos JNI |
| Motor PJSIP ausente no APK | fonte Kotlin declarada como Java no AGP 9 | `kotlin.srcDir` |
| Crash ao iniciar (assert `regc`) | `handleIpChange` na primeira rede, antes do registro | só migra IP depois do 1º registro; antes, re-REGISTER |
| Crash no release | R8 removia callbacks Java procurados pelo SWIG por nome | regras `-keepclassmembers` para callbacks dos directors |
| Notificação cobria o vídeo | canal de alta prioridade com o app aberto | canal discreto quando a tela 3 já está aberta |

## Depende do equipamento real
Registro no 3CX, vídeo do leitor atravessando o 3CX, áudio bidirecional, DTMF chegando ao leitor e acionando o relé, quadro-chave rápido, bateria em repouso. Ver `11-pendencias-validacao.md`.

## Pendências desta etapa
- **AVD API 29**: instale a imagem *Android 10 (API 29) x86_64* no Android Studio (*Device Manager → Create device*) e repita os cenários 1–14 com o APK debug x86_64.
- **Teste com outro cliente SIP no 3CX** (ex.: Linphone desktop com vídeo, ou MicroSIP para áudio/DTMF), configurado como um ramal 190 que chama o 101. O Linphone mostra os DTMF recebidos no log.
