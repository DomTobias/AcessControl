# 10 — Testes no celular real

## Instalação
```bash
# celular com "Depuração USB" ativa (Opções do desenvolvedor)
adb devices
adb install -r app-arm64-v8a-debug.apk          # debug: logs detalhados + "Simular chamada"
adb shell mkdir -p /sdcard/Android/data/br.com.accesscontrol.debug/files
adb push provision.json /sdcard/Android/data/br.com.accesscontrol.debug/files/
```
Sem cabo: copie o APK para o celular e abra-o (permita "instalar apps desconhecidos"). O `provision.json` ainda precisa do ADB.
Para o release: `app-arm64-v8a-release.apk` e pacote `br.com.accesscontrol`.

Depois do login, na tela Início:
- aceite **notificações** e **microfone**;
- toque nos avisos amarelos: **tela cheia** e **otimização de bateria → Não otimizar**;
- Xiaomi/Samsung/Motorola: também deixe o app sem restrição de "início automático/segundo plano" nas configurações de bateria do fabricante.

## Coleta de logs
```bash
adb logcat -c
adb logcat -v time AC-SIP:V AC-CALL:V AC-MEDIA:V AC-DOOR:V AC-UI:V AC-PERF:V AC-SEC:V AC-PJSIP:V *:S > logs/teste_AAAA-MM-DD_HHMM.txt
```
- Só os tempos: `adb logcat -s AC-PERF`
- Arquivo gravado pelo próprio app (debug):
  `adb pull /sdcard/Android/data/br.com.accesscontrol.debug/files/logs/ logs/`
- Nunca aparecem senhas, Auth ID ou código DTMF. O log do PJSIP mascara dígitos DTMF e o `response=` da autenticação.

## Roteiro (mesmos cenários de `09-testes-emulador.md`, agora com 3CX + leitor)
1. Login → Início mostra **"Pronto para receber chamadas"** em até 5 s.
2. Botão do leitor com o app aberto → tela 3, toque, **vídeo sem tocar em nada**.
3. Repetir com o app em segundo plano, depois **fechado** (deslize nos recentes) e com a **tela apagada**.
4. **Ouvir** → ouve o visitante; **Falar** → o visitante ouve você. Verificar eco.
5. **Abrir porta → Confirmar** → a fechadura aciona? Em quanto tempo? A chamada cai sozinha?
6. **Recusar** → a porta não abre.
7. Não fazer nada por 30 s → "Chamada não atendida".
8. Duas chamadas seguidas e uma segunda durante a primeira.
9. Desligar e religar o Wi-Fi; trocar para 4G (se houver acesso externo).
10. Deixar 8 h em repouso e anotar a % de bateria.

## Ficha de retorno (copiar para cada teste)
```
Data/hora:
Modelo do celular / Android:
Rede (Wi-Fi local / 4G / externa):
Cenário nº:
O que aconteceu:
O que era esperado:
Tempo percebido (toque / vídeo / áudio / porta):
Arquivo de log:
Print/vídeo:
```

## Análise
Erros e melhorias são classificados em **erro**, **desempenho**, **estabilidade** e **experiência de uso**. Cada correção informa exatamente os arquivos alterados.
