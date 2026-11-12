<#
Khởi động hệ thống PBL4 để demo trên 1 laptop Windows, mỗi dịch vụ 1 cửa sổ PowerShell riêng.

  Kiểm tra trước (không bật gì):  .\scripts\start-demo.ps1 -CheckOnly
  Demo luồng stream:              .\scripts\start-demo.ps1 -EspIp 192.168.1.50
  Thêm AI cho ảnh chụp tay/app:   .\scripts\start-demo.ps1 -EspIp 192.168.1.50 -WithPredict
  Thử bằng webcam laptop:         .\scripts\start-demo.ps1 -Webcam

Script KHÔNG tự bật MySQL / MongoDB (cần quyền admin, mỗi máy cài một kiểu): nó chỉ kiểm tra và chỉ cách bật.
Device key cho demo_web.py lấy từ biến môi trường PBL4_DEVICE_KEY hoặc tham số -DeviceKey;
key chỉ truyền qua biến môi trường cho cửa sổ con, không in ra màn hình, không ghi vào file.

Chạy bị chặn ("running scripts is disabled"): chạy 1 lần trong PowerShell
  Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
#>
param(
    [string]$EspIp = "",          # IP của ESP32-CAM (xem Serial Monitor), stream ở http://<EspIp>:81/stream
    [switch]$Webcam,              # dùng webcam laptop thay cho ESP32
    [string]$DeviceKey = "",      # device key; trống thì dùng biến môi trường PBL4_DEVICE_KEY
    [switch]$WithPredict,         # bật thêm server.py (cổng 8001): chỉ cần cho ảnh chụp tay / upload từ app
    [switch]$NoWeb,               # không bật web admin (Vite, cổng 8000)
    [switch]$CheckOnly            # chỉ kiểm tra, không bật dịch vụ nào
)

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Problems = New-Object System.Collections.Generic.List[string]

function Say($text, $color = "Gray") { Write-Host $text -ForegroundColor $color }
function Ok($text) { Say "  [OK]  $text" "Green" }
function Warn($text) { Say "  [!]   $text" "Yellow" }
function Bad($text) { Say "  [X]   $text" "Red"; $Problems.Add($text) }

# Đọc file .env (KEY=VALUE, bỏ dòng trống và comment). Không in giá trị nào ra màn hình.
function Read-DotEnv($path) {
    $vars = @{}
    if (-not (Test-Path $path)) { return $vars }
    foreach ($line in Get-Content -Path $path -Encoding UTF8) {
        $t = $line.Trim()
        if ($t -eq "" -or $t.StartsWith("#") -or -not $t.Contains("=")) { continue }
        $i = $t.IndexOf("=")
        $vars[$t.Substring(0, $i).Trim()] = $t.Substring($i + 1).Trim()
    }
    return $vars
}

function Test-Port($hostName, [int]$port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $wait = $client.BeginConnect($hostName, $port, $null, $null)
        if (-not $wait.AsyncWaitHandle.WaitOne(1500)) { return $false }
        $client.EndConnect($wait)
        return $true
    } catch { return $false } finally { $client.Close() }
}

# IP LAN thật của laptop: card mạng có default gateway (WiFi / dây). Bỏ qua card ảo VMware, Hyper-V, WSL:
# lấy nhầm IP card ảo thì ESP32 và điện thoại không gọi được server.
function Get-LanIp {
    $configs = Get-NetIPConfiguration | Where-Object {
        $_.IPv4DefaultGateway -and $_.NetAdapter.Status -eq "Up" -and $_.InterfaceAlias -notmatch "VMware|vEthernet|VirtualBox|WSL|Loopback"
    }
    foreach ($c in $configs) {
        foreach ($a in $c.IPv4Address) { return @{ Ip = $a.IPAddress; Alias = $c.InterfaceAlias } }
    }
    return $null
}

# Bật 1 dịch vụ trong cửa sổ PowerShell mới. Tên cửa sổ bắt đầu bằng "PBL4" để dễ tìm và tắt (Ctrl+C).
function Start-Window($title, $dir, $command) {
    $script = "`$Host.UI.RawUI.WindowTitle = '$title'; Set-Location -LiteralPath '$dir'; $command"
    Start-Process powershell -WorkingDirectory $dir -ArgumentList "-NoExit", "-Command", $script | Out-Null
    Ok "Đã mở cửa sổ '$title'"
}

