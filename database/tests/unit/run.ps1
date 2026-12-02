$ErrorActionPreference = 'Stop'

$testFiles = Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.sql' | Sort-Object Name
foreach ($testFile in $testFiles) {
    Write-Host "Running $($testFile.Name)"
    & psql -X -v ON_ERROR_STOP=1 -f $testFile.FullName
    if ($LASTEXITCODE -ne 0) {
        throw "Database unit test failed: $($testFile.Name)"
    }
}
