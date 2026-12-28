<#
.SYNOPSIS
Đối chiếu một cơ sở dữ liệu Shop Drink với số liệu của tệp sao lưu hoặc với một cơ sở dữ liệu khác. Chỉ đọc, không sửa gì.

.DESCRIPTION
So đơn, sổ thu và hoàn, ca, thu chi, ảnh, người dùng, vai trò, quyền, chi nhánh, bàn và mã QR, rồi so toàn bộ nội dung các bảng còn lại.
Mã thoát 0 là khớp hết, 2 là có chỗ lệch, 1 là không đối chiếu được.
Cơ sở dữ liệu đang bán thì thay đổi liên tục. Muốn so hai cơ sở dữ liệu với nhau thì dừng máy chủ trước.

.EXAMPLE
.\compare-shop.ps1 -Database shop_drink_phuc_hoi -BackupFile D:\shop-drink\sao-luu\shop_drink-20260101-030000.sql -LoginPath saoluu -MySqlPath '...\mysql.exe'

.EXAMPLE
.\compare-shop.ps1 -Database shop_drink_phuc_hoi -Reference shop_drink -LoginPath saoluu -MySqlPath '...\mysql.exe'
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true, ParameterSetName = 'File')][string]$BackupFile,
    [Parameter(Mandatory = $true, ParameterSetName = 'Database')][string]$Reference,
    [Parameter(Mandatory = $true)][string]$MySqlPath,
    [ValidateRange(1, 100000)][int]$MaxLines = 10,
    [string]$LoginPath,
    [string]$HostName = '127.0.0.1',
    [ValidateRange(1, 65535)][int]$Port = 3306,
    [string]$User = 'root',
    [string]$PasswordVariable = 'YSHOP_DB_PASSWORD'
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'shop-mysql.ps1')

try {
    Assert-DatabaseName $Database
    Initialize-ShopMySql -MySqlPath $MySqlPath -HostName $HostName -Port $Port -User $User -PasswordVariable $PasswordVariable -LoginPath $LoginPath
    if ($Reference) {
        Assert-DatabaseName $Reference
        if ($Reference -eq $Database) { throw 'Hai cơ sở dữ liệu trùng nhau.' }
        $expected = Get-ShopFigures $Reference
        $expectedName = "cơ sở dữ liệu $Reference"
    } else {
        $figuresFile = "$BackupFile.doi-chieu.tsv"
        if (!(Test-Path -LiteralPath $figuresFile -PathType Leaf)) { throw "Không thấy tệp số liệu $figuresFile." }
        $expected = Read-FiguresFile $figuresFile
        $expectedName = "tệp $(Split-Path -Leaf $BackupFile)"
    }
    $actual = Get-ShopFigures $Database
    $bad = Compare-ShopFigures -Expected $expected -Actual $actual -ExpectedName $expectedName -ActualName "cơ sở dữ liệu $Database" -MaxLines $MaxLines
    if ($bad) {
        Write-Host "Kết quả: LỆCH ở $bad mục." -ForegroundColor Red
        exit 2
    }
    Write-Host 'Kết quả: khớp hoàn toàn.' -ForegroundColor Green
    exit 0
} catch {
    Write-Host "Không đối chiếu được. $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
