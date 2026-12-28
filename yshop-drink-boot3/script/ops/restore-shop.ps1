<#
.SYNOPSIS
Phục hồi một bản sao lưu Shop Drink vào một cơ sở dữ liệu MỚI, rồi đối chiếu với số liệu lúc sao lưu.

.DESCRIPTION
Script không bao giờ ghi vào cơ sở dữ liệu đã có bảng, và từ chối tệp có lệnh chuyển sang cơ sở dữ liệu khác.
Tệp phải đúng mã SHA-256 ghi lúc sao lưu. Tệp do script cũ tạo không có mã này, thêm -AllowUnverified để vẫn dùng.
Mật khẩu MySQL chỉ đọc từ biến môi trường (mặc định YSHOP_DB_PASSWORD) hoặc từ login-path.
Mã thoát 0 là phục hồi xong và khớp, 2 là phục hồi xong nhưng có chỗ lệch, 1 là lỗi.

.EXAMPLE
.\restore-shop.ps1 -File D:\shop-drink\sao-luu\shop_drink-20260101-030000.sql -Database shop_drink_phuc_hoi -LoginPath saoluu -MySqlPath 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe'
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$File,
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$MySqlPath,
    [switch]$AllowUnverified,
    [string]$LoginPath,
    [string]$HostName = '127.0.0.1',
    [ValidateRange(1, 65535)][int]$Port = 3306,
    [string]$User = 'root',
    [string]$PasswordVariable = 'YSHOP_DB_PASSWORD'
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'shop-mysql.ps1')

$created = $false
$loaded = $false
try {
    Assert-DatabaseName $Database
    if (!(Test-Path -LiteralPath $File -PathType Leaf)) { throw "Không thấy tệp $File." }
    $File = (Resolve-Path -LiteralPath $File).ProviderPath
    Initialize-ShopMySql -MySqlPath $MySqlPath -HostName $HostName -Port $Port -User $User -PasswordVariable $PasswordVariable -LoginPath $LoginPath
    $clock = [Diagnostics.Stopwatch]::StartNew()

    # 1. Tệp còn nguyên vẹn.
    $hashFile = "$File.sha256"
    $figuresFile = "$File.doi-chieu.tsv"
    if (Test-Path -LiteralPath $hashFile -PathType Leaf) {
        $lines = @([IO.File]::ReadAllLines($hashFile) | Where-Object { $_ })
        $targets = @($File, $figuresFile)
        if ($lines.Count -ne 2) { throw "Tệp $hashFile không đúng dạng." }
        for ($i = 0; $i -lt 2; $i++) {
            $leaf = Split-Path -Leaf $targets[$i]
            if (!(Test-Path -LiteralPath $targets[$i] -PathType Leaf)) { throw "Thiếu tệp $leaf đi kèm bản sao lưu." }
            $actual = (Get-FileHash -LiteralPath $targets[$i] -Algorithm SHA256).Hash
            if ($actual -ne $lines[$i].Split(' ')[0]) { throw "Tệp $leaf không còn nguyên vẹn (sai mã SHA-256). Dùng bản sao lưu khác." }
        }
    } elseif (!$AllowUnverified) {
        throw "Không có tệp $(Split-Path -Leaf $hashFile) để kiểm tra. Nếu đây là bản sao lưu tạo bằng cách cũ, chạy lại với -AllowUnverified."
    }
    if (!(Test-DumpComplete $File)) { throw 'Tệp sao lưu bị cắt giữa chừng: thiếu dòng kết thúc của mysqldump. Dùng bản sao lưu khác.' }

    # 2. Tệp không được tự chuyển sang cơ sở dữ liệu khác, kẻo ghi đè bản đang chạy.
    # mysqldump đổi mọi dấu xuống dòng trong dữ liệu thành \n, nên dòng bắt đầu bằng USE luôn là một câu lệnh.
    $switch = New-Object Text.RegularExpressions.Regex '^\s*(/\*!\d*\s*)?(USE\s|(CREATE|DROP|ALTER)\s+(DATABASE|SCHEMA)\b)', 'IgnoreCase'
    foreach ($line in [IO.File]::ReadLines($File)) {
        if ($switch.IsMatch($line)) {
            throw "Tệp có lệnh chuyển hoặc tạo cơ sở dữ liệu ($($line.Substring(0, [Math]::Min(60, $line.Length)))). Script chỉ nhận tệp của một cơ sở dữ liệu, tạo bằng backup-shop.ps1."
        }
    }
    $checkTime = $clock.Elapsed

    # 3. Đích phải trống.
    $version = Assert-MySqlVersion
    $tables = Get-TableCount $Database
    if ($tables -gt 0) { throw "Cơ sở dữ liệu $Database đã có $tables bảng. Chọn tên khác. Chưa thay đổi gì." }
    Write-Host "Phục hồi $(Split-Path -Leaf $File) ($(Format-Size (Get-Item -LiteralPath $File).Length)) vào cơ sở dữ liệu mới $Database (MySQL $version)."
    Invoke-ShopQuery "CREATE DATABASE IF NOT EXISTS ``$Database`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" | Out-Null
    $created = $true

    # 4. Nạp dữ liệu.
    $started = $clock.Elapsed
    Invoke-MySqlProgram -Program $MySqlExe -InputFile $File -Arguments @('--connect-timeout=10', '--default-character-set=utf8mb4',
        '--max-allowed-packet=64M', '--binary-mode', '--batch', $Database) | Out-Null
    $loadTime = $clock.Elapsed - $started
    $loaded = $true

    # 5. Đối chiếu.
    $started = $clock.Elapsed
    $bad = 0
    $actual = Get-ShopFigures $Database
    if (Test-Path -LiteralPath $figuresFile -PathType Leaf) {
        $expected = Read-FiguresFile $figuresFile
        $bad = Compare-ShopFigures -Expected $expected -Actual $actual -ExpectedName "tệp $(Split-Path -Leaf $File)" -ActualName "cơ sở dữ liệu $Database"
    } else {
        Write-Host 'Bản sao lưu này không kèm số liệu đối chiếu. Tự kiểm tra số đơn, tiền và ảnh món trước khi bán tiếp.' -ForegroundColor Yellow
    }
    $compareTime = $clock.Elapsed - $started

    Write-Host ('Thời gian: kiểm tệp {0:N1} giây, nạp {1:N1} giây, đối chiếu {2:N1} giây, tổng {3:N1} giây.' -f
        $checkTime.TotalSeconds, $loadTime.TotalSeconds, $compareTime.TotalSeconds, $clock.Elapsed.TotalSeconds)
    if ($bad) {
        Write-Host "Đã nạp xong nhưng LỆCH ở $bad mục. Chưa dùng $Database để bán." -ForegroundColor Red
        exit 2
    }
    Write-Host "Đã phục hồi xong $Database." -ForegroundColor Green
    Write-Host 'Bước tiếp theo: làm theo mục "Chuyển quán sang bản phục hồi" trong script\ops\README.md.'
    exit 0
} catch {
    Write-Host "Phục hồi thất bại. $($_.Exception.Message)" -ForegroundColor Red
    if ($loaded) { Write-Host "Dữ liệu đã nạp hết vào $Database nhưng chưa đối chiếu được. Chạy compare-shop.ps1 trước khi dùng." -ForegroundColor Yellow }
    elseif ($created) { Write-Host "Cơ sở dữ liệu $Database chưa đầy đủ, không được dùng. Xóa nó hoặc chọn tên khác rồi chạy lại." -ForegroundColor Yellow }
    exit 1
}
