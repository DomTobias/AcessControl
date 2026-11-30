<#
  Instalador do Access Control (Windows).
  Uso: dê dois cliques em Instalar.bat (ou rode este script no PowerShell).

  Faz tudo:
    1. baixa o ADB (Google platform-tools) se ele não estiver instalado;
    2. encontra o celular conectado por USB (depuração USB ligada);
    3. instala o APK certo para o processador do celular, já com as permissões;
    4. cria e envia a configuração (3CX, porta, código de abertura, senha do app);
    5. libera tela cheia para chamadas e tira o app da otimização de bateria;
    6. abre o app.

  Parâmetros opcionais (automação):
    -Modo teste|producao      teste = APK de debug (logs + "Simular chamada"); producao = APK de release
    -ProvisionFile <arquivo>  usa um provision.json pronto em vez das perguntas
    -SemConfigurar            só instala (não envia configuração)
    -SemPausa                 não espera Enter no final
#>
param(
    [ValidateSet('teste', 'producao', '')]
    [string]$Modo = '',
    [string]$ProvisionFile = '',
    [switch]$SemConfigurar,
    [switch]$SemPausa
)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$Activity = 'br.com.accesscontrol.ui.MainActivity'

function Titulo($t) { Write-Host ''; Write-Host "== $t" -ForegroundColor Green }
function Info($t) { Write-Host "   $t" }
function Aviso($t) { Write-Host "   [!] $t" -ForegroundColor Yellow }
function Sair($code) {
    if (-not $SemPausa) { Write-Host ''; Read-Host 'Pressione Enter para fechar' | Out-Null }
    exit $code
}
function Falha($t) { Write-Host ''; Write-Host "   [ERRO] $t" -ForegroundColor Red; Sair 1 }

function Invoke-Adb {
    # Executa o adb e devolve a saída (stdout+stderr) como texto, sem quebrar o script.
    $old = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { $out = & $script:Adb @args 2>&1 | Out-String } finally { $ErrorActionPreference = $old }
    return $out.Trim()
}

function Ask($pergunta, $padrao = '') {
    $sufixo = if ($padrao -ne '') { " [$padrao]" } else { '' }
    $r = Read-Host "   $pergunta$sufixo"
    if ([string]::IsNullOrWhiteSpace($r)) { return $padrao }
    return $r.Trim()
}

function AskSecret($pergunta) {
    while ($true) {
        $s = Read-Host "   $pergunta" -AsSecureString
        $b = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
        try { $p = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($b) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b) }
        if ($p.Length -gt 0) { return $p }
        Aviso 'Não pode ficar vazio.'
    }
}

Write-Host ''
Write-Host '  ACCESS CONTROL - instalador' -ForegroundColor Green
Write-Host '  Interfone inteligente (3CX + Intelbras SS 5531 MF EX)'

