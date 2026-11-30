# Access Control — Interfone inteligente Android

App Android que recebe as chamadas do leitor facial **Intelbras SS 5531 MF EX** pelo **3CX (SIP)**. Ele mostra o vídeo do visitante antes de qualquer decisão, permite ouvir e falar, e **envia o comando de abertura da porta** por DTMF.

> **Estado:** implementado e testado no emulador. Falta testar com o 3CX e o leitor reais (ver `docs/11-pendencias-validacao.md`).

| Item | Escolha (aprovada na análise) |
|---|---|
| Interface | Kotlin + Jetpack Compose (foundation, sem Material3) — fiel ao protótipo `design/` |
| SIP | PJSIP 2.15.1 (pjsua2), compilado só com G.711 + H.264/MediaCodec |
| Vídeo antes da decisão | atendimento automático silencioso (`docs/analise/05-video-antes-decisao.md`) |
| DTMF | RFC 2833 com `#código#` (manual Intelbras) |
| App fechado | serviço em primeiro plano permanente + isenção de bateria (decisão aprovada) |
| Credenciais | arquivo de provisionamento via ADB, cifrado no Android Keystore |

## Instalação rápida no celular (Windows)

**Você precisa de:** um PC com Windows, o celular com Android 10 ou superior, um cabo USB e os dados do ramal no 3CX (ver [docs/06-configuracao-3cx.md](docs/06-configuracao-3cx.md)).

1. **Baixe este projeto:** botão verde **Code → Download ZIP** no GitHub. Extraia o ZIP. Ou use `git clone https://github.com/DomTobias/AcessControl.git`.
2. **No celular, ligue a depuração USB:**
   - *Configurações → Sobre o telefone* → toque **7 vezes** em *Número da versão*;
   - *Configurações → Sistema → Opções do desenvolvedor* → ligue **Depuração USB**.
3. **Conecte o celular ao PC** pelo cabo e aceite **"Permitir depuração USB"** na tela do celular.
4. Na pasta `instalador`, dê **dois cliques em `Instalar.bat`** e responda às perguntas:

   | Pergunta | Onde achar |
   |---|---|
   | Versão: **1) Teste** ou **2) Produção** | use **Teste** na fase de testes (grava logs) |
   | IP do 3CX, porta, ramal, **Authentication ID**, **senha SIP** | 3CX → *Users* → ramal → *IP Phone* → configurar manualmente |
   | Nome do setor, porta, IP do leitor | o que deve aparecer nas telas |
   | **Código de abertura** | o mesmo do leitor em *Desbloquear 1 por DTMF* (4 a 9 dígitos) |
   | **Senha do app** | a senha que o setor vai digitar (ex.: `Rh`) |

5. No celular, entre com o **ramal** e a **senha do app**. Pronto.

O instalador faz tudo sozinho:
- baixa o ADB do Google se ele não estiver no PC;
- escolhe o APK certo para o processador do celular;
- envia a configuração (o app cifra e apaga o arquivo);
- libera notificações, microfone e chamada em tela cheia;
- tira o app da otimização de bateria.

Nada com senha fica gravado no PC.

> Celulares Xiaomi, Samsung e Motorola: confira também, nas configurações de bateria do fabricante, "Início automático" / "Sem restrições" para o Access Control.

**Atualizar o app:** rode `Instalar.bat` de novo e responda **N** em "Configurar o celular agora?". A configuração e o histórico continuam no celular.

