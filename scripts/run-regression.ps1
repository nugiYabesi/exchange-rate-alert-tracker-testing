$ErrorActionPreference = 'Continue'
New-Item -ItemType Directory -Force -Path evidence | Out-Null

if (-not $env:ADMIN_EMAIL -or -not $env:ADMIN_PASSWORD) {
  Write-Host 'Set ADMIN_EMAIL and ADMIN_PASSWORD environment variables first.'
  exit 1
}

try {
  Invoke-WebRequest -UseBasicParsing 'http://localhost:8081/api/currencies/all' -TimeoutSec 5 | Out-Null
} catch {
  Write-Host 'Backend is not reachable on http://localhost:8081. Start it first.'
  exit 1
}

Write-Host '=== 1/4 UNIT ==='
mvn -B test 2>&1 | Tee-Object -FilePath evidence\regression-unit.log | Out-Null
$unitTests = 0
$unitFail = 0
Get-ChildItem target\surefire-reports\*.txt | ForEach-Object {
  $text = Get-Content $_.FullName -Raw
  if ($text -match 'Tests run: (\d+), Failures: (\d+), Errors: (\d+)') {
    $unitTests += [int]$Matches[1]
    $unitFail += [int]$Matches[2] + [int]$Matches[3]
  }
}
Write-Host "UNIT: $($unitTests - $unitFail) passed, $unitFail failed"

Write-Host '=== 2/4 FUNCTIONAL ==='
$f = node scripts/functional-test.mjs 2>&1 | Tee-Object -FilePath evidence\regression-functional.log
$fm = [regex]::Match(($f -join "`n"), 'TOTAL: (\d+) passed, (\d+) failed')
$fPass = [int]$fm.Groups[1].Value
$fFail = [int]$fm.Groups[2].Value
Write-Host "FUNCTIONAL: $fPass passed, $fFail failed"

Write-Host '=== 3/4 ADMIN ==='
$a = node scripts/admin-test.mjs 2>&1 | Tee-Object -FilePath evidence\regression-admin.log
$am = [regex]::Match(($a -join "`n"), 'ADMIN SUMMARY: (\d+)/(\d+) passed')
$aPass = [int]$am.Groups[1].Value
$aTotal = [int]$am.Groups[2].Value
Write-Host "ADMIN: $aPass/$aTotal passed"

Write-Host '=== 4/4 INTEGRATION ==='
$i = node scripts/integration-test.mjs 2>&1 | Tee-Object -FilePath evidence\regression-integration.log
$im = [regex]::Match(($i -join "`n"), 'TOTAL: (\d+) passed, (\d+) failed')
$iAssert = [int]$im.Groups[1].Value
$iFail = [int]$im.Groups[2].Value
$iIds = ($i | Select-String -Pattern '^IT-\d+' | ForEach-Object { ($_.Line -split ' ')[0] -replace 'a$|b$', '' } | Sort-Object -Unique)
$iScen = $iIds.Count
Write-Host "INTEGRATION: $iScen scenarios ($iAssert assertions) passed, $iFail failed"

$totalPass = ($unitTests - $unitFail) + $fPass + $aPass + $iScen
$totalFail = $unitFail + $fFail + ($aTotal - $aPass) + $iFail
Write-Host ''
Write-Host "REGRESSION SUMMARY: $totalPass passed, $totalFail failed"
