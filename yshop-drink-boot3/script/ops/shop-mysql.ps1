<#
Hàm dùng chung của backup-shop.ps1, restore-shop.ps1 và compare-shop.ps1. Không chạy trực tiếp tệp này.
#>

# Tăng số này khi đổi cách tính, để không đem số liệu của hai cách tính ra so với nhau.
$FiguresVersion = 1

# Các bảng này đổi liên tục kể cả khi quán đóng cửa và không ảnh hưởng tới đơn, tiền hay quyền, nên không đối chiếu.
$VolatileTables = '^(infra_api_access_log|infra_api_error_log|infra_job_log|system_login_log|system_operate_log|system_oauth2_.*|system_sms_code|system_sms_log|qrtz_.*)$'

function Initialize-ShopMySql {
    param([string]$MySqlPath, [string]$HostName, [int]$Port, [string]$User, [string]$PasswordVariable, [string]$LoginPath)
    if (!(Test-Path -LiteralPath $MySqlPath -PathType Leaf)) { throw "Không thấy mysql.exe tại $MySqlPath." }
    $script:MySqlExe = (Resolve-Path -LiteralPath $MySqlPath).ProviderPath
    if ($LoginPath) {
        if ($LoginPath -notmatch '^[A-Za-z0-9_-]{1,64}$') { throw 'Tên login-path chỉ được chứa chữ không dấu, số, dấu gạch dưới và dấu gạch ngang.' }
        $script:ShopPassword = $null
        $script:ConnectionArguments = @('--no-defaults', "--login-path=$LoginPath")
    } else {
        if ($HostName -notmatch '^[A-Za-z0-9._:-]+$' -or $User -notmatch '^[A-Za-z0-9._@-]+$') {
            throw 'Địa chỉ máy chủ hoặc tên đăng nhập MySQL có ký tự không hợp lệ.'
        }
        $script:ShopPassword = [Environment]::GetEnvironmentVariable($PasswordVariable)
        if ($null -eq $script:ShopPassword) {
            throw "Đặt mật khẩu MySQL vào biến môi trường $PasswordVariable, hoặc dùng -LoginPath, rồi chạy lại."
        }
        $script:ConnectionArguments = @('--no-defaults', '--protocol=TCP', "--host=$HostName", "--port=$Port", "--user=$User")
    }
}

function Assert-DatabaseName {
    param([string]$Name)
    if ($Name -notmatch '^[A-Za-z0-9_-]{1,64}$') {
        throw 'Tên cơ sở dữ liệu chỉ được chứa chữ không dấu, số, dấu gạch dưới và dấu gạch ngang.'
    }
    if ($Name -match '^(?i)(mysql|sys|information_schema|performance_schema)$') { throw "$Name là cơ sở dữ liệu của MySQL." }
}

# Chạy mysql.exe hoặc mysqldump.exe. PowerShell 5.1 biến dòng stderr của chương trình ngoài thành lỗi, nên đọc riêng hai luồng.
function Invoke-MySqlProgram {
    param([string]$Program, [string[]]$Arguments, [string]$Folder, [string]$InputText, [string]$InputFile)
    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.FileName = $Program
    $info.Arguments = ($script:ConnectionArguments + $Arguments) -join ' '
    if ($Folder) { $info.WorkingDirectory = $Folder }
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.StandardOutputEncoding = [Text.Encoding]::UTF8
    $info.StandardErrorEncoding = [Text.Encoding]::UTF8
    # Mật khẩu chỉ nằm trong môi trường của tiến trình con, không nằm trên dòng lệnh.
    if ($null -ne $script:ShopPassword) { $info.EnvironmentVariables['MYSQL_PWD'] = $script:ShopPassword }
    else { $info.EnvironmentVariables.Remove('MYSQL_PWD') }
    $process = [Diagnostics.Process]::Start($info)
    $errorText = $process.StandardError.ReadToEndAsync()
    $output = $process.StandardOutput.ReadToEndAsync()
    # Chép nguyên byte để tiếng Việt không bị đổi bảng mã.
    if ($InputFile) { $stream = [IO.File]::OpenRead($InputFile) }
    else { $stream = New-Object IO.MemoryStream (, [Text.Encoding]::UTF8.GetBytes($InputText)) }
    try {
        $stream.CopyTo($process.StandardInput.BaseStream)
    } catch [IO.IOException] {
        # Chương trình thoát sớm vì câu lệnh lỗi. Mã thoát bên dưới cho biết lý do.
    } finally {
        $stream.Dispose()
        try { $process.StandardInput.Close() } catch [IO.IOException] { }
    }
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw "MySQL báo lỗi: $($errorText.Result.Trim())" }
    return $output.Result
}

