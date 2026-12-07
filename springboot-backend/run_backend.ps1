# Run the same backend configuration as the batch launcher.
& (Join-Path $PSScriptRoot 'run_backend.bat')
exit $LASTEXITCODE
