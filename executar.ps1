# Usa o Python configurado nesta máquina; os caminhos locais não vão para o Git.
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$OutputEncoding = [Console]::OutputEncoding
$env:PYTHONIOENCODING = 'utf-8'
$configPath = Join-Path $PSScriptRoot '.local\ferramentas.json'
$pythonExe = $null
$pythonArgs = @()
if (Test-Path -LiteralPath $configPath) {
    $config = Get-Content -LiteralPath $configPath -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($config.python -and (Test-Path -LiteralPath $config.python)) { $pythonExe = $config.python }
}
if (-not $pythonExe) {
    $launcher = Get-Command py.exe -ErrorAction SilentlyContinue
    if ($launcher) {
        $pythonExe = $launcher.Source
        $pythonArgs = @('-3')
    } else {
        $command = Get-Command python -ErrorAction SilentlyContinue
        if ($command) { $pythonExe = $command.Source }
    }
}
if (-not $pythonExe) { throw 'Instale Python 3 e execute novamente. Veja o README.md.' }
Push-Location $PSScriptRoot
try {
    & $pythonExe @pythonArgs (Join-Path $PSScriptRoot 'projeto.py') @args
    $result = $LASTEXITCODE
} finally { Pop-Location }
exit $result
