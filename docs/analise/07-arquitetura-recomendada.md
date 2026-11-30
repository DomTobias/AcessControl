# 07 — Arquitetura recomendada

```
Leitor SS 5531 MF EX ──SIP──► 3CX V20 ──SIP──► App (ramal 101)
        │                                          ▲
        └────── RTP áudio/vídeo direto (LAN) ──────┘   (PBX delivers audio OFF, sem gravação)
```

## Camadas (seção 13)
| Pacote | Responsabilidade |
|---|---|
| `ui/` | Telas Compose (Login, Início, Chamada, Histórico). Só observa `StateFlow` e envia intenções |
| `call/` | `CallManager` + máquina de estados (`Idle → Incoming → Connected(muted) → DoorConfirm → DoorCommandSent / Declined / Missed → Ended`), timer de expiração, uma chamada por vez (a segunda recebe `486 Busy Here`) |
| `sip/` | `SipEngine` (interface) + `PjsipEngine`: registro, keep-alive, INVITE/200/BYE, DTMF, eventos → `Flow` |
| `media/` | áudio (`MODE_IN_COMMUNICATION`, AEC/NS do aparelho), superfície de vídeo, toque + voz (`res/raw`) |
| `door/` | `DoorController`: validação de estado, debounce, envio `#código#`, resultado "Comando enviado" |
| `security/` | credenciais SIP e código DTMF cifrados com **Android Keystore (AES-GCM)** + DataStore. (`EncryptedSharedPreferences` foi descontinuado pelo AndroidX) |
| `history/` | histórico local em arquivo JSON pequeno (sem Room → menos peso) |
| `telecom/` (novo, dentro de `call/`) | `ConnectionService` *self-managed* + notificação de chamada com full-screen intent |
| `di/` | injeção manual (um `AppGraph`), sem Hilt/Dagger → menos peso e inicialização mais rápida |

## Android: chamadas em segundo plano
- **Telecom self-managed `ConnectionService`**: integra com o sistema (prioridade de áudio, Bluetooth, chamadas GSM concorrentes).
- **Notificação de chamada** (`NotificationCompat.CallStyle`) com **full-screen intent** → tela 3 sobre a tela bloqueada (`setShowWhenLocked`/`setTurnScreenOn`). No Android 14+, `USE_FULL_SCREEN_INTENT` precisa de autorização do usuário: o app verifica e orienta.
- **FGS `phoneCall`** durante a chamada (microfone + mídia).

## ⚠️ Decisão necessária: receber chamadas com o app fechado
Sem push do 3CX para apps de terceiros, a única forma sem servidor extra é **manter o registro SIP vivo**. No Android atual isso exige:
- **Serviço em primeiro plano permanente** (tipo `specialUse`, notificação discreta "Pronto para receber chamadas"), **mais**
- **Isenção de otimização de bateria** (o usuário autoriza uma vez), **mais**
- **SIP sobre TCP** com keep-alive (CRLF a cada ~90–120 s; re-REGISTER conforme o expires do 3CX). Uma conexão TCP persistente e ociosa gasta muito pouca bateria, porque o rádio só acorda nos keep-alives.

Isso **contraria** a regra 7.1 ("sem serviço em primeiro plano fora de chamadas"). Sem isso, o Android (Doze/App Standby) suspende a rede e o processo, e **as chamadas não chegam** com o app fechado ou a tela desligada por muito tempo.

| Opção | Recebe com app fechado | Custo | Recomendação |
|---|---|---|---|
| A. FGS permanente + isenção de bateria + TCP keep-alive | **sim** (confiável num celular dedicado ao setor) | ~1–3 %/dia de bateria **[estimativa, a medir]** | **Recomendada** |
| B. Sem FGS (cumpre a 7.1 à risca) | **não confiável**: só com o app aberto ou recém-usado | mínimo | só se for aceitável perder chamadas |
| C. Gateway de push (Flexisip + FCM) | sim | outro servidor no caminho SIP; mais complexo | não (seção 14) |

## Plano B se o 3CX não repassar vídeo
O leitor tem 2 contas SIP e "chamada direta para outro dispositivo SIP". Alternativa: o leitor chama o **IP do celular diretamente** (SIP P2P na LAN), mantendo o 3CX para o resto. Isso exige IP fixo/reservado no DHCP para o celular e só funciona na LAN. **Só seria proposto após o teste e com sua aprovação.**

## Credenciais: login "101 / Rh" × SIP
- As credenciais SIP do 3CX (Auth ID + senha gerada) **não** são "101 / Rh".
- Proposta: **provisionamento único pelo administrador**. Um arquivo de configuração `provision.json` (servidor, porta, ramal, Auth ID, senha SIP, código DTMF, nome do setor/porta, senha do app) é enviado ao celular por **ADB** (`adb push` + intent de importação, só com o cabo e a depuração habilitada). O app importa, cifra no Keystore e **apaga o arquivo**. Nenhuma tela nova.
- Login "Ramal 101 / Senha Rh" = **senha local do app** (hash PBKDF2), conferida contra o que foi provisionado. Libera o uso do app e inicia o registro SIP. O usuário nunca vê a senha SIP.
- Alternativa (exige sua aprovação): tela "Configuração do administrador" no mesmo estilo do login.

## Dependências previstas (justificadas)
| Dependência | Motivo |
|---|---|
| Kotlin stdlib + coroutines | `StateFlow`, concorrência |
| Jetpack Compose (BOM) + material3 | UI exigida |
| activity-compose, lifecycle-runtime-compose | integração Compose/ciclo de vida |
| core-ktx | `NotificationCompat.CallStyle`, compat |
| datastore-preferences | armazenamento leve das configurações cifradas |
| profileinstaller | Baseline Profile |
| PJSIP (`.so` próprio) | SIP/RTP/H.264 |
| **Não usados:** Hilt, Room, Retrofit, Coil, Navigation (navegação simples por estado), Firebase |