Say ""
Say "=== PBL4: kiểm tra trước khi demo ===" "Cyan"

# ---------- mạng ----------
$lan = Get-LanIp
if ($lan) {
    Ok "IP LAN của laptop: $($lan.Ip) ($($lan.Alias))"
} else {
    Bad "Không thấy card mạng nào có Internet/gateway. Kết nối WiFi (hotspot PBL4demo) rồi chạy lại."
}

# ---------- công cụ ----------
foreach ($tool in @("go", "python")) {
    if (Get-Command $tool -ErrorAction SilentlyContinue) { Ok "Có lệnh $tool" } else { Bad "Không tìm thấy lệnh $tool trong PATH" }
}
if (-not $NoWeb) {
    if (Get-Command npm -ErrorAction SilentlyContinue) { Ok "Có lệnh npm" } else { Bad "Không tìm thấy npm (cần cho web admin; hoặc chạy với -NoWeb)" }
    if (-not (Test-Path (Join-Path $Root "Web\node_modules"))) { Bad "Web chưa cài thư viện: cd Web; npm install" }
}

# ---------- cấu hình ----------
$envPath = Join-Path $Root "Server\.env"
$cfg = Read-DotEnv $envPath
if ($cfg.Count -eq 0) {
    Bad "Thiếu Server\.env: chép Server\.env.example thành Server\.env rồi điền DB, MONGO, JWT_SECERT..."
} else {
    Ok "Đọc được Server\.env"
}
$model = Join-Path $Root "AI\ai-service\model\food30.onnx"
if (Test-Path $model) { Ok "Có model food30.onnx" } else { Bad "Thiếu AI\ai-service\model\food30.onnx (model không có trên GitHub)" }

# ---------- database ----------
$dbHost = if ($cfg["DB_HOST"]) { $cfg["DB_HOST"] } else { "localhost" }
$dbPort = if ($cfg["DB_PORT"]) { [int]$cfg["DB_PORT"] } else { 3306 }
if (Test-Port $dbHost $dbPort) {
    Ok "MySQL đang chạy ở ${dbHost}:$dbPort"
} else {
    Bad "MySQL chưa chạy ở ${dbHost}:$dbPort (DB_HOST/DB_PORT trong Server\.env)"
    $svc = Get-Service -Name "MySQL*" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($svc) { Say "        Có dịch vụ Windows '$($svc.Name)' ($($svc.Status)). Bật: mở PowerShell 'Run as administrator' rồi chạy: Start-Service $($svc.Name)" }
    Say "        Lưu ý: dịch vụ đó phải nghe đúng cổng $dbPort."
}

$mongoHost = "localhost"; $mongoPort = 27017
if ($cfg["MONGO_URI"] -match "^mongodb://(?:[^@/]+@)?([^:/,]+)(?::(\d+))?") {
    $mongoHost = $Matches[1]
    if ($Matches[2]) { $mongoPort = [int]$Matches[2] }
}
if (Test-Port $mongoHost $mongoPort) {
    Ok "MongoDB đang chạy ở ${mongoHost}:$mongoPort"
} else {
    Bad "MongoDB chưa chạy ở ${mongoHost}:$mongoPort (MONGO_URI trong Server\.env). Server Go sẽ dừng ngay nếu thiếu MongoDB."
}

# ---------- lưu ảnh ----------
if (-not $cfg["R2_BUCKET"]) {
    if (-not $cfg["UPLOAD_DIR"]) {
        Bad "Chưa cấu hình nơi lưu ảnh: đặt R2_* hoặc UPLOAD_DIR trong Server\.env (scan cần lưu ảnh)"
    } elseif ($cfg["UPLOAD_PUBLIC_URL"] -match "localhost|127\.0\.0\.1") {
        Warn "UPLOAD_PUBLIC_URL đang là localhost: điện thoại không mở được ảnh. Đổi thành http://$($lan.Ip):8080/uploads"
    }
}