function Invoke-ShopQuery {
    param([string]$Query, [string]$Database)
    $arguments = @('--connect-timeout=10', '--default-character-set=utf8mb4', '--max-allowed-packet=64M', '--batch', '--skip-column-names')
    if ($Database) { $arguments += $Database }
    return (Invoke-MySqlProgram -Program $script:MySqlExe -Arguments $arguments -InputText $Query).TrimEnd("`r", "`n")
}

function Assert-MySqlVersion {
    $version = Invoke-ShopQuery 'SELECT VERSION();'
    if ($version -notmatch '^(\d+)\.' -or [int]$Matches[1] -lt 8 -or $version -match 'MariaDB') {
        throw "Cần MySQL 8 trở lên. Máy chủ đang chạy $version."
    }
    return $version
}

function Get-TableCount {
    param([string]$Database)
    return [int](Invoke-ShopQuery "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='$Database';")
}

<#
Đọc số liệu đối chiếu của một cơ sở dữ liệu. Mỗi dòng gồm: mục, đối tượng, số liệu, cách nhau bằng dấu tab.
Cột và bảng nào chưa có (quán chưa chạy migration mới) thì để trống, để vẫn sao lưu được trước khi nâng cấp.
Mật khẩu đã băm và mã QR chỉ xuất hiện dưới dạng mã băm rút gọn.
#>
function Get-ShopFigures {
    param([string]$Database)
    $columns = New-Object 'Collections.Generic.HashSet[string]'
    $tables = [ordered]@{}
    $rows = Invoke-ShopQuery @"
SELECT c.TABLE_NAME, c.COLUMN_NAME, c.COLUMN_TYPE FROM information_schema.COLUMNS c
JOIN information_schema.TABLES t ON t.TABLE_SCHEMA=c.TABLE_SCHEMA AND t.TABLE_NAME=c.TABLE_NAME AND t.TABLE_TYPE='BASE TABLE'
WHERE c.TABLE_SCHEMA='$Database' ORDER BY c.TABLE_NAME, c.ORDINAL_POSITION;
"@
    foreach ($row in $rows -split "`r?`n") {
        if (!$row) { continue }
        $part = $row.Split("`t")
        [void]$columns.Add("$($part[0]).$($part[1])")
        if (!$tables.Contains($part[0])) { $tables[$part[0]] = New-Object 'Collections.Generic.List[string]' }
        $tables[$part[0]].Add($part[1])
    }
    if (!$tables.Contains('yshop_store_order') -or !$tables.Contains('system_users')) {
        throw "Cơ sở dữ liệu $Database không có bảng đơn hàng và người dùng của Shop Drink."
    }
    $has = { param($table) $tables.Contains($table) }
    # Cột chưa có thì đọc là NULL. Đổi sang CHAR vì cột mã ASCII không ghép được với chữ tiếng Việt.
    $col = { param($alias, $table, $column) if ($columns.Contains("$table.$column")) { "CAST($alias.``$column`` AS CHAR)" } else { 'NULL' } }

    $source = & $col 'o' 'yshop_store_order' 'order_source'
    $mode = & $col 'o' 'yshop_store_order' 'service_mode'
    $table = & $col 'o' 'yshop_store_order' 'guest_table_id'
    $sql = New-Object 'Collections.Generic.List[string]'
    $sql.Add(@"
SELECT 'Đơn theo chi nhánh, nguồn, trạng thái',
  CONCAT('chi nhánh ', IFNULL(o.shop_id,'?'), ' | nguồn ', IFNULL($source,'chưa phân loại'), ' | ', IFNULL($mode,'-'),
    ' | trạng thái ', o.status, ' | ', IF(o.paid=1,'đã thu','chưa thu'), IF(o.refund_status=0,'',CONCAT(' | hoàn tiền ',o.refund_status)),
    IF(COALESCE(o.is_system_del,0)=0 AND COALESCE(o.deleted,0)=0,'',' | đã xóa')) k,
  CONCAT(COUNT(*), ' đơn, tổng ', REPLACE(SUM(o.pay_price),'.00',''), ' đ')
FROM yshop_store_order o GROUP BY k ORDER BY k;
SELECT 'Từng đơn', CONCAT('đơn ', o.order_id, ' (mã ', o.id, ')'),
  CONCAT_WS(' | ', CONCAT('số ', IFNULL(o.number_id,'-')), CONCAT('trạng thái ', o.status), CONCAT(REPLACE(o.pay_price,'.00',''), ' đ'),
    IF(o.paid=1, CONCAT('đã thu ', o.pay_type), 'chưa thu'), CONCAT(IFNULL(i.lines_count,0), ' dòng món'),
    LEFT(MD5(CONCAT_WS('#', o.shop_id, IFNULL($source,'-'), IFNULL($mode,'-'), IFNULL($table,'-'), o.refund_status, o.refund_price,
      IFNULL(o.pay_time,'-'), o.create_time, o.mark, i.lines_hash)), 12))
FROM yshop_store_order o
LEFT JOIN (SELECT oid, COUNT(*) lines_count, HEX(BIT_XOR(CAST(CONV(LEFT(MD5(CONCAT_WS('#', id, title, number, price, cart_info)),16),16,10) AS UNSIGNED))) lines_hash
  FROM yshop_store_order_cart_info GROUP BY oid) i ON i.oid=o.id
ORDER BY o.id;
"@)
    if (& $has 'yshop_store_guest_cash_ledger') {
        $tendered = & $col 'l' 'yshop_store_guest_cash_ledger' 'tendered'
        $shift = & $col 'l' 'yshop_store_guest_cash_ledger' 'shift_id'
        $kind = "CASE CAST(l.event_type AS CHAR) WHEN 'CAPTURE' THEN 'thu' WHEN 'REFUND' THEN 'hoàn' ELSE CAST(l.event_type AS CHAR) END"
        $methodColumn = & $col 'l' 'yshop_store_guest_cash_ledger' 'method'
        $method = "CASE $methodColumn WHEN 'cash' THEN 'tiền mặt' WHEN 'bank_transfer' THEN 'chuyển khoản' ELSE IFNULL($methodColumn,'chưa ghi phương thức') END"
        $sql.Add(@"
SELECT 'Tổng thu, hoàn theo phương thức', CONCAT('chi nhánh ', l.shop_id, ' | ', $kind, ' | ', $method) k,
  CONCAT(COUNT(*), ' khoản, ', SUM(l.amount), ' đ')
FROM yshop_store_guest_cash_ledger l GROUP BY k ORDER BY k;
SELECT 'Từng khoản thu, hoàn', CONCAT('khoản ', l.id, ' của đơn mã ', l.order_id),
  CONCAT_WS(' | ', $kind, $method, CONCAT(l.amount, ' đ'), CONCAT('khách đưa ', IFNULL($tendered,'-')), l.occurred_at,
    CONCAT('nhân viên ', IFNULL(l.actor_id,'-')), CONCAT('ca ', IFNULL($shift,'-')))
FROM yshop_store_guest_cash_ledger l ORDER BY l.id;
"@)
    }
    if (& $has 'yshop_store_cash_shift') {
        $sql.Add(@"
SELECT 'Ca bán hàng', CONCAT('ca ', id, ' của chi nhánh ', shop_id),
  CONCAT_WS(' | ', IF(closed_at IS NULL,'đang mở','đã đóng'), CONCAT('mở ', opened_at, ' bởi ', opened_by), CONCAT('đầu ca ', opening_cash, ' đ'),
    CONCAT('đóng ', closed_at, ' bởi ', closed_by), CONCAT('phải có ', expected_cash, ' đ'), CONCAT('đếm được ', counted_cash, ' đ'), LEFT(MD5(note),8))
FROM yshop_store_cash_shift ORDER BY id;
"@)
    }
    if (& $has 'yshop_store_cash_movement') {
        $sql.Add(@"
SELECT 'Thu chi khác trong ca', CONCAT('khoản ', id, ' của ca ', shift_id),
  CONCAT_WS(' | ', CAST(direction AS CHAR), CONCAT(amount, ' đ'), reason, occurred_at, CONCAT('nhân viên ', actor_id))
FROM yshop_store_cash_movement ORDER BY id;
"@)
    }
    if (& $has 'infra_file_content') {
        $sql.Add(@"
SELECT 'Tổng số ảnh và tệp', 'tệp lưu trong cơ sở dữ liệu', CONCAT(COUNT(*), ' tệp, ', COALESCE(SUM(LENGTH(content)),0), ' byte') FROM infra_file_content;
SELECT 'Từng ảnh, tệp', CONCAT('tệp ', id, ' ', path), CONCAT(LENGTH(content), ' byte | SHA-256 ', LEFT(SHA2(content,256),24), IF(deleted=0,'',' | đã xóa'))
FROM infra_file_content ORDER BY id;
"@)
    }
    $sql.Add(@"
SELECT 'Người dùng', CONCAT(u.username, ' (mã ', u.id, ')'),
  CONCAT_WS(' | ', IF(u.deleted=0,IF(u.status=0,'đang dùng','bị khóa'),'đã xóa'), CONCAT('mật khẩu ', LEFT(MD5(u.password),8)),
    CONCAT('vai trò ', IFNULL((SELECT GROUP_CONCAT(r.code ORDER BY r.code SEPARATOR ', ') FROM system_user_role ur JOIN system_role r ON r.id=ur.role_id
      WHERE ur.user_id=u.id AND ur.deleted=0 AND r.deleted=0),'không có')))
FROM system_users u ORDER BY u.id;
SELECT 'Vai trò', CONCAT(r.code, ' (mã ', r.id, ')'),
  CONCAT_WS(' | ', r.name, IF(r.deleted=0,IF(r.status=0,'đang dùng','tắt'),'đã xóa'), CONCAT('phạm vi dữ liệu ', r.data_scope),
    CONCAT((SELECT COUNT(DISTINCT rm.menu_id) FROM system_role_menu rm WHERE rm.role_id=r.id AND rm.deleted=0), ' quyền'))
FROM system_role r ORDER BY r.id;
SELECT 'Từng quyền của vai trò', CONCAT(r.code, ' -> ', IFNULL(m.name,'menu đã mất'), ' ', IFNULL(m.permission,''), ' (menu ', rm.menu_id, ')') k,
  CONCAT('có', IF(m.status=0 AND m.deleted=0,'',', menu đang tắt'))
FROM system_role_menu rm JOIN system_role r ON r.id=rm.role_id LEFT JOIN system_menu m ON m.id=rm.menu_id
WHERE rm.deleted=0 AND r.deleted=0 GROUP BY k, m.status, m.deleted ORDER BY k;
SELECT 'Chi nhánh', CONCAT(s.name, ' (mã ', s.id, ')'),
  CONCAT_WS(' | ', CONCAT('trạng thái ', s.status), CONCAT('nhân viên ', IFNULL(s.admin_id,'-')), IF(s.deleted=0,'đang dùng','đã xóa'))
FROM yshop_store_shop s ORDER BY s.id;
"@)
    if (& $has 'yshop_store_table') {
        $sql.Add(@"
SELECT 'Bàn và mã QR', CONCAT('bàn ', t.label, ' của chi nhánh ', t.shop_id, ' (mã ', t.id, ')'),
  CONCAT(IF(t.enabled=1,'đang dùng','đã khóa'), ' | mã QR ', LEFT(SHA2(t.token,256),12))
FROM yshop_store_table t ORDER BY t.id;
"@)
    }
    # Lưới an toàn: mọi bảng còn lại, kể cả bảng thêm sau này, đều so số dòng và mã băm của toàn bộ nội dung.
    foreach ($name in $tables.Keys) {
        if ($name -match $VolatileTables) { continue }
        $parts = foreach ($column in $tables[$name]) { "IFNULL(CAST(``$column`` AS BINARY),'~')" }
        $sql.Add("SELECT 'Từng bảng','$name',CONCAT(COUNT(*),' dòng, $($tables[$name].Count) cột | ',IFNULL(HEX(BIT_XOR(CAST(CONV(LEFT(MD5(CONCAT_WS('#',$($parts -join ','))),16),16,10) AS UNSIGNED))),'-')) FROM ``$name``;")
    }
    # Một giao dịch đọc để mọi số liệu thuộc cùng một thời điểm.
    $header = "SET NAMES utf8mb4; SET time_zone='+00:00'; SET SESSION group_concat_max_len=1000000; SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ; START TRANSACTION WITH CONSISTENT SNAPSHOT, READ ONLY;`n"
    return Invoke-ShopQuery -Database $Database -Query ($header + ($sql -join "`n") + "`nCOMMIT;")
}

function ConvertTo-FigureTable {
    param([string]$Text)
    $result = [ordered]@{}
    foreach ($line in $Text.Split("`n")) {
        $line = $line.TrimEnd("`r")
        if (!$line -or $line.StartsWith('#')) { continue }
        $part = $line.Split([char[]]"`t", 3)
        if ($part.Count -ne 3) { throw "Dòng số liệu đối chiếu không đúng dạng: $line" }
        if (!$result.Contains($part[0])) { $result[$part[0]] = New-Object 'Collections.Specialized.OrderedDictionary' ([StringComparer]::Ordinal) }
        $result[$part[0]][$part[1]] = $part[2]
    }
    return $result
}

# In kết quả từng mục và trả về số mục bị lệch.
function Compare-ShopFigures {
    param([string]$Expected, [string]$Actual, [string]$ExpectedName, [string]$ActualName, [int]$MaxLines = 10)
    $left = ConvertTo-FigureTable $Expected
    $right = ConvertTo-FigureTable $Actual
    $empty = New-Object 'Collections.Specialized.OrderedDictionary'
    $sections = @($left.Keys) + @($right.Keys | Where-Object { !$left.Contains($_) })
    if (!$sections.Count) { throw 'Không có số liệu nào để đối chiếu.' }
    $bad = 0
    Write-Host ''
    Write-Host "Gốc:  $ExpectedName"
    Write-Host "So:   $ActualName"
    Write-Host ''
    foreach ($section in $sections) {
        $a = if ($left.Contains($section)) { $left[$section] } else { $empty }
        $b = if ($right.Contains($section)) { $right[$section] } else { $empty }
        $lines = New-Object 'Collections.Generic.List[string]'
        foreach ($key in $a.Keys) {
            if (!$b.Contains($key)) { $lines.Add("thiếu   $key`n               gốc: $($a[$key])") }
            elseif ($a[$key] -cne $b[$key]) { $lines.Add("khác    $key`n               gốc: $($a[$key])`n               so:  $($b[$key])") }
        }
        foreach ($key in $b.Keys) { if (!$a.Contains($key)) { $lines.Add("thừa    $key`n               so:  $($b[$key])") } }
        if (!$lines.Count) {
            Write-Host ('[khớp] {0} ({1} dòng)' -f $section, $a.Count) -ForegroundColor Green
            continue
        }
        $bad++
        Write-Host ('[LỆCH] {0}: {1} chỗ lệch' -f $section, $lines.Count) -ForegroundColor Red
        foreach ($line in $lines | Select-Object -First $MaxLines) { Write-Host "       $line" }
        if ($lines.Count -gt $MaxLines) { Write-Host "       ... còn $($lines.Count - $MaxLines) chỗ nữa. Thêm -MaxLines để xem hết." }
    }
    Write-Host ''
    return $bad
}

function Read-FiguresFile {
    param([string]$File)
    $text = [IO.File]::ReadAllText($File, [Text.Encoding]::UTF8)
    $first = $text.Split("`n")[0]
    if ($first -notmatch '^# shop-drink doi-chieu phien-ban=(\d+) on-dinh=([01])') { throw "$File không phải tệp số liệu đối chiếu." }
    if ([int]$Matches[1] -ne $FiguresVersion) { throw "Tệp số liệu dùng cách tính phiên bản $($Matches[1]), script này dùng phiên bản $FiguresVersion. Dùng đúng bộ script đã tạo bản sao lưu." }
    if ($Matches[2] -eq '0') {
        Write-Host 'Lưu ý: quán vẫn đang bán lúc sao lưu, nên vài số liệu có thể lệch với tệp sao lưu dù phục hồi đúng.' -ForegroundColor Yellow
    }
    return $text
}

# Đọc phần cuối tệp để biết mysqldump đã ghi xong hay tệp bị cắt.
function Test-DumpComplete {
    param([string]$File)
    $stream = [IO.File]::OpenRead($File)
    try {
        $size = [int][Math]::Min(512, $stream.Length)
        [void]$stream.Seek(-$size, [IO.SeekOrigin]::End)
        $buffer = New-Object byte[] $size
        $read = $stream.Read($buffer, 0, $size)
        return [Text.Encoding]::ASCII.GetString($buffer, 0, $read) -match '-- Dump completed'
    } finally { $stream.Dispose() }
}

function Format-Size { param([long]$Bytes) if ($Bytes -ge 1MB) { '{0:N1} MB' -f ($Bytes / 1MB) } else { '{0:N0} KB' -f ($Bytes / 1KB) } }
