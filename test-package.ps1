#   .\test-package.ps1              build fat jar and run
#   .\test-package.ps1 --settings   extra arguments go to the app
#   .\test-package.ps1 -Tests       run the unit tests
#   .\test-package.ps1 -NoRun       build only
param(
    [switch]$Tests,
    [switch]$NoRun
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

# Kill existing processes
Get-CimInstance Win32_Process -Filter "Name = 'java.exe' OR Name = 'javaw.exe'" |
    Where-Object { $_.CommandLine -like "*automation-assistant.jar*" } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force }

$mvnArgs = @("clean", "package")
if (-not $Tests) { $mvnArgs += "-DskipTests" }
& mvn @mvnArgs
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }

$jar = "target\dist\automation-assistant.jar"
if (-not (Test-Path $jar)) { throw "Build finished but $jar wasn't created" }
Write-Host "Built $jar"

if ($NoRun) { return }

# Quit from the tray menu or press Ctrl+C.
& java -jar $jar @args