# ---------- cổng đang bị chiếm ----------
$ports = @{ 8080 = "Server Go"; 8002 = "demo_web.py" }
if ($WithPredict) { $ports[8001] = "server.py" }
if (-not $NoWeb) { $ports[8000] = "web admin" }
foreach ($p in $ports.Keys) {
    if (Test-Port "127.0.0.1" $p) { Bad "Cổng $p ($($ports[$p])) đang có chương trình khác dùng. Tắt cửa sổ 'PBL4 ...' cũ (Ctrl+C) rồi chạy lại." }
}

# ---------- camera + device key ----------
if (-not $DeviceKey) { $DeviceKey = $env:PBL4_DEVICE_KEY }
if ($Webcam) {
    $source = "0"
    Ok "Nguồn video: webcam laptop"
} elseif ($EspIp) {
    $source = "http://${EspIp}:81/stream"
    if (Test-Port $EspIp 81) { Ok "ESP32 trả lời ở $source" } else { Bad "Không kết nối được $source (ESP32 chưa bật, khác WiFi, hoặc sai IP)" }
} else {
    $source = ""
    Warn "Chưa chọn camera: thêm -EspIp <IP ESP32> hoặc -Webcam (demo_web.py sẽ không được bật)"
}
if ($DeviceKey) {
    Ok "Có device key (không hiển thị): món đã chốt sẽ được gửi sang Go"
} else {
    Warn "Chưa có device key (-DeviceKey hoặc biến môi trường PBL4_DEVICE_KEY): AI chỉ nhận diện, KHÔNG lưu vào DB, app không thấy kết quả"
}
if ($lan) {
    Say ""
    Say "  Firmware ESP32: SERVER_URL trong Firmware\esp32-cam\secrets.h phải là http://$($lan.Ip):8080" "White"
    Say "  App Android: API_URL trong Mobile\local.properties phải là http://$($lan.Ip):8080" "White"
}

Say ""
if ($Problems.Count -gt 0) {
    Say "Còn $($Problems.Count) vấn đề ở trên (dấu [X]). Sửa xong rồi chạy lại." "Red"
    if (-not $CheckOnly) { Say "Không bật dịch vụ nào." "Red" }
    exit 1
}
if ($CheckOnly) {
    Say "Mọi thứ sẵn sàng. Bỏ -CheckOnly để bật các dịch vụ." "Green"
    exit 0
}

# ---------- bật dịch vụ ----------
Say "=== Bật dịch vụ ===" "Cyan"
Start-Window "PBL4 Server Go" (Join-Path $Root "Server") "go run ./cmd/api"

Say "  Chờ Server Go sẵn sàng (lần đầu go run phải biên dịch, có thể mất 1-2 phút)..."
$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:8080/health" -UseBasicParsing -TimeoutSec 2
        if ($r.StatusCode -eq 200) { $ready = $true; break }
    } catch { }
    Start-Sleep -Seconds 2
}
if ($ready) { Ok "Server Go đã chạy: http://$($lan.Ip):8080/health" } else { Warn "Sau 3 phút Server Go vẫn chưa trả lời /health: xem lỗi trong cửa sổ 'PBL4 Server Go'" }

$aiDir = Join-Path $Root "AI\ai-service"
if ($WithPredict) {
    Start-Window "PBL4 AI server.py" $aiDir "python server.py --host 127.0.0.1"
}
if ($source) {
    # cửa sổ con thừa hưởng biến môi trường của cửa sổ này: key không nằm trong dòng lệnh, không hiện ra màn hình
    $env:PBL4_DEVICE_KEY = $DeviceKey
    $env:PBL4_GO_URL = "http://127.0.0.1:8080"
    Start-Window "PBL4 AI demo_web.py" $aiDir "python demo_web.py --source $source --open"
}
if (-not $NoWeb) {
    Start-Window "PBL4 Web admin" (Join-Path $Root "Web") "npm run dev"
    Say "  Web admin: http://localhost:8000 (trang Camera nhận diện: /live/)" "White"
}
Say ""
Say "Xong. Tắt từng dịch vụ: bấm vào cửa sổ 'PBL4 ...' rồi Ctrl+C." "Green"
