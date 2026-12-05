<#
.SYNOPSIS
  Prepara o computador para rodar o servidor da Sol Volta ao Mundo (Java + PostgreSQL).

.DESCRIPTION
  1. Confere se o Java 21 (ou mais novo) está instalado.
  2. Cria um certificado HTTPS para "localhost" e marca como confiável no Windows
     (o Windows pede confirmação). O navegador e o cliente de terminal passam a aceitar o HTTPS local.
  3. Cria no PostgreSQL o usuário "sol_app" (sem privilégios de administrador) e o banco "sol_viagens".
  4. Guarda a senha do banco, a chave do JWT e a senha inicial da Solange em
     %USERPROFILE%\.sol-api\segredos.properties, fora do repositório, legível só pelo seu usuário.

  Rode uma vez, a partir da pasta do projeto:
    powershell -ExecutionPolicy Bypass -File api\configurar.ps1
#>
param(
    [string]$PgHost = "localhost",
    [int]$PgPorta = 5432,
    [string]$PgSuperUsuario = "postgres",
    [string]$Banco = "sol_viagens",
    [string]$UsuarioBanco = "sol_app",
    [string]$UsuarioAdmin = "solange"
)
$ErrorActionPreference = "Stop"
$pasta = Join-Path $HOME ".sol-api"
$certificado = Join-Path $pasta "certificado-local.p12"
$certificadoPublico = Join-Path $pasta "certificado-local.cer"
$segredos = Join-Path $pasta "segredos.properties"

function New-Segredo([int]$Bytes) {
    $b = New-Object byte[] $Bytes
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
    return ([Convert]::ToBase64String($b) -replace '[+/=]', '')
}

