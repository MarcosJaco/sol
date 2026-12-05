<#
.SYNOPSIS
  Prepara o ambiente local da API da Sol Volta ao Mundo.

.DESCRIPTION
  1. Confia no certificado HTTPS de desenvolvimento do .NET (o Windows pede confirmacao).
  2. Cria no PostgreSQL o usuario "sol_app" (sem privilegios de administrador) e o banco "sol_viagens".
  3. Guarda a string de conexao, a chave do JWT e a senha inicial da Solange em "dotnet user-secrets",
     fora do repositorio.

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
$projetoApi = Join-Path $PSScriptRoot "Sol.Api"

function New-Segredo([int]$Bytes) {
    $b = New-Object byte[] $Bytes
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
    return ([Convert]::ToBase64String($b) -replace '[+/=]', '')
}

function Set-Segredo([string]$Chave, [string]$Valor) {
    dotnet user-secrets set $Chave $Valor --project $projetoApi | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Falha ao gravar o segredo $Chave." }
}

Write-Host ""
Write-Host "== Sol Volta ao Mundo: configuração local ==" -ForegroundColor Yellow

# 1. Certificado HTTPS ---------------------------------------------------------
Write-Host ""
Write-Host "[1/3] Certificado HTTPS de desenvolvimento" -ForegroundColor Cyan
Write-Host "      O Windows vai perguntar se confia no certificado 'localhost'. Responda Sim."
dotnet dev-certs https --trust
if ($LASTEXITCODE -ne 0) { Write-Warning "O certificado não foi marcado como confiável. O site e o cliente vão recusar a conexão até isso ser feito." }

# 2. Banco ------------------------------------------------------------------------
Write-Host ""
Write-Host "[2/3] Banco PostgreSQL" -ForegroundColor Cyan
$psql = (Get-Command psql -ErrorAction SilentlyContinue).Source
if (-not $psql) {
    $psql = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\psql.exe" -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $psql) { throw "psql não encontrado. Instale o PostgreSQL ou adicione a pasta bin dele ao PATH." }

$senhaBanco = New-Segredo 24
Write-Host "      Digite a senha do usuário '$PgSuperUsuario' do PostgreSQL (a definida na instalação)."
& $psql -h $PgHost -p $PgPorta -U $PgSuperUsuario -d postgres -q -v ON_ERROR_STOP=1 `
    -v "usuario=$UsuarioBanco" -v "senha=$senhaBanco" -v "banco=$Banco" `
    -f (Join-Path $PSScriptRoot "db\criar-banco.sql")
if ($LASTEXITCODE -ne 0) { throw "Não foi possível criar o banco. Confira a senha do '$PgSuperUsuario' e se o serviço do PostgreSQL está rodando." }
Write-Host "      Usuário '$UsuarioBanco' e banco '$Banco' prontos." -ForegroundColor Green

# 3. Segredos -------------------------------------------------------------------
Write-Host ""
Write-Host "[3/3] Segredos (dotnet user-secrets, fora do repositório)" -ForegroundColor Cyan
Set-Segredo "ConnectionStrings:Sol" "Host=$PgHost;Port=$PgPorta;Database=$Banco;Username=$UsuarioBanco;Password=$senhaBanco"
Set-Segredo "Jwt:Chave" (New-Segredo 48)
Set-Segredo "Admin:Usuario" $UsuarioAdmin

Write-Host "      Se a Solange já tiver login criado, a senha dela não muda aqui: troque pelo painel (/painel)."
$seguro = Read-Host "      Escolha a senha da área da Solange (mínimo 10 caracteres; Enter para gerar uma)" -AsSecureString
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($seguro)
try { $senhaAdmin = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }   # apaga a cópia da senha da memória
$gerada = $false
if ([string]::IsNullOrEmpty($senhaAdmin)) { $senhaAdmin = New-Segredo 12; $gerada = $true }
elseif ($senhaAdmin.Length -lt 10) { throw "A senha precisa ter pelo menos 10 caracteres." }
Set-Segredo "Admin:SenhaInicial" $senhaAdmin

Write-Host ""
Write-Host "Pronto!" -ForegroundColor Green
Write-Host "  Usuário da área da Solange: $UsuarioAdmin"
if ($gerada) { Write-Host "  Senha gerada (anote agora, ela não será mostrada de novo): $senhaAdmin" -ForegroundColor Yellow }
Write-Host "  A senha vira um hash no banco na primeira vez que a API rodar."
Write-Host ""
Write-Host "Próximos passos:"
Write-Host "  dotnet run --project api/Sol.Api      (servidor + site em https://localhost:7124)"
Write-Host "  dotnet run --project api/Sol.Cli      (cliente de terminal, em outro terminal)"
