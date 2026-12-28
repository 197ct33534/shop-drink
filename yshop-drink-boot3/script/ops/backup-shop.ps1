<#
.SYNOPSIS
Sao lưu cơ sở dữ liệu Shop Drink ra tệp, kèm mã kiểm SHA-256 và số liệu để đối chiếu khi phục hồi.

.DESCRIPTION
Mỗi lần chạy tạo ba tệp: <tên>-<ngày giờ>.sql, .sql.doi-chieu.tsv và .sql.sha256. Quán vẫn bán được trong lúc sao lưu.
Tệp chỉ mang tên thật sau khi đã ghi xong và kiểm tra. Bản cũ chỉ bị xóa sau khi bản mới đã xong.
Mật khẩu MySQL chỉ đọc từ biến môi trường (mặc định YSHOP_DB_PASSWORD) hoặc từ login-path, không in ra màn hình.
Mã thoát 0 là xong, 1 là lỗi. Mỗi lần chạy ghi một dòng vào nhat-ky-sao-luu.log trong thư mục sao lưu.

.EXAMPLE
.\backup-shop.ps1 -Database shop_drink -LoginPath saoluu -Folder D:\shop-drink\sao-luu -MySqlPath 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe'
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$Database,
    [Parameter(Mandatory = $true)][string]$Folder,
    [Parameter(Mandatory = $true)][string]$MySqlPath,
    [ValidateRange(1, 3650)][int]$Keep = 30,
    [string]$LoginPath,
    [string]$HostName = '127.0.0.1',
    [ValidateRange(1, 65535)][int]$Port = 3306,
    [string]$User = 'root',
    [string]$PasswordVariable = 'YSHOP_DB_PASSWORD'
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'shop-mysql.ps1')

$log = $null
$working = @()
try {
    Assert-DatabaseName $Database
    Initialize-ShopMySql -MySqlPath $MySqlPath -HostName $HostName -Port $Port -User $User -PasswordVariable $PasswordVariable -LoginPath $LoginPath
    $dumpExe = Join-Path (Split-Path -Parent $MySqlExe) 'mysqldump.exe'
    if (!(Test-Path -LiteralPath $dumpExe -PathType Leaf)) { throw "Không thấy mysqldump.exe cạnh mysql.exe." }
    New-Item -ItemType Directory -Force -Path $Folder | Out-Null
    $Folder = (Resolve-Path -LiteralPath $Folder).ProviderPath
    $log = Join-Path $Folder 'nhat-ky-sao-luu.log'

    $version = Assert-MySqlVersion
    if ((Get-TableCount $Database) -eq 0) { throw "Cơ sở dữ liệu $Database không tồn tại hoặc chưa có bảng nào." }

    $name = '{0}-{1}.sql' -f $Database, (Get-Date -Format 'yyyyMMdd-HHmmss')
    $final = Join-Path $Folder $name
    $temp = "$name.dang-ghi"
    $tempPath = Join-Path $Folder $temp
    $figuresPath = "$final.doi-chieu.tsv"
    $hashPath = "$final.sha256"
    if (Test-Path -LiteralPath $final) { throw "Đã có tệp $name. Chờ một giây rồi chạy lại." }
    $working = @($tempPath, $figuresPath, $hashPath, $final)

    Write-Host "Sao lưu $Database (MySQL $version) vào $final"
    $clock = [Diagnostics.Stopwatch]::StartNew()
    # Số liệu đọc trước và sau khi ghi tệp phải như nhau thì mới chắc chắn đúng với nội dung tệp. Quán đang bán thì làm lại.
    $before = Get-ShopFigures $Database
    for ($try = 1; ; $try++) {
        $started = $clock.Elapsed
        # Ghi bằng tên ngắn trong thư mục đích, vì mysqldump không đọc được đường dẫn có dấu tiếng Việt.
        Invoke-MySqlProgram -Program $dumpExe -Folder $Folder -Arguments @('--single-transaction', '--quick', '--hex-blob',
            '--no-tablespaces', '--set-gtid-purged=OFF', '--default-character-set=utf8mb4', '--max-allowed-packet=64M',
            "--result-file=$temp", $Database) | Out-Null
        $dumpTime = $clock.Elapsed - $started
        $after = Get-ShopFigures $Database
        $stable = $before -ceq $after
        if ($stable -or $try -ge 3) { break }
        Write-Host 'Dữ liệu vừa thay đổi trong lúc ghi. Làm lại.'
        $before = $after
    }
    if (!(Test-DumpComplete $tempPath)) { throw 'Tệp sao lưu không có dòng kết thúc của mysqldump.' }
    if (!$stable) { Write-Host 'Quán đang bán liên tục. Tệp sao lưu vẫn dùng được, nhưng số liệu đối chiếu có thể lệch vài đơn.' -ForegroundColor Yellow }

    $utf8 = New-Object Text.UTF8Encoding $false
    $header = "# shop-drink doi-chieu phien-ban=$FiguresVersion on-dinh=$([int]$stable) co-so-du-lieu=$Database luc=$(Get-Date -Format 'yyyy-MM-ddTHH:mm:sszzz')"
    [IO.File]::WriteAllText($figuresPath, "$header`n$after`n", $utf8)
    $dumpHash = (Get-FileHash -LiteralPath $tempPath -Algorithm SHA256).Hash.ToLowerInvariant()
    $figuresHash = (Get-FileHash -LiteralPath $figuresPath -Algorithm SHA256).Hash.ToLowerInvariant()
    # Dạng của sha256sum, để kiểm được trên cả Linux.
    [IO.File]::WriteAllText($hashPath, "$dumpHash *$name`n$figuresHash *$name.doi-chieu.tsv`n", $utf8)
    [IO.File]::Move($tempPath, $final)
    $working = @()

    # Chỉ xóa tệp do script này tạo cho đúng cơ sở dữ liệu này.
    $pattern = '^' + [regex]::Escape($Database) + '-\d{8}-\d{6}\.sql$'
    $old = @(Get-ChildItem -LiteralPath $Folder -File | Where-Object { $_.Name -match $pattern } | Sort-Object Name -Descending | Select-Object -Skip $Keep)
    foreach ($file in $old) {
        foreach ($path in $file.FullName, "$($file.FullName).doi-chieu.tsv", "$($file.FullName).sha256") {
            if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force }
        }
    }

    $size = Format-Size (Get-Item -LiteralPath $final).Length
    $summary = '{0}, {1}, ghi tệp {2:N1} giây, cả lượt {3:N1} giây' -f $name, $size, $dumpTime.TotalSeconds, $clock.Elapsed.TotalSeconds
    Write-Host "Xong: $summary." -ForegroundColor Green
    if ($old.Count) { Write-Host "Đã xóa $($old.Count) bản cũ, giữ $Keep bản gần nhất." }
    [IO.File]::AppendAllText($log, "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')`tXONG`t$summary`r`n", [Text.Encoding]::UTF8)
    exit 0
} catch {
    foreach ($path in $working) { if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force -ErrorAction SilentlyContinue } }
    Write-Host "Sao lưu thất bại. $($_.Exception.Message)" -ForegroundColor Red
    if ($log) {
        try { [IO.File]::AppendAllText($log, "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')`tLỖI`t$($_.Exception.Message -replace '\s+', ' ')`r`n", [Text.Encoding]::UTF8) } catch { }
    }
    exit 1
}