# Valor no formato .properties: barra invertida dobrada e acentos como \uXXXX.
function ConvertTo-ValorProperties([string]$Valor) {
    $sb = New-Object Text.StringBuilder
    foreach ($c in $Valor.ToCharArray()) {
        if ($c -eq '\') { [void]$sb.Append('\\') }
        elseif ([int]$c -gt 126 -or [int]$c -lt 32) { [void]$sb.Append(('\u{0:x4}' -f [int]$c)) }
        else { [void]$sb.Append($c) }
    }
    $texto = $sb.ToString()
    if ($texto.StartsWith(' ')) { $texto = '\' + $texto }
    return $texto
}

Write-Host ""
Write-Host "== Sol Volta ao Mundo: configuração local ==" -ForegroundColor Yellow

# 1. Java -------------------------------------------------------------------------
Write-Host ""
Write-Host "[1/4] Java" -ForegroundColor Cyan
$java = Get-Command java -ErrorAction SilentlyContinue
if (-not $java) { throw "Java não encontrado. Instale o JDK 21 (por exemplo: winget install EclipseAdoptium.Temurin.21.JDK) e abra um terminal novo." }
$versao = (& cmd /c "java -version 2>&1" | Select-Object -First 1)
if ($versao -match '"(\d+)') { $principal = [int]$Matches[1] } else { $principal = 0 }
if ($principal -lt 21) { throw "É preciso o Java 21 ou mais novo. Encontrado: $versao" }
$keytool = Join-Path (Split-Path $java.Source) "keytool.exe"
if (-not (Test-Path $keytool)) { throw "keytool não encontrado ao lado do java ($keytool). Instale o JDK (não só o JRE)." }
Write-Host "      $versao" -ForegroundColor Green

New-Item -ItemType Directory -Force $pasta | Out-Null
# Só o seu usuário do Windows acessa a pasta dos segredos.
& icacls $pasta /inheritance:r /grant:r "$($env:USERNAME):(OI)(CI)F" | Out-Null

# 2. Certificado HTTPS --------------------------------------------------------------
Write-Host ""
Write-Host "[2/4] Certificado HTTPS para localhost" -ForegroundColor Cyan
if (Test-Path $certificadoPublico) {
    # Tira do Windows o certificado criado numa execução anterior.
    $antigo = New-Object Security.Cryptography.X509Certificates.X509Certificate2($certificadoPublico)
    $caminhoAntigo = "Cert:\CurrentUser\Root\$($antigo.Thumbprint)"
    if (Test-Path $caminhoAntigo) {
        Write-Host "      Removendo o certificado local anterior (o Windows pode pedir confirmação)."
        Remove-Item $caminhoAntigo
    }
}
Remove-Item $certificado, $certificadoPublico -ErrorAction SilentlyContinue
$senhaCertificado = New-Segredo 24
$env:SOL_SENHA_CERTIFICADO = $senhaCertificado
try {
    & $keytool -genkeypair -alias sol-local -keyalg RSA -keysize 2048 -validity 825 `
        -dname "CN=localhost, O=Sol Volta ao Mundo (desenvolvimento)" `
        -ext "SAN=dns:localhost,ip:127.0.0.1" -ext "EKU=serverAuth" -ext "KU=digitalSignature,keyEncipherment" `
        -keystore $certificado -storetype PKCS12 -storepass:env SOL_SENHA_CERTIFICADO 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "O keytool não conseguiu criar o certificado." }
    & $keytool -exportcert -rfc -alias sol-local -keystore $certificado -storepass:env SOL_SENHA_CERTIFICADO -file $certificadoPublico 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "O keytool não conseguiu exportar o certificado." }
} finally {
    Remove-Item Env:\SOL_SENHA_CERTIFICADO -ErrorAction SilentlyContinue
}
Write-Host "      O Windows vai perguntar se confia no certificado 'localhost'. Responda Sim."
Import-Certificate -FilePath $certificadoPublico -CertStoreLocation Cert:\CurrentUser\Root | Out-Null
Write-Host "      Certificado criado e marcado como confiável (vale 825 dias)." -ForegroundColor Green

# 3. Banco ------------------------------------------------------------------------
Write-Host ""
Write-Host "[3/4] Banco PostgreSQL" -ForegroundColor Cyan
$psql = (Get-Command psql -ErrorAction SilentlyContinue).Source
if (-not $psql) {
    $psql = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\psql.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int](Split-Path (Split-Path (Split-Path $_.FullName)) -Leaf) } -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $psql) { throw "psql não encontrado. Instale o PostgreSQL ou adicione a pasta bin dele ao PATH." }

$senhaBanco = New-Segredo 24
Write-Host "      Digite a senha do usuário '$PgSuperUsuario' do PostgreSQL (a definida na instalação)."
& $psql -h $PgHost -p $PgPorta -U $PgSuperUsuario -d postgres -q -v ON_ERROR_STOP=1 `
    -v "usuario=$UsuarioBanco" -v "senha=$senhaBanco" -v "banco=$Banco" `
    -f (Join-Path $PSScriptRoot "db\criar-banco.sql")
if ($LASTEXITCODE -ne 0) { throw "Não foi possível criar o banco. Confira a senha do '$PgSuperUsuario' e se o serviço do PostgreSQL está rodando." }
Write-Host "      Usuário '$UsuarioBanco' e banco '$Banco' prontos." -ForegroundColor Green

# 4. Segredos ---------------------------------------------------------------------
Write-Host ""
Write-Host "[4/4] Segredos (fora do repositório)" -ForegroundColor Cyan
Write-Host "      Se a Solange já tiver login criado, a senha dela não muda aqui: troque pelo painel (/painel)."
$seguro = Read-Host "      Escolha a senha da área da Solange (mínimo 10 caracteres; Enter para gerar uma)" -AsSecureString
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($seguro)
try { $senhaAdmin = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }   # apaga a cópia da senha da memória
$gerada = $false
if ([string]::IsNullOrEmpty($senhaAdmin)) { $senhaAdmin = New-Segredo 12; $gerada = $true }
elseif ($senhaAdmin.Length -lt 10) { throw "A senha precisa ter pelo menos 10 caracteres." }

$conteudo = @(
    "# Gerado por api/configurar.ps1 em $(Get-Date -Format 'dd/MM/yyyy HH:mm'). NUNCA coloque este arquivo no Git."
    "spring.datasource.url=jdbc:postgresql://${PgHost}:$PgPorta/$Banco"
    "spring.datasource.username=$UsuarioBanco"
    "spring.datasource.password=$senhaBanco"
    "sol.jwt.chave=$(New-Segredo 48)"
    "sol.admin.usuario=$(ConvertTo-ValorProperties $UsuarioAdmin)"
    "sol.admin.senha-inicial=$(ConvertTo-ValorProperties $senhaAdmin)"
    "sol.certificado.senha=$senhaCertificado"
)
Set-Content -Path $segredos -Value $conteudo -Encoding ASCII
Write-Host "      Gravado em $segredos" -ForegroundColor Green

Write-Host ""
Write-Host "Pronto!" -ForegroundColor Green
Write-Host "  Usuário da área da Solange: $UsuarioAdmin"
if ($gerada) { Write-Host "  Senha gerada (anote agora, ela não será mostrada de novo): $senhaAdmin" -ForegroundColor Yellow }
Write-Host "  A senha vira um hash no banco na primeira vez que o servidor rodar."
Write-Host ""
Write-Host "Próximos passos (na pasta api):"
Write-Host "  .\mvnw.cmd package                      (compila e roda os testes)"
Write-Host "  java -jar sol-api\target\sol-api.jar    (servidor + site em https://localhost:7124)"
Write-Host "  java -jar sol-cli\target\sol-cli.jar    (cliente de terminal, em outro terminal)"
