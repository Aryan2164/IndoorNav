[CmdletBinding()]
param(
    [ValidateSet('demo', 'real')] [string] $Mode = 'demo',
    [switch] $NoBrowser
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$runtime = Join-Path $root '.runtime'
$records = Join-Path $runtime 'services.json'

if ($Mode -eq 'real' -and -not $env:INDOORNAV_DB_PASSWORD -and -not $env:SPRING_DATASOURCE_PASSWORD) {
    throw 'Set INDOORNAV_DB_PASSWORD for the real MySQL connection.'
}
if ($env:JAVA_HOME) {
    if (-not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        throw 'JAVA_HOME does not point to an installed JDK.'
    }
} else {
    Get-Command java.exe -ErrorAction Stop | Out-Null
}
if (-not (Test-Path -LiteralPath (Join-Path $root 'springboot-backend\.tools\apache-maven-3.9.9\bin\mvn.cmd'))) {
    Get-Command mvn.cmd -ErrorAction Stop | Out-Null
}
$python = if ($env:INDOORNAV_PYTHON) { $env:INDOORNAV_PYTHON } else { 'python.exe' }
& $python -c 'import fastapi, uvicorn, pandas, sklearn, joblib'
if ($LASTEXITCODE -ne 0) { throw 'Install the dependencies from ml-service/requirements.txt.' }

foreach ($port in 8000, 8080) {
    if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
        throw "Port $port is already listening. Use stop_all.bat for a previous IndoorNav launch."
    }
}
if (Test-Path -LiteralPath $records) {
    foreach ($owner in @(Get-Content -LiteralPath $records -Raw | ConvertFrom-Json)) {
        $existing = Get-Process -Id $owner.pid -ErrorAction SilentlyContinue
        if ($existing -and $existing.StartTime.ToUniversalTime().Ticks.ToString() -eq $owner.started) {
            throw 'A previous IndoorNav launcher process is still running. Run stop_all.bat first.'
        }
    }
}
New-Item -ItemType Directory -Path $runtime -Force | Out-Null
$previousPython = $env:INDOORNAV_PYTHON
$previousProfile = $env:SPRING_PROFILES_ACTIVE
$previousModelDirectory = $env:INDOORNAV_MODEL_DIR
$env:INDOORNAV_PYTHON = $python
$env:SPRING_PROFILES_ACTIVE = if ($Mode -eq 'real') { 'mysql' } else { 'demo' }
if (-not $env:INDOORNAV_MODEL_DIR) {
    $env:INDOORNAV_MODEL_DIR = Join-Path $root "ml-service\models\scoped\$Mode"
}

function Start-OwnedService([string] $directory, [string] $script) {
    $options = @{
        FilePath = $env:ComSpec
        ArgumentList = @('/d', '/c', $script)
        WorkingDirectory = $directory
        WindowStyle = 'Hidden'
        RedirectStandardOutput = Join-Path $runtime "$script.log"
        RedirectStandardError = Join-Path $runtime "$script.err.log"
        PassThru = $true
    }
    $child = Start-Process @options
    return @{ pid = $child.Id; started = $child.StartTime.ToUniversalTime().Ticks.ToString()
        script = $script; name = $child.ProcessName; listener = $false }
}
function Get-OwnedListener([int] $port, [hashtable] $owner) {
    foreach ($connection in @(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue)) {
        $candidate = Get-Process -Id $connection.OwningProcess -ErrorAction SilentlyContinue
        if (-not $candidate) { continue }
        $ancestor = $candidate.Id
        for ($depth = 0; $depth -lt 8 -and $ancestor -gt 0; $depth++) {
            if ($ancestor -eq $owner.pid) {
                return @{ pid = $candidate.Id; started = $candidate.StartTime.ToUniversalTime().Ticks.ToString()
                    script = $owner.script; name = $candidate.ProcessName; listener = $true }
            }
            $details = Get-CimInstance Win32_Process -Filter "ProcessId = $ancestor" -ErrorAction SilentlyContinue
            if (-not $details) { break }
            $ancestor = $details.ParentProcessId
        }
    }
    throw "Could not identify the IndoorNav-owned process for port $port."
}
function Wait-Service([string] $url, [hashtable] $owner, [switch] $RequireBuildings) {
    $deadline = (Get-Date).AddSeconds(90)
    while ((Get-Date) -lt $deadline) {
        if (-not (Get-Process -Id $owner.pid -ErrorAction SilentlyContinue)) {
            throw "$($owner.script) exited. Check the logs in $runtime."
        }
        try {
            $result = Invoke-RestMethod -Uri $url -TimeoutSec 3
            if (-not $RequireBuildings -or $result) { return }
        } catch {}
        Start-Sleep -Seconds 1
    }
    throw "Startup timed out for $url. Check the logs in $runtime."
}

$owned = @()
try {
    $ml = Start-OwnedService (Join-Path $root 'ml-service') 'start_ml_service.bat'
    $owned += $ml
    ConvertTo-Json -InputObject $owned | Set-Content -LiteralPath $records -Encoding UTF8
    Wait-Service 'http://127.0.0.1:8000/health' $ml
    $owned += Get-OwnedListener 8000 $ml
    $backend = Start-OwnedService (Join-Path $root 'springboot-backend') 'run_backend.bat'
    $owned += $backend
    ConvertTo-Json -InputObject $owned | Set-Content -LiteralPath $records -Encoding UTF8
    $address = if ($env:INDOORNAV_BIND_ADDRESS -and $env:INDOORNAV_BIND_ADDRESS -ne '0.0.0.0') {
        $env:INDOORNAV_BIND_ADDRESS
    } else { '127.0.0.1' }
    $dashboard = "http://${address}:8080"
    Wait-Service "$dashboard/api/buildings" $backend -RequireBuildings:($Mode -eq 'demo')
    $owned += Get-OwnedListener 8080 $backend
    ConvertTo-Json -InputObject $owned | Set-Content -LiteralPath $records -Encoding UTF8
    Write-Host "IndoorNav $Mode environment ready at $dashboard"
    Write-Host "Service logs are in $runtime. Run stop_all.bat to stop this launch."
    if (-not $NoBrowser) { Start-Process "$dashboard/index.html" }
} catch {
    if ($owned.Count -gt 0) { & (Join-Path $root 'stop_all.ps1') }
    throw
} finally {
    $env:INDOORNAV_PYTHON = $previousPython
    $env:SPRING_PROFILES_ACTIVE = $previousProfile
    $env:INDOORNAV_MODEL_DIR = $previousModelDirectory
}
