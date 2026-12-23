[CmdletBinding()]
param(
    [Alias('WhatIf')][switch]$DryRun,
    [switch]$Force,
    [switch]$SalesOnly,
    [string]$Schema
)

. (Join-Path $PSScriptRoot 'demo-common.ps1')
$config = Read-DemoConfig -Preview:$DryRun
if ($PSBoundParameters.ContainsKey('Schema') -and $Schema -cne $config.DB_SCHEMA) {
    throw 'Schema yêu cầu khác DB_SCHEMA trong demo.local.env. Đã từ chối nạp dữ liệu.'
}

$port = Get-DemoPort $config 'DB_PORT'
$client = Find-LaragonTool $config 'mysql\*\bin\mysql.exe' -Preview:$DryRun
$sqlDir = Join-Path $RepoDir 'yshop-drink-boot3\sql'
$required = @(
    'vn-demo-history-cleanup.sql'
    'vn-business-refresh-fixture.sql'
    'vn-catalog-refresh-fixture.sql'
    'vn-demo-admin-data.sql'
    'vn-demo-tables.sql'
)
$optional = @(
    'demo-01-simplify-menu.sql'
    'demo-03-1-images.sql'
    'demo-03-2-shop-menu.sql'
    'demo-03-3-people.sql'
    'demo-02-sales-history.sql'
)
if ($SalesOnly) {
    $required = @('demo-02-sales-history.sql')
    $optional = @()
}
$files = foreach ($name in ($required + $optional)) {
    $file = Join-Path $sqlDir $name
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) {
        if ($name -in $required) { throw "Thiếu tệp SQL bắt buộc ($name)." }
        Write-Host "Bỏ qua $name vì tệp chưa có."
        continue
    }
    if (Select-String -LiteralPath $file -Encoding UTF8 -Pattern '(?i)(?:^|;)\s*(?:USE|SOURCE|CONNECT)\s|^\s*\\[ur.]') {
        throw "Tệp $name có lệnh đổi schema hoặc nạp tệp khác. Đã từ chối nạp dữ liệu."
    }
    $file
}

Write-Host "Schema mẫu: $($config.DB_SCHEMA) tại 127.0.0.1:$port."
if ($DryRun) {
    Write-Host "Sẽ dùng $client (mật khẩu qua MYSQL_PWD)."
    Write-Host 'Sẽ kiểm tra SELECT DATABASE() rồi nạp lần lượt từng tệp, dừng khi có lỗi.'
    $files | ForEach-Object { Write-Host "  $_" }
    return
}

if (!$Force) {
    if ($SalesOnly) {
        Write-Host 'Chỉ thay lịch sử bán hàng do demo-02 tạo đến thời điểm hiện tại. Giữ nguyên dữ liệu khác.'
    } else {
        Write-Host 'Lệnh này dọn lịch sử kiểm thử và nạp lại dữ liệu mẫu. Hãy sao lưu schema trước.'
    }
    $answer = Read-Host "Nhập tên schema $($config.DB_SCHEMA) để xác nhận"
    if ($answer -cne $config.DB_SCHEMA) {
        Write-Host 'Đã hủy. Chưa nạp dữ liệu.'
        return
    }
}

$lock = Enter-DemoLock
try {
    $selected = Invoke-DemoMySql $config $client -Query 'SELECT DATABASE()'
    if ($selected -cne $config.DB_SCHEMA) {
        throw 'MySQL đang chọn schema khác DB_SCHEMA trong demo.local.env. Đã từ chối nạp dữ liệu.'
    }
    foreach ($file in $files) {
        Write-Host "Đang nạp $(Split-Path -Leaf $file)..."
        Invoke-DemoMySql $config $client -SqlFile $file
    }
    Write-Host 'Đã nạp xong dữ liệu Tiệm Trà Nhà Gạo.'
} finally {
    $lock.Dispose()
}
