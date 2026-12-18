[CmdletBinding()]
param([Alias('WhatIf')][switch]$DryRun)

. (Join-Path $PSScriptRoot 'demo-common.ps1')
$lock = $null
try {
    if (!$DryRun) { $lock = Enter-DemoLock }
    $files = @('admin', 'h5', 'backend', 'redis') | ForEach-Object { Join-Path $RunDir "$_.pid" }
    $found = $false
    $failures = @()
    foreach ($file in $files) {
        if (!(Test-Path -LiteralPath $file -PathType Leaf)) { continue }
        $found = $true
        try {
            Stop-RecordedDemoProcess $file -Preview:$DryRun
        } catch {
            $failures += $_.Exception.Message
        }
    }
    if (!$found) { Write-Host 'Không có tiến trình demo nào được ghi nhận để dừng.' }
    if ($failures) { throw ($failures -join [Environment]::NewLine) }
} finally {
    if ($lock) { $lock.Dispose() }
}
