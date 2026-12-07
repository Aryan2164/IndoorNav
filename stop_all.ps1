$records = Join-Path $PSScriptRoot '.runtime\services.json'
if (-not (Test-Path -LiteralPath $records)) {
    Write-Host 'No recorded IndoorNav service processes.'
    return
}
$owned = @(Get-Content -LiteralPath $records -Raw | ConvertFrom-Json)
$remaining = @()
foreach ($owner in ($owned | Sort-Object listener -Descending)) {
    $service = Get-Process -Id $owner.pid -ErrorAction SilentlyContinue
    if (-not $service -or $service.ProcessName -ne $owner.name -or
        $service.StartTime.ToUniversalTime().Ticks.ToString() -ne $owner.started) { continue }
    if ($owner.script -notin @('start_ml_service.bat', 'run_backend.bat')) { continue }
    try {
        if ($owner.listener) {
            Stop-Process -Id $service.Id -ErrorAction Stop
            $service.WaitForExit(5000) | Out-Null
        } else {
            taskkill.exe /PID $service.Id /T /F 2>$null | Out-Null
        }
    } catch {}
    $stillRunning = Get-Process -Id $owner.pid -ErrorAction SilentlyContinue
    if ($stillRunning -and $stillRunning.StartTime.ToUniversalTime().Ticks.ToString() -eq $owner.started) {
        $remaining += $owner
    }
}
if ($remaining.Count -gt 0) {
    ConvertTo-Json -InputObject $remaining | Set-Content -LiteralPath $records -Encoding UTF8
    throw 'Some recorded IndoorNav services could not be stopped.'
}
Remove-Item -LiteralPath $records
Write-Host 'Recorded IndoorNav services stopped.'
