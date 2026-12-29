<#
.SYNOPSIS
Tạo cơ sở dữ liệu Shop Drink cho một quán mới: nạp dữ liệu gốc, chạy migration theo đúng thứ tự rồi dọn dữ liệu mẫu.

.DESCRIPTION
Mật khẩu MySQL chỉ đọc từ biến môi trường (mặc định YSHOP_DB_PASSWORD), không nhận qua tham số và không in ra màn hình.
Script từ chối chạy nếu cơ sở dữ liệu đã có bảng. Gặp lỗi thì dừng ngay và nêu tên tệp.

.EXAMPLE
$secure = Read-Host 'Mật khẩu MySQL' -AsSecureString
$env:YSHOP_DB_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password
.\install-new-shop.ps1 -Database shop_drink -User root -MySqlPath 'C:\laragon\bin\mysql\mysql-8.4.3-winx64\bin\mysql.exe'
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$MySqlPath,
    [string]$HostName = '127.0.0.1',
    [ValidateRange(1, 65535)][int]$Port = 3306,
    [string]$User = 'root',
    [string]$PasswordVariable = 'YSHOP_DB_PASSWORD'
)

$ErrorActionPreference = 'Stop'
$sqlDir = Join-Path (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)) 'sql'

# Thứ tự quan trọng. Các bảng VietQR và cột giao hàng để trống, nhưng báo cáo và màn hình quầy đọc chúng.
$required = @(
    'yixiang-drink-open.sql'
    'qr-01-store-table.sql'
    'vnd-03-widen-money.sql'
    'ord-02-guest-order.sql'
    'del-02-delivery-order.sql'
    'pay-02-guest-vietqr.sql'
    'pay-03-simulated-vietqr-events.sql'
    'pay-04-vietqr-review.sql'
    'pos-01-guest-preparation.sql'
    'pos-03-guest-cash.sql'
    'pos-04-guest-cancel.sql'
    'pos-05-guest-bank-transfer.sql'
    'pos-06-counter-order.sql'
    'pos-07-counter-permission.sql'
    'prn-03-guest-label-queue.sql'
    'prn-04-guest-label-attempt.sql'
    'pos-08-settlement.sql'
    'pos-10-cash-shift.sql'
    'ban-02-table-service.sql'
    'gio-01-shop-hours.sql'
    'ban-03-split-payment.sql'
    'pl-01-shop-policy.sql'
    'pay-05-payos.sql'
    'pay-06-vietqr-reconcile.sql'
    'ban-04-partial-refund.sql'
    'loc-03-file-domain.sql'
    'loc-04-default-option-label.sql'
    'sec-02-disable-sample-sms.sql'
    'release-01-new-shop.sql'
)
$optional = @('loc-04-default-option-label.sql')

if ($Database -notmatch '^[A-Za-z0-9_-]{1,64}$') {
    throw 'Tên cơ sở dữ liệu chỉ được chứa chữ không dấu, số, dấu gạch dưới và dấu gạch ngang.'
}
if ($Database -match '(?i)fixture|demo') {
    throw 'Tên cơ sở dữ liệu có chữ "fixture" hoặc "demo". Đặt tên khác để không nhầm với bản trình diễn.'
}
if ($HostName -notmatch '^[A-Za-z0-9._:-]+$' -or $User -notmatch '^[A-Za-z0-9._@-]+$') {
    throw 'Địa chỉ máy chủ hoặc tên đăng nhập MySQL có ký tự không hợp lệ.'
}
if (!(Test-Path -LiteralPath $MySqlPath -PathType Leaf)) {
    throw "Không thấy mysql.exe tại $MySqlPath."
}
$password = [Environment]::GetEnvironmentVariable($PasswordVariable)
if ($null -eq $password) { throw "Đặt mật khẩu MySQL vào biến môi trường $PasswordVariable rồi chạy lại." }

$files = foreach ($name in $required) {
    $file = Join-Path $sqlDir $name
    if (Test-Path -LiteralPath $file -PathType Leaf) { $file }
    elseif ($name -in $optional) { Write-Host "Bỏ qua $name vì bộ cài này không có tệp đó." }
    else { throw "Thiếu tệp $name trong $sqlDir. Chưa thay đổi gì." }
}