**Enviar logs de um teste:** dê dois cliques em `instalador\Coletar-Logs.bat`, faça o teste no celular e pressione **Ctrl+C**. O arquivo fica em `logs\`.

Sem Windows? Instale o APK de `instalador/apk/` (`app-arm64-v8a-debug.apk` serve para quase todos os celulares) e siga a seção "Configuração inicial" abaixo.

## Estrutura

```
app/src/main/java/br/com/accesscontrol/
  ui/        telas Compose (Login, Início, Histórico, Chamada) — sem lógica SIP
  call/      máquina de estados (CallReducer), CallManager, serviço, notificações, Telecom
  sip/       SipEngine (interface), simulador de debug, monitor de rede
  media/     toque (res/raw) e roteamento de áudio
  door/      montagem do DTMF e regras de liberação
  security/  Keystore, configuração provisionada, login local
  history/   histórico local (JSON)
  status/    alcance do leitor/PABX para o card "Porta deste setor"
  di/        AppGraph (injeção manual, preguiçosa)
app/src/pjsip/java/...   PjsipEngine (só compila quando o PJSIP foi gerado)
app/src/debug/           gatilho de chamada simulada por ADB (só debug)
tools/pjsip/             build reprodutível do PJSIP (Docker)
docs/                    análise, configuração 3CX/Intelbras, testes
```

## Como compilar

Requisitos: JDK 17+ (testado com 25), Android SDK com a plataforma **android-37.1**, Docker (só para gerar o PJSIP).

```bash
# 1) Biblioteca SIP (uma vez; ~5 min). Gera third_party/pjsip/{jniLibs,java}
bash tools/pjsip/build-pjsip.sh

# 2) APKs (um por ABI)
./gradlew :app:assembleDebug :app:assembleRelease
./gradlew :app:testDebugUnitTest      # 26 testes unitários
```

Saída: `app/build/outputs/apk/{debug,release}/app-<abi>-<tipo>.apk`. Celulares atuais usam **arm64-v8a**.
Sem o passo 1, o app compila mesmo assim, mostra "Biblioteca SIP não incluída" e só funciona em simulação.

> O release está assinado com a chave de debug, só para testes. Antes de distribuir, configure uma keystore própria em `app/build.gradle.kts`.

## Configuração inicial (administrador, uma vez por celular)

1. Crie `provision.json` a partir de [`docs/provision.example.json`](docs/provision.example.json), com o Auth ID e a senha SIP do 3CX, o código DTMF cadastrado no leitor e a senha do app (ex.: `Rh`).
2. Instale o APK e envie o arquivo:
   ```bash
   adb install app-arm64-v8a-release.apk
   adb shell mkdir -p /sdcard/Android/data/br.com.accesscontrol/files
   adb push provision.json /sdcard/Android/data/br.com.accesscontrol/files/
   ```
   (No debug, o pacote é `br.com.accesscontrol.debug`.)
3. Abra o app. O arquivo é validado, cifrado no Keystore e **apagado** do aparelho. Apague também a sua cópia local.
4. Entre com **ramal + senha do app**. Aceite notificações e microfone. Na tela Início, resolva os avisos amarelos: tela cheia e otimização de bateria.

Para trocar a configuração, envie um novo `provision.json`. O app pede login de novo.

## Documentação

| Documento | Conteúdo |
|---|---|
| `docs/analise/` | análise técnica 3CX + Intelbras + bibliotecas (aprovada) |
| `docs/06-configuracao-3cx.md` | o que configurar no 3CX |
| `docs/07-configuracao-intelbras-ss5531.md` | o que configurar no leitor |
| `docs/09-testes-emulador.md` | relatório dos testes no emulador |
| `docs/10-testes-dispositivo.md` | instalação, logs e roteiro de teste no celular |
| `docs/11-pendencias-validacao.md` | o que só o equipamento real confirma |

## Licenças de terceiros

- **PJSIP**: GPLv2 (uso interno aprovado). Distribuir o APK a terceiros exige GPL ou a licença comercial da Teluu.
- **Fontes** Inter, Space Grotesk e JetBrains Mono: SIL Open Font License 1.1 (subconjunto latino em `res/font`).
- **Voz do toque**: gerada uma vez com a voz pt-BR do Windows (Microsoft Maria) e gravada em `res/raw/toque_portaria.wav`. Pode ser trocada por uma gravação própria com o mesmo nome.
