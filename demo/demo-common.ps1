$ErrorActionPreference = 'Stop'
$DemoDir = $PSScriptRoot
$RepoDir = Split-Path -Parent $DemoDir
$RunDir = Join-Path $DemoDir '.run'

function Test-DemoSourceNewerThan {
    param([string]$Directory, [datetime]$Timestamp)

    $directories = New-Object 'System.Collections.Generic.Stack[string]'
    $directories.Push($Directory)
    while ($directories.Count -gt 0) {
        foreach ($item in Get-ChildItem -LiteralPath $directories.Pop() -Force) {
            if ($item.PSIsContainer) {
                if ($item.Name -ne 'target') { $directories.Push($item.FullName) }
            } elseif ($item.Extension -in @('.java', '.xml', '.yaml') -and $item.LastWriteTimeUtc -gt $Timestamp) {
                return $true
            }
        }
    }
    return $false
}

function Read-DemoConfig {
    param([switch]$Preview)

    $example = Join-Path $DemoDir 'demo.local.env.example'
    $local = Join-Path $DemoDir 'demo.local.env'
    if (!(Test-Path -LiteralPath $local -PathType Leaf)) {
        if (!$Preview) {
            throw 'Chưa có demo.local.env. Sao chép demo.local.env.example và điền tài khoản MySQL của schema mẫu.'
        }
        Write-Host 'Chạy thử với cấu hình mẫu vì chưa có demo.local.env.'
        $local = $example
    }

    $config = @{}
    foreach ($file in @($example, $local) | Select-Object -Unique) {
        $hasSchema = $false
        foreach ($line in Get-Content -LiteralPath $file -Encoding UTF8) {
            if ($line -match '^\s*(#|$)') { continue }
            if ($line -notmatch '^\s*([A-Z][A-Z0-9_]*)\s*=(.*)$') {
                throw "Có dòng cấu hình không đúng dạng TÊN=giá trị trong $file."
            }
            $name = $Matches[1]
            if ($name -eq 'DB_SCHEMA') { $hasSchema = $true }
            $value = $Matches[2]
            if ($name -notin @('DB_PASSWORD', 'VIETQR_CHECKSUM_KEY')) { $value = $value.Trim() }
            $config[$name] = $value
        }
    }
    if (!$hasSchema) { throw 'Thiếu DB_SCHEMA trong demo.local.env.' }
    if ($config.DB_SCHEMA -notmatch '^[A-Za-z0-9_-]{1,64}$') {
        throw 'DB_SCHEMA chỉ được chứa chữ ASCII, số, dấu gạch dưới và dấu gạch ngang.'
    }
    return $config
}

function Get-DemoPort {
    param([hashtable]$Config, [string]$Name)
    $port = 0
    if (![int]::TryParse($Config[$Name], [ref]$port) -or $port -lt 1 -or $port -gt 65535) {
        throw "$Name phải là số cổng từ 1 đến 65535."
    }
    return $port
}

function Find-LaragonTool {
    param([hashtable]$Config, [string]$Pattern, [switch]$Preview)

    $location = Join-Path $Config.LARAGON_ROOT "bin\$Pattern"
    $tool = Get-ChildItem -Path $location -File -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1
    if ($tool) { return $tool.FullName }
    if ($Preview) { return $location }
    throw "Không tìm thấy công cụ Laragon tại $location. Kiểm tra LARAGON_ROOT."
}

function Join-NativeArguments {
    param([string[]]$Values)

    # Start-Process ghép tham số thành một chuỗi. Giữ nguyên dấu nháy và dấu \ theo quy tắc Windows.
    return (($Values | ForEach-Object {
        '"' + ($_ -replace '(\\*)"', '$1$1\"' -replace '(\\+)$', '$1$1') + '"'
    }) -join ' ')
}

function Invoke-DemoMySql {
    param([hashtable]$Config, [string]$Client, [string]$SqlFile, [string]$Query)

    if ([string]::IsNullOrWhiteSpace($Config.DB_USER)) {
        throw 'Điền DB_USER trong demo.local.env trước khi kết nối MySQL.'
    }
    $port = Get-DemoPort $Config 'DB_PORT'
    $arguments = @('--no-defaults', '--no-login-paths', '--protocol=TCP', '--host=127.0.0.1',
        "--port=$port", "--user=$($Config.DB_USER)",
        '--connect-timeout=5', '--default-character-set=utf8mb4', '--batch', '--binary-mode',
        '--one-database')
    # Tên schema phải đứng cuối. Dùng --database cùng --one-database thì mysql bỏ qua mọi câu lệnh mà vẫn trả mã 0.
    $previousPassword = $env:MYSQL_PWD
    try {
        $env:MYSQL_PWD = $Config.DB_PASSWORD
        if ($SqlFile) {
            $process = Start-Process -FilePath $Client -ArgumentList (Join-NativeArguments ($arguments + $Config.DB_SCHEMA)) `
                -RedirectStandardInput $SqlFile -NoNewWindow -Wait -PassThru
            if ($process.ExitCode -ne 0) { throw "MySQL báo lỗi khi nạp $SqlFile (mã $($process.ExitCode))." }
        } else {
            $result = & $Client @arguments --skip-column-names "--execute=$Query" $Config.DB_SCHEMA
            if ($LASTEXITCODE -ne 0) {
                throw 'Không kết nối được MySQL/schema mẫu. Mở MySQL trong Laragon và kiểm tra cổng, tên schema, tài khoản.'
            }
            return $result
        }
    } finally {
        $env:MYSQL_PWD = $previousPassword
    }
}

function Enter-DemoLock {
    New-Item -ItemType Directory -Path $RunDir -Force | Out-Null
    try {
        return [IO.File]::Open((Join-Path $RunDir 'launcher.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    } catch [IO.IOException] {
        throw 'Một lệnh demo khác đang chạy. Hãy chờ lệnh đó kết thúc.'
    }
}

function Get-RecordedDemoProcess {
    param([string]$PidFile)

    $record = Get-Content -LiteralPath $PidFile -Raw | ConvertFrom-Json
    if (!$record.id -or !$record.started) { throw "Tệp PID không hợp lệ ($PidFile)." }
    $process = Get-Process -Id ([int]$record.id) -ErrorAction SilentlyContinue
    if ($process -and !$process.HasExited -and
        $process.StartTime.ToUniversalTime().Ticks.ToString() -eq $record.started) {
        return $process
    }
}

function Stop-RecordedDemoProcess {
    param([string]$PidFile, [switch]$Preview)

    $process = Get-RecordedDemoProcess $PidFile
    if ($process) {
        if ($Preview) {
            Write-Host "Sẽ dừng $([IO.Path]::GetFileNameWithoutExtension($PidFile)) (PID $($process.Id))."
            return
        }
        Stop-Process -InputObject $process
        if (!$process.WaitForExit(5000)) { throw "Tiến trình $($process.Id) chưa dừng." }
        Write-Host "Đã dừng $([IO.Path]::GetFileNameWithoutExtension($PidFile))."
    } else {
        Write-Host "Tiến trình đã thoát hoặc Windows đã cấp PID cho tiến trình khác ($PidFile)."
    }
    if (!$Preview) { Remove-Item -LiteralPath $PidFile }
}