$arguments = @('--no-defaults', '--protocol=TCP', "--host=$HostName", "--port=$Port", "--user=$User",
    '--connect-timeout=10', '--default-character-set=utf8mb4', '--max-allowed-packet=64M', '--batch', '--skip-column-names')

function Invoke-MySqlQuery {
    param([string]$Query)
    # PowerShell 5.1 biến dòng stderr của chương trình ngoài thành lỗi, nên đọc riêng hai luồng.
    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.FileName = $MySqlPath
    $info.Arguments = ($arguments -join ' ') + ' --execute="' + $Query + '"'
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.StandardOutputEncoding = [Text.Encoding]::UTF8
    $info.StandardErrorEncoding = [Text.Encoding]::UTF8
    $process = [Diagnostics.Process]::Start($info)
    $errorText = $process.StandardError.ReadToEndAsync()
    $output = $process.StandardOutput.ReadToEnd()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw "MySQL báo lỗi: $($errorText.Result.Trim())" }
    return $output.Trim()
}

function Invoke-MySqlFile {
    param([string]$File)
    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.FileName = $MySqlPath
    $info.Arguments = ($arguments + $Database) -join ' '
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.StandardOutputEncoding = [Text.Encoding]::UTF8
    $info.StandardErrorEncoding = [Text.Encoding]::UTF8
    $process = [Diagnostics.Process]::Start($info)
    $errorText = $process.StandardError.ReadToEndAsync()
    $outputText = $process.StandardOutput.ReadToEndAsync()
    # Chép nguyên byte của tệp để tiếng Việt không bị đổi bảng mã.
    $stream = [IO.File]::OpenRead($File)
    try {
        $stream.CopyTo($process.StandardInput.BaseStream)
    } catch [IO.IOException] {
        # mysql.exe thoát sớm vì câu lệnh lỗi. Mã thoát bên dưới cho biết lý do.
    } finally {
        $stream.Dispose()
        try { $process.StandardInput.Close() } catch [IO.IOException] { }
    }
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) {
        throw "Dừng ở tệp $(Split-Path -Leaf $File). MySQL báo: $($errorText.Result.Trim())"
    }
}

$previousPassword = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = $password

    $version = Invoke-MySqlQuery 'SELECT VERSION()'
    if ($version -notmatch '^(\d+)\.' -or [int]$Matches[1] -lt 8 -or $version -match 'MariaDB') {
        throw "Cần MySQL 8 trở lên. Máy chủ đang chạy $version."
    }

    $tables = Invoke-MySqlQuery "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$Database'"
    if ([int]$tables -gt 0) {
        throw "Cơ sở dữ liệu $Database đã có $tables bảng. Chọn tên khác. Chưa thay đổi gì."
    }

    Write-Host "Tạo cơ sở dữ liệu $Database tại ${HostName}:$Port (MySQL $version)."
    Invoke-MySqlQuery "CREATE DATABASE IF NOT EXISTS ``$Database`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci" | Out-Null

    $step = 0
    foreach ($file in $files) {
        $step++
        Write-Host ("[{0,2}/{1}] {2}" -f $step, @($files).Count, (Split-Path -Leaf $file))
        try {
            Invoke-MySqlFile $file
        } catch {
            Write-Host "Cài đặt chưa xong. Xóa cơ sở dữ liệu $Database rồi chạy lại từ đầu." -ForegroundColor Yellow
            throw
        }
    }

    Write-Host ''
    Write-Host "Đã tạo xong $Database." -ForegroundColor Green
    Write-Host 'Bước tiếp theo: đặt YSHOP_INITIAL_ADMIN_PASSWORD (ít nhất 12 ký tự) rồi khởi động máy chủ với profile prod.'
    Write-Host 'Xem script\install\README.md, mục "Chạy máy chủ".'
} finally {
    $env:MYSQL_PWD = $previousPassword
}