# ------------------------------------------------------------------ 1. ADB
Titulo '1/6  Ferramenta ADB'
$cmd = Get-Command adb -ErrorAction SilentlyContinue
if ($cmd) {
    $script:Adb = $cmd.Source
    Info "Usando o ADB instalado: $script:Adb"
} else {
    $local = Join-Path $Root 'platform-tools\adb.exe'
    if (-not (Test-Path $local)) {
        Info 'ADB não encontrado. Baixando do site oficial do Google (platform-tools)...'
        $zip = Join-Path $env:TEMP 'platform-tools-latest-windows.zip'
        try {
            [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
            Invoke-WebRequest -UseBasicParsing -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $zip
            Expand-Archive -Path $zip -DestinationPath $Root -Force
            Remove-Item $zip -Force
        } catch {
            Falha "Não foi possível baixar o ADB ($($_.Exception.Message)). Verifique a internet ou instale o Android Platform Tools."
        }
    }
    $script:Adb = $local
    Info "ADB pronto: $local"
}
Invoke-Adb start-server | Out-Null

# ------------------------------------------------------------------ 2. Celular
Titulo '2/6  Celular'
while ($true) {
    $lista = Invoke-Adb devices
    $prontos = @($lista -split "`r?`n" | Where-Object { $_ -match '^\S+\s+device$' } | ForEach-Object { ($_ -split '\s+')[0] })
    $semAut = @($lista -split "`r?`n" | Where-Object { $_ -match '\sunauthorized$' })
    if ($prontos.Count -ge 1) { break }
    if ($semAut.Count -ge 1) {
        Aviso 'Celular conectado, mas sem autorização. Desbloqueie o celular e toque em "Permitir" na janela "Permitir depuração USB?".'
    } else {
        Aviso 'Nenhum celular encontrado. Faça assim:'
        Info '  a) Configurações > Sobre o telefone > toque 7 vezes em "Número da versão" (ativa as Opções do desenvolvedor);'
        Info '  b) Configurações > Sistema > Opções do desenvolvedor > ligue "Depuração USB";'
        Info '  c) Conecte o cabo USB (modo transferência de arquivos) e aceite "Permitir depuração USB".'
    }
    if ($SemPausa -or [Console]::IsInputRedirected) { Falha 'Nenhum celular pronto para instalação.' }
    $r = Read-Host '   Enter para tentar de novo (ou S para sair)'
    if ($r -match '^[sS]') { Sair 1 }
}
if ($prontos.Count -gt 1) {
    Info 'Mais de um aparelho conectado:'
    for ($i = 0; $i -lt $prontos.Count; $i++) { Info "  $($i + 1)) $($prontos[$i])" }
    $n = [int](Ask 'Número do aparelho' '1')
    $env:ANDROID_SERIAL = $prontos[$n - 1]
} else {
    $env:ANDROID_SERIAL = $prontos[0]
}
$abi = Invoke-Adb shell getprop ro.product.cpu.abi
$sdk = [int](Invoke-Adb shell getprop ro.build.version.sdk)
$versao = Invoke-Adb shell getprop ro.build.version.release
$modelo = "$(Invoke-Adb shell getprop ro.product.manufacturer) $(Invoke-Adb shell getprop ro.product.model)"
Info "Aparelho: $modelo - Android $versao (API $sdk) - $abi"
if ($sdk -lt 29) { Falha 'O Access Control precisa de Android 10 ou superior.' }

# ------------------------------------------------------------------ 3. APK
Titulo '3/6  Instalação do app'
if ($Modo -eq '') {
    Info '1) Teste  - versão de teste: grava logs para análise e tem "Simular chamada" (recomendado agora)'
    Info '2) Produção - versão final, sem logs detalhados'
    $Modo = if ((Ask 'Escolha' '1') -eq '2') { 'producao' } else { 'teste' }
}
$tipo = if ($Modo -eq 'teste') { 'debug' } else { 'release' }
$pkg = if ($Modo -eq 'teste') { 'br.com.accesscontrol.debug' } else { 'br.com.accesscontrol' }
$apkAbi = switch -Wildcard ($abi) { 'arm64*' { 'arm64-v8a' } 'armeabi*' { 'armeabi-v7a' } 'x86_64' { 'x86_64' } default { '' } }
$apk = Join-Path $Root "apk\app-$apkAbi-$tipo.apk"
if ($apkAbi -eq '' -or -not (Test-Path $apk)) { Falha "Não há APK para este processador ($abi, $tipo) na pasta instalador\apk." }
Info "Instalando $(Split-Path $apk -Leaf) ($Modo)..."
$res = Invoke-Adb install -r -g $apk
if ($res -match 'INSTALL_FAILED_UPDATE_INCOMPATIBLE') {
    Aviso 'Já existe uma versão assinada com outra chave. É preciso desinstalá-la (a configuração e o histórico do celular serão apagados).'
    if ((Ask 'Desinstalar e continuar? (S/N)' 'N') -notmatch '^[sS]') { Sair 1 }
    Invoke-Adb uninstall $pkg | Out-Null
    $res = Invoke-Adb install -r -g $apk
}
if ($res -notmatch 'Success') { Falha "Falha na instalação: $res" }
Info 'App instalado.'

# ------------------------------------------------------------------ 4. Configuração
Titulo '4/6  Configuração (3CX, porta e código de abertura)'
$remoteDir = "/sdcard/Android/data/$pkg/files"
$tmp = $null
if ($SemConfigurar) {
    Info 'Configuração pulada (-SemConfigurar).'
} else {
    if ($ProvisionFile -eq '') {
        $junto = Join-Path $Root 'provision.json'
        if (Test-Path $junto) { $ProvisionFile = $junto; Info "Usando $junto" }
    }
    if ($ProvisionFile -eq '') {
        if ((Ask 'Configurar o celular agora? (S/N) - responda N se ele já estava configurado' 'S') -match '^[sS]') {
            Info 'Dados do 3CX (Admin > Users > ramal > IP Phone > configurar manualmente):'
            $server = Ask 'Endereço IP ou nome do 3CX'
            $port = [int](Ask 'Porta SIP' '5060')
            $transport = Ask 'Transporte (tcp/udp)' 'tcp'
            $ext = Ask 'Ramal do setor' '101'
            $authId = Ask 'Authentication ID do ramal'
            $sipPwd = AskSecret 'Senha SIP do ramal (não aparece na tela)'
            Write-Host ''
            Info 'Setor e porta (aparecem nas telas do app):'
            $secName = Ask 'Nome do setor' 'Recursos Humanos'
            $secShort = Ask 'Sigla do setor' 'RH'
            $doorName = Ask 'Nome da porta' "Porta do $secShort"
            $doorLoc = Ask 'Localização da porta (opcional)' ''
            $readerHost = Ask 'IP do leitor Intelbras (para o status Online/Offline)' ''
            Write-Host ''
            Info 'Abertura (o mesmo código cadastrado no leitor em "Desbloquear 1 por DTMF"):'
            do {
                $code = AskSecret 'Código de abertura (4 a 9 dígitos)'
                $okCode = $code -match '^[0-9]{4,9}$'
                if (-not $okCode) { Aviso 'Use só números, de 4 a 9 dígitos.' }
            } until ($okCode)
            $mode = if ((Ask 'Modo DTMF no leitor (1 = RFC 2833, 2 = SIP INFO)' '1') -eq '2') { 'sip_info' } else { 'rfc2833' }
            Write-Host ''
            Info 'Senha que o usuário do setor digita no app (ex.: Rh):'
            $appPwd = AskSecret 'Senha do app'
            $timeout = [int](Ask 'Tempo para atender, em segundos (10 a 120)' '30')

            $cfg = [ordered]@{
                sip    = [ordered]@{ server = $server; port = $port; transport = $transport; extension = $ext; authId = $authId; password = $sipPwd }
                sector = [ordered]@{ name = $secName; short = $secShort }
                door   = [ordered]@{
                    name = $doorName; location = $doorLoc; readerLabel = 'Vídeo porteiro Intelbras'
                    readerHost = $readerHost; readerProbePort = 80
                    lockLabel = 'Fechadura'; lockDetail = 'Relé 1 · acionamento'; cameraLabel = "CAM · $doorName"
                }
                dtmf   = [ordered]@{ code = $code; mode = $mode }
                app    = [ordered]@{ password = $appPwd; ringTimeoutSec = $timeout }
            }
            $tmp = Join-Path $env:TEMP ("ac-provision-" + [guid]::NewGuid().ToString('N') + '.json')
            [IO.File]::WriteAllText($tmp, ($cfg | ConvertTo-Json -Depth 5), (New-Object Text.UTF8Encoding $false))
            $ProvisionFile = $tmp
            $sipPwd = $null; $appPwd = $null; $code = $null
        }
    }
    if ($ProvisionFile -ne '') {
        if (-not (Test-Path $ProvisionFile)) { Falha "Arquivo não encontrado: $ProvisionFile" }
        Invoke-Adb shell mkdir -p $remoteDir | Out-Null
        $r = Invoke-Adb push $ProvisionFile "$remoteDir/provision.json"
        if ($tmp) { Remove-Item $tmp -Force -ErrorAction SilentlyContinue }
        if ($r -notmatch 'pushed') { Falha "Não foi possível enviar a configuração: $r" }
        Info 'Configuração enviada. O app vai cifrá-la e apagar o arquivo ao abrir.'
        if (-not $tmp -and $ProvisionFile -like "$Root*") {
            Aviso "O arquivo $ProvisionFile contém senhas em texto claro."
            if ((Ask 'Apagar esse arquivo do computador agora? (S/N)' 'S') -match '^[sS]') { Remove-Item $ProvisionFile -Force; Info 'Apagado.' }
        }
    } elseif (-not $SemConfigurar) {
        Info 'Configuração mantida como estava no celular.'
    }
}

# ------------------------------------------------------------------ 5. Ajustes do sistema
Titulo '5/6  Permissões e bateria'
if ($sdk -ge 33) { Invoke-Adb shell pm grant $pkg android.permission.POST_NOTIFICATIONS | Out-Null }
Invoke-Adb shell pm grant $pkg android.permission.RECORD_AUDIO | Out-Null
Info 'Notificações e microfone: permitidos.'
Invoke-Adb shell dumpsys deviceidle whitelist "+$pkg" | Out-Null
Invoke-Adb shell cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow | Out-Null
Info 'Otimização de bateria: desativada para o app.'
if ($sdk -ge 34) {
    Invoke-Adb shell cmd appops set $pkg USE_FULL_SCREEN_INTENT allow | Out-Null
    Info 'Chamada em tela cheia (tela bloqueada): permitida.'
}
Aviso 'Xiaomi/Samsung/Motorola: confira também "Início automático"/"Sem restrições" de bateria nas configurações do fabricante.'

# ------------------------------------------------------------------ 6. Abrir
Titulo '6/6  Abrindo o app'
Invoke-Adb shell am start -n "$pkg/$Activity" | Out-Null
Write-Host ''
Write-Host '  Pronto!' -ForegroundColor Green
Info 'No celular: entre com o RAMAL e a SENHA DO APP.'
Info 'A tela Início deve mostrar "Pronto para receber chamadas" em alguns segundos.'
if ($Modo -eq 'teste') { Info 'Para enviar logs de um teste, use Coletar-Logs.bat.' }
Sair 0
