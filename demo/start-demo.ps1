[CmdletBinding()]
param(
    [Alias('WhatIf')][switch]$DryRun,
    [switch]$OpenBrowser,
    [switch]$MenuOnly,
    [switch]$Rebuild,
    [switch]$NoBuild
)

. (Join-Path $PSScriptRoot 'demo-common.ps1')

if ($Rebuild -and $NoBuild) {
    throw 'Chọn một trong hai tùy chọn -Rebuild hoặc -NoBuild.'
}

function Find-DemoExecutable {
    param([string]$Name, [string]$OverridePath, [string]$Setting)
    if ($OverridePath) {
        if (Test-Path -LiteralPath $OverridePath -PathType Leaf) {
            return (Resolve-Path -LiteralPath $OverridePath).Path
        }
    } else {
        $command = Get-Command $Name -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($command) { return $command.Source }
    }
    throw "Không tìm thấy $Name. $Setting"
}

function Get-DemoLanIP {
    param([string]$ConfiguredIP)
    if ($ConfiguredIP) {
        $address = $null
        if (![Net.IPAddress]::TryParse($ConfiguredIP, [ref]$address) -or
            $address.AddressFamily -ne 'InterNetwork' -or $address.ToString() -ne $ConfiguredIP -or
            [Net.IPAddress]::IsLoopback($address) -or $address.Equals([Net.IPAddress]::Any)) {
            throw 'DEMO_LAN_IP phải là địa chỉ IPv4 của máy trên Wi-Fi hoặc mạng nội bộ.'
        }
        return $ConfiguredIP
    }
    $adapters = [Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
        Where-Object { $_.OperationalStatus -eq 'Up' -and $_.NetworkInterfaceType -in @('Wireless80211', 'Ethernet') } |
        Sort-Object -Property @{Expression = { $_.NetworkInterfaceType -ne 'Wireless80211' }}
    foreach ($adapter in $adapters) {
        $properties = $adapter.GetIPProperties()
        if (!($properties.GatewayAddresses | Where-Object { $_.Address.AddressFamily -eq 'InterNetwork' })) { continue }
        $ip = $properties.UnicastAddresses | Where-Object {
            $_.Address.AddressFamily -eq 'InterNetwork' -and $_.Address.ToString() -notlike '169.254.*'
        } | Select-Object -First 1
        if ($ip) { return $ip.Address.ToString() }
    }
}

function Test-DemoTcpPort {
    param([int]$Port, [switch]$RedisPing)
    $client = New-Object Net.Sockets.TcpClient
    try {
        $connection = $client.ConnectAsync('127.0.0.1', $Port)
        if (!$connection.Wait(1000)) { return $false }
        if (!$RedisPing) { return $true }
        $stream = $client.GetStream()
        $stream.ReadTimeout = 1000
        $stream.WriteTimeout = 1000
        $request = [Text.Encoding]::ASCII.GetBytes("PING`r`n")
        $stream.Write($request, 0, $request.Length)
        $reader = New-Object IO.StreamReader($stream)
        return $reader.ReadLine() -ceq '+PONG'
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

function Start-DemoExecutable {
    param([string]$Name, [string]$Executable, [string[]]$Arguments,
        [string]$WorkingDirectory, [hashtable]$Environment = @{}, [switch]$Wait)
    $previous = @{}
    try {
        foreach ($key in $Environment.Keys) {
            $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
            [Environment]::SetEnvironmentVariable($key, $Environment[$key], 'Process')
        }
        $process = Start-Process -FilePath $Executable -ArgumentList (Join-NativeArguments $Arguments) `
            -WorkingDirectory $WorkingDirectory -WindowStyle Hidden -PassThru -Wait:$Wait `
            -RedirectStandardOutput (Join-Path $RunDir "$Name.log") `
            -RedirectStandardError (Join-Path $RunDir "$Name.err.log")
    } finally {
        foreach ($key in $previous.Keys) {
            [Environment]::SetEnvironmentVariable($key, $previous[$key], 'Process')
        }
    }
    if ($Wait) {
        if ($process.ExitCode -ne 0) { throw "Lỗi $Name. Xem demo\.run\$Name.log và $Name.err.log." }
        return
    }
    if ($process.HasExited) { throw "$Name đã thoát. Xem nhật ký trong demo\.run." }
    $startedProcesses[$Name] = $process
    [ordered]@{ id = $process.Id; started = $process.StartTime.ToUniversalTime().Ticks.ToString() } |
        ConvertTo-Json -Compress | Set-Content -LiteralPath (Join-Path $RunDir "$Name.pid") -Encoding ASCII
    return $process
}

function Wait-DemoReady {
    param([string]$Name, [Diagnostics.Process]$Process, [int]$Seconds, [scriptblock]$Check)
    Write-Host "Đang chờ $Name sẵn sàng (tối đa $Seconds giây)..."
    $timer = [Diagnostics.Stopwatch]::StartNew()
    while ($timer.Elapsed.TotalSeconds -lt $Seconds) {
        if ($Process -and $Process.HasExited) {
            throw "$Name đã thoát. Xem nhật ký $RunDir\$Name.log và $Name.err.log."
        }
        if (& $Check) {
            Write-Host "$Name đã sẵn sàng."
            return
        }
        Start-Sleep -Milliseconds 750
    }
    throw "Hết thời gian chờ $Name. Xem nhật ký $RunDir\$Name.log và $Name.err.log."
}

function Test-DemoHttp {
    param([string]$Url, [switch]$Products)
    try {
        $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3
        if ($response.StatusCode -ne 200) { return $false }
        if ($Products) {
            $json = $response.Content | ConvertFrom-Json
            return ($null -ne $json.code -and $json.code -eq 0 -and @($json.data).Count -gt 0 -and $null -ne $json.data)
        }
        return $response.Content -match '<html[\s>]'
    } catch {
        return $false
    }
}

$config = Read-DemoConfig -Preview:$DryRun
$db = Get-DemoPort $config 'DB_PORT'
$redis = Get-DemoPort $config 'REDIS_PORT'
$backend = Get-DemoPort $config 'BACKEND_PORT'
$admin = Get-DemoPort $config 'ADMIN_PORT'
$h5 = Get-DemoPort $config 'H5_PORT'
if (@(@($db, $redis, $backend, $admin, $h5) | Select-Object -Unique).Count -ne 5) {
    throw 'Các cổng MySQL, Redis, backend, Admin và H5 phải khác nhau.'
}
$redisDb = 0
if (![int]::TryParse($config.REDIS_DB, [ref]$redisDb) -or $redisDb -lt 0 -or $redisDb -gt 15) {
    throw 'REDIS_DB phải là số từ 0 đến 15.'
}
$ip = Get-DemoLanIP $config.DEMO_LAN_IP
$adminHost = '127.0.0.1'
$backendUrl = "http://127.0.0.1:$backend"
$h5Url = "http://127.0.0.1:$h5"
$adminUrl = "http://127.0.0.1:$admin"
$qrBase = "$adminUrl/h5/"
if ($ip) {
    $adminHost = '0.0.0.0'
    $qrBase = "http://${ip}:$admin/h5/"
}
$productsPath = '/app-api/product/products?shopId=91001'
$mysql = Find-LaragonTool $config 'mysql\*\bin\mysql.exe' -Preview:$DryRun
$bootDir = Join-Path $RepoDir 'yshop-drink-boot3'
$adminDir = Join-Path $RepoDir 'yshop-drink-vue3'
$jar = Join-Path $bootDir 'yshop-server\target\yshop-server.jar'
$jarExists = Test-Path -LiteralPath $jar -PathType Leaf
$buildReason = if ($NoBuild) {
    if (!$jarExists -and !$DryRun) { throw "Thiếu $jar. Chạy lại bỏ -NoBuild để tạo JAR." }
} elseif ($Rebuild) {
    'đã chọn -Rebuild'
} elseif (!$jarExists) {
    'chưa có JAR'
} else {
    $jarTime = (Get-Item -LiteralPath $jar).LastWriteTimeUtc
    if (Test-DemoSourceNewerThan $bootDir $jarTime) {
        'mã nguồn hoặc cấu hình backend mới hơn JAR'
    }
}
$frontends = Join-Path $DemoDir 'demo-frontends.mjs'
$mavenArgs = @('-pl', 'yshop-server', '-am', 'package', '-Dmaven.test.skip=true')
$jdbc = "jdbc:mysql://127.0.0.1:$db/$($config.DB_SCHEMA)?useSSL=false&connectionTimeZone=%2B07:00&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true&nullCatalogMeansCurrent=true"
$javaArgs = @('-jar', $jar, '--spring.profiles.active=local', '--server.address=127.0.0.1',
    "--server.port=$backend", '--spring.data.redis.host=127.0.0.1', "--spring.data.redis.port=$redis",
    "--spring.data.redis.database=$redisDb", "--spring.datasource.dynamic.datasource.master.url=$jdbc",
    "--logging.file.name=$(Join-Path $RunDir 'spring.log')")
if ($config.DB_PASSWORD.Length -eq 0) { $javaArgs += '--spring.datasource.dynamic.datasource.master.password=' }
$guestOrdersEnabled = (!$MenuOnly).ToString().ToLowerInvariant()
$h5Env = @{
    VITE_GUEST_TABLE_ORDERS_ENABLED = $guestOrdersEnabled
    VITE_GUEST_PRINT_QUEUE_ENABLED = 'true'
    VITE_GUEST_VIETQR_ENABLED = 'true'
    VITE_GUEST_DELIVERY_ENABLED = 'true'
    VITE_GUEST_TABLE_VOUCHER_ENABLED = 'false'
}
$adminEnv = $h5Env.Clone()
$adminEnv.VITE_GUEST_TABLE_ORDERS_ENABLED = 'true'
$adminEnv.VITE_BASE_URL = ''
$adminEnv.VITE_UPLOAD_URL = '/admin-api/infra/file/upload'
$adminEnv.VITE_MALL_H5_DOMAIN = $qrBase
$adminEnv.VITE_MALL_H5_PROXY_TARGET = $h5Url
$adminEnv.VITE_MALL_H5_API_TARGET = $backendUrl
$adminEnv.VITE_OPEN = 'false'
$backendEnv = @{
    YSHOP_DB_USERNAME = $config.DB_USER
    YSHOP_DB_PASSWORD = $config.DB_PASSWORD
    YSHOP_GUEST_TABLE_ORDERS_ENABLED = $guestOrdersEnabled
    YSHOP_GUEST_PRINT_QUEUE_ENABLED = 'true'
    VND_PILOT_SHOP_IDS = '91001'
    YSHOP_COUNTER_ORDER_SHOP_IDS = '91001'
    YSHOP_SPLIT_PAYMENT_SHOP_IDS = '91001'
    YSHOP_GUEST_VIETQR_MODE = 'simulated'
    YSHOP_DELIVERY_MAP_MODE = 'simulated'
    YSHOP_GUEST_TABLE_VOUCHER_BASIS_POINTS = '0'
    YSHOP_MOCK_AUTH_ENABLED = 'false'
    YSHOP_ADMIN_UI_URL = $adminUrl
}

if ($DryRun) {
    Write-Host "Sẽ kiểm tra MySQL qua $mysql (127.0.0.1:$db, schema $($config.DB_SCHEMA), MYSQL_PWD)."
    Write-Host "Sẽ chạy Redis từ Laragon trên 127.0.0.1:$redis nếu cổng trống, rồi kiểm tra PING."
    if ($buildReason) {
        Write-Host "Sẽ chạy mvn $mavenArgs vì $buildReason."
    } elseif ($NoBuild) {
        Write-Host 'Sẽ bỏ qua build backend theo -NoBuild.'
        if (!$jarExists) { Write-Host "Thiếu $jar. Cần bỏ -NoBuild khi chạy thật." }
    } else {
        Write-Host "Sẽ dùng lại $jar vì không có tệp nguồn mới hơn."
    }
    Write-Host "Sẽ chạy java $(Join-NativeArguments $javaArgs) và kiểm tra $backendUrl$productsPath."
    $backendEnv.GetEnumerator() | Sort-Object Name | Where-Object { $_.Name -notlike 'YSHOP_DB_*' } |
        ForEach-Object { Write-Host "  $($_.Name)=$($_.Value)" }
    Write-Host '  YSHOP_GUEST_VIETQR_SIMULATED_CHECKSUM_KEY sẽ lấy từ cấu hình hoặc tạo ngẫu nhiên.'
    Write-Host 'Sẽ build UniApp H5 bằng uni build -p h5 rồi phục vụ bản build qua Vite preview.'
    $h5Env.GetEnumerator() | Sort-Object Name | ForEach-Object { Write-Host "  $($_.Name)=$($_.Value)" }
    Write-Host "Sẽ chạy node demo-frontends.mjs h5 $h5 và node demo-frontends.mjs admin $admin $adminHost."
    Write-Host 'Biến môi trường Admin:'
    $adminEnv.GetEnumerator() | Sort-Object Name | ForEach-Object { Write-Host "  $($_.Name)=$($_.Value)" }
    Write-Host "Sẽ kiểm tra $adminUrl/, $adminUrl/h5/ và $adminUrl$productsPath."
    Write-Host "Địa chỉ H5 trên mã QR: $qrBase"
    Write-Host 'PID và nhật ký sẽ nằm trong demo\.run.'
    if ($OpenBrowser) { Write-Host "Sẽ mở $adminUrl/." }
    return
}

$lock = Enter-DemoLock
$startedProcesses = [ordered]@{}
try {
    foreach ($name in @('admin', 'h5', 'backend', 'redis')) {
        $pidFile = Join-Path $RunDir "$name.pid"
        if (!(Test-Path -LiteralPath $pidFile -PathType Leaf)) { continue }
        if (Get-RecordedDemoProcess $pidFile) { throw 'Demo đã chạy. Dùng stop-demo.ps1 trước khi chạy lại.' }
        Remove-Item -LiteralPath $pidFile
    }
    foreach ($port in @($backend, $admin, $h5)) {
        if (Test-DemoTcpPort $port) { throw "Cổng $port đang được dùng. Hãy đổi cổng tương ứng trong demo.local.env." }
    }
    Write-Host "Đang kiểm tra MySQL và schema $($config.DB_SCHEMA)..."
    $null = Invoke-DemoMySql $config $mysql -Query 'SELECT 1'
    $needed = [ordered]@{
        'pos-05-guest-bank-transfer.sql' = "TABLE_NAME='yshop_store_guest_cash_ledger' AND COLUMN_NAME='method'"
        'pos-06-counter-order.sql' = "TABLE_NAME='yshop_store_order' AND COLUMN_NAME='order_source'"
        'pos-08-settlement.sql' = "TABLE_NAME='yshop_store_guest_label_job' AND COLUMN_NAME='note'"
        'pos-10-cash-shift.sql' = "TABLE_NAME='yshop_store_guest_cash_ledger' AND COLUMN_NAME='shift_id'"
        'ban-02-table-service.sql' = "TABLE_NAME='yshop_store_guest_cash_ledger' AND COLUMN_NAME='table_payment_id'"
        'gio-01-shop-hours.sql' = "TABLE_NAME='yshop_store_order_pause' AND COLUMN_NAME='active_marker'"
        'ban-03-split-payment.sql' = "TABLE_NAME='yshop_store_order' AND COLUMN_NAME='collected_price'"
        'pl-01-shop-policy.sql' = "TABLE_NAME='yshop_store_order' AND COLUMN_NAME='guest_policy_id'"
        'pay-05-payos.sql' = "TABLE_NAME='yshop_store_guest_vietqr_event' AND COLUMN_NAME='reference_scope'"
        'pay-06-vietqr-reconcile.sql' = "TABLE_NAME='yshop_store_guest_vietqr_review' AND COLUMN_NAME='ledger_id'"
        'ban-04-partial-refund.sql' = "TABLE_NAME='yshop_store_order_refund_item' AND COLUMN_NAME='order_id'"
    }
    $missing = foreach ($file in $needed.Keys) {
        $found = Invoke-DemoMySql $config $mysql -Query "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND $($needed[$file])"
        if ([int]$found -eq 0) { $file }
    }
    if ($missing) {
        throw "Schema $($config.DB_SCHEMA) thiếu cột. Sao lưu rồi chạy lần lượt $($missing -join ', ') trong yshop-drink-boot3\sql, xem demo\README.md."
    }
    $java = Find-DemoExecutable 'java.exe' $config.JAVA_EXE 'Cài JDK 17 hoặc điền JAVA_EXE.'
    $node = Find-DemoExecutable 'node.exe' '' 'Cần Node.js trong PATH.'
    if (!(Test-Path -LiteralPath (Join-Path $adminDir 'node_modules\vite\dist\node\index.js'))) {
        throw 'Thiếu Vite trong node_modules của Admin. Cần thư mục Admin đã chuẩn bị sẵn phụ thuộc.'
    }
    $uniFile = 'node_modules\@dcloudio\vite-plugin-uni\bin\uni.js'
    $toolchain = $config.H5_TOOLCHAIN
    if (!$toolchain) {
        $verification = Join-Path (Split-Path -Parent $RepoDir) '.yshop-h5-verification'
        $toolchain = Get-ChildItem -LiteralPath $verification -Directory -Filter 'yshop-h5-*' -ErrorAction SilentlyContinue |
            Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName $uniFile) -PathType Leaf } |
            Select-Object -First 1 -ExpandProperty FullName
    }
    if (!$toolchain -or !(Test-Path -LiteralPath (Join-Path $toolchain $uniFile) -PathType Leaf)) {
        throw 'Thiếu bộ công cụ UniApp. Điền H5_TOOLCHAIN bằng đường dẫn đến dự án công cụ đã có các phụ thuộc.'
    }
    $toolchain = (Resolve-Path -LiteralPath $toolchain).Path
    $checksumKey = $config.VIETQR_CHECKSUM_KEY
    if (!$checksumKey) {
        $random = [Security.Cryptography.RandomNumberGenerator]::Create()
        try {
            $bytes = New-Object byte[] 32
            $random.GetBytes($bytes)
            $checksumKey = [Convert]::ToBase64String($bytes)
        } finally { $random.Dispose() }
    }
    if ([Text.Encoding]::UTF8.GetByteCount($checksumKey) -lt 32) {
        throw 'VIETQR_CHECKSUM_KEY phải dài ít nhất 32 byte.'
    }
    $backendEnv.YSHOP_GUEST_VIETQR_SIMULATED_CHECKSUM_KEY = $checksumKey

    if ($buildReason) {
        $maven = Find-DemoExecutable 'mvn.cmd' $config.MAVEN_CMD 'Cần Maven trong PATH hoặc điền MAVEN_CMD.'
        Write-Host "Đang build backend bằng Maven vì $buildReason. Xem tiến độ trong demo\.run\maven.log."
        Push-Location -LiteralPath $bootDir
        $oldJavaHome = $env:JAVA_HOME
        $oldPreference = $ErrorActionPreference
        try {
            if ($config.JAVA_EXE) { $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $java) }
            $ErrorActionPreference = 'Continue'
            & $maven @mavenArgs *> (Join-Path $RunDir 'maven.log')
            if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath $jar -PathType Leaf)) {
                throw 'Build backend thất bại. Xem demo\.run\maven.log.'
            }
        } finally {
            $ErrorActionPreference = $oldPreference
            $env:JAVA_HOME = $oldJavaHome
            Pop-Location
        }
    }

    Write-Host 'Đang build H5. Xem tiến độ trong demo\.run\h5-build.log.'
    Start-DemoExecutable 'h5-build' $node @($frontends, 'build-h5', $toolchain) $RunDir $h5Env -Wait

    $redisProcess = $null
    if (!(Test-DemoTcpPort $redis)) {
        $redisExe = Find-LaragonTool $config 'redis\*\redis-server.exe'
        $redisArgs = @('--bind', '127.0.0.1', '--port', "$redis", '--save', '', '--appendonly', 'no')
        $redisProcess = Start-DemoExecutable 'redis' $redisExe $redisArgs $RunDir
    } elseif (!(Test-DemoTcpPort $redis -RedisPing)) {
        throw "Cổng $redis đã có dịch vụ nhưng không trả lời Redis PING. Kiểm tra Redis hoặc chọn cổng khác."
    }
    Wait-DemoReady 'redis' $redisProcess 15 { Test-DemoTcpPort $redis -RedisPing }

    $backendProcess = Start-DemoExecutable 'backend' $java $javaArgs $RunDir $backendEnv
    Wait-DemoReady 'backend' $backendProcess 120 { Test-DemoHttp "$backendUrl$productsPath" -Products }
    $h5Process = Start-DemoExecutable 'h5' $node @($frontends, 'h5', "$h5") $RunDir
    Wait-DemoReady 'h5' $h5Process 30 { Test-DemoHttp "$h5Url/h5/" }
    # Lỗi ở trang giới thiệu không được chặn bản demo.
    try {
        $env:INTRO_TABLE_TOKEN = Invoke-DemoMySql $config $mysql -Query "SELECT token FROM yshop_store_table WHERE shop_id = 91001 AND enabled = b'1' ORDER BY label LIMIT 1"
        $env:INTRO_H5_BASE = $qrBase
        $env:SALES_NAME = $config.SALES_NAME
        $env:SALES_PHONE = $config.SALES_PHONE
        $env:SALES_EMAIL = $config.SALES_EMAIL
        $env:SALES_ADDRESS = $config.SALES_ADDRESS
        $env:SALES_BUSINESS = $config.SALES_BUSINESS
        $env:SALES_AREA = $config.SALES_AREA
        $env:SALES_HOURS = $config.SALES_HOURS
        $env:SALES_DATA_POLICY = $config.SALES_DATA_POLICY
        & $node (Join-Path $DemoDir 'gioi-thieu-config.mjs')
        if ($LASTEXITCODE -ne 0) { throw "mã $LASTEXITCODE" }
    } catch { Write-Host "Chưa tạo được nút dùng thử cho trang giới thiệu ($($_.Exception.Message))." }
    $adminProcess = Start-DemoExecutable 'admin' $node @($frontends, 'admin', "$admin", $adminHost) $adminDir $adminEnv
    Wait-DemoReady 'admin' $adminProcess 60 {
        (Test-DemoHttp "$adminUrl/") -and (Test-DemoHttp "$adminUrl/h5/") -and
            (Test-DemoHttp "$adminUrl$productsPath" -Products)
    }
} catch {
    foreach ($name in @('admin', 'h5', 'backend', 'redis')) {
        if (!$startedProcesses.Contains($name)) { continue }
        $file = Join-Path $RunDir "$name.pid"
        try {
            if (Test-Path -LiteralPath $file -PathType Leaf) {
                Stop-RecordedDemoProcess $file
            } else {
                $process = $startedProcesses[$name]
                if (!$process.HasExited) { Stop-Process -InputObject $process }
            }
        } catch { Write-Warning "Không dọn được $name. $($_.Exception.Message)" }
    }
    throw
} finally {
    $lock.Dispose()
}

Write-Host "Admin: $adminUrl/"
Write-Host "Trang giới thiệu cho chủ quán: $(if ($ip) { "http://${ip}:$admin" } else { $adminUrl })/gioi-thieu.html"
if ($MenuOnly) { Write-Host 'H5 đang ở chế độ chỉ xem thực đơn.' }
if ($ip) {
    Write-Host "Admin trên mạng nội bộ: http://${ip}:$admin/"
    Write-Host "H5 trên điện thoại: $qrBase"
    Write-Host 'Nếu đổi mạng Wi-Fi, kiểm tra DEMO_LAN_IP để VITE_MALL_H5_DOMAIN trỏ tới IP mới và chạy lại demo.'
} else {
    Write-Host "H5 trên máy này: $qrBase"
    Write-Host 'Chưa tìm được IP mạng nội bộ. Điền DEMO_LAN_IP bằng IPv4 của máy rồi chạy lại để quét QR bằng điện thoại.'
}
Write-Host 'Thu ngân: vncashier. Pha chế: vnbarista. Mật khẩu mẫu chung: YshopVnLocal2026.'
Write-Host 'Dùng tài khoản quản trị đã chuẩn bị để mở danh sách chi nhánh → Tiệm Trà Nhà Gạo → Bàn & QR → Bàn 01–04.'
if ($OpenBrowser) { Start-Process $adminUrl }
