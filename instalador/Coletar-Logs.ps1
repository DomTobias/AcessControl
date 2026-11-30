<#
  Coleta os logs de um teste no celular para a pasta logs\ do projeto.
  Uso: dê dois cliques em Coletar-Logs.bat, faça o teste no celular e pressione Ctrl+C ao terminar.
  Nenhuma senha ou código de abertura aparece nos logs do app.
#>
$ErrorActionPreference = 'Continue'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) { $adb = Join-Path $Root 'platform-tools\adb.exe' }
if (-not (Test-Path $adb)) { Write-Host 'ADB não encontrado. Rode o Instalar.bat primeiro.' -ForegroundColor Red; Read-Host 'Enter'; exit 1 }

$logs = Join-Path (Split-Path -Parent $Root) 'logs'
New-Item -ItemType Directory -Force -Path $logs | Out-Null
$arquivo = Join-Path $logs ('teste_' + (Get-Date -Format 'yyyy-MM-dd_HHmm') + '.txt')

& $adb logcat -c 2>$null
Write-Host ''
Write-Host "  Gravando em $arquivo" -ForegroundColor Green
Write-Host '  Faça o teste no celular agora. Pressione Ctrl+C para terminar.'
Write-Host ''
try {
    & $adb logcat -v time AC-SIP:V AC-CALL:V AC-MEDIA:V AC-DOOR:V AC-UI:V AC-PERF:V AC-SEC:V AC-PJSIP:V AndroidRuntime:E DEBUG:F '*:S' 2>$null |
        Tee-Object -FilePath $arquivo
} finally {
    # Copia também o log que o próprio app grava (build de teste).
    & $adb pull /sdcard/Android/data/br.com.accesscontrol.debug/files/logs/ (Join-Path $logs 'app') 2>$null | Out-Null
    Write-Host ''
    Write-Host "  Log salvo: $arquivo" -ForegroundColor Green
}
