<#
Kiểm nhanh hệ thống demo PBL4 (không đăng nhập, không bật / sửa gì): in 6 dòng xanh / đỏ.

  .\scripts\kiem-demo.ps1
  .\scripts\kiem-demo.ps1 -Image D:\anh\pho.jpg                 (gửi 1 ảnh tới AI /predict, tên file = mã món mong đợi)
  .\scripts\kiem-demo.ps1 -Image D:\anh\a.jpg -Expect bun_bo_hue

Ảnh mẫu: dùng ảnh của người dùng, KHÔNG commit ảnh vào repo. Mã món là chữ thường nối "_" (pho, bun_bo_hue...).
Server Go có /health dạng JSON {status, mysql, mongo, ai, version} (máy B) thì dòng Server in thêm trạng thái từng phần.
Viết cho Windows PowerShell 5.1. File lưu UTF-8 có BOM.
#>
param(
    [string]$Image = $env:PBL4_ANH_MAU,   # ảnh JPEG mẫu cho dòng 6; trống thì bỏ qua dòng đó (vàng)
    [string]$Expect = "",                 # mã món mong đợi; trống thì lấy tên file ảnh (không đuôi)
    [string]$ServerUrl = "http://127.0.0.1:8080",
    [string]$AiUrl = "http://127.0.0.1:8001"
)

$ErrorActionPreference = "Stop"
$Rows = New-Object System.Collections.Generic.List[object]
function Row($part, $ok, $note) { $Rows.Add([pscustomobject]@{ Part = $part; Ok = $ok; Note = $note }) }

function Test-Port($hostName, [int]$port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $wait = $client.BeginConnect($hostName, $port, $null, $null)
        if (-not $wait.AsyncWaitHandle.WaitOne(1000)) { return $false }
        $client.EndConnect($wait)
        return $true
    } catch { return $false } finally { $client.Close() }
}

function Get-Json($url) {
    # trả (mã HTTP, đối tượng JSON hoặc $null); lỗi kết nối -> mã 0
    try {
        $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
        $obj = $null
        try { $obj = $r.Content | ConvertFrom-Json } catch { }
        return @($r.StatusCode, $obj)
    } catch {
        $code = 0
        if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
        return @($code, $null)
    }
}

# 1-2. database
if (Test-Port "127.0.0.1" 3306) { Row "MySQL (3306)" $true "cổng mở" } else { Row "MySQL (3306)" $false "cổng đóng: Start-Service MySQL80 (quyền admin)" }
if (Test-Port "127.0.0.1" 27017) { Row "MongoDB (27017)" $true "cổng mở" } else { Row "MongoDB (27017)" $false "cổng đóng: Start-Service MongoDB (quyền admin)" }

# 3. Server Go /health (bản mới của máy B trả thêm mysql / mongo / ai)
$code, $h = Get-Json "$ServerUrl/health"
if ($code -eq 200) {
    $parts = @()
    foreach ($k in "mysql", "mongo", "ai") {
        if ($h -and $h.PSObject.Properties[$k]) { $parts += "${k}=$($h.$k)" }
    }
    if ($h -and $h.PSObject.Properties["version"]) { $parts += "version=$($h.version)" }
    $bad = @($parts | Where-Object { $_ -match "=(down|error|fail|false)" })
    $note = if ($parts.Count -gt 0) { "/health: " + ($parts -join ", ") } else { "/health 200" }
    Row "Server Go (8080)" ($bad.Count -eq 0) $note
} else {
    Row "Server Go (8080)" $false $(if ($code -eq 0) { "không kết nối được: chạy scripts\start-demo.ps1" } else { "/health trả $code" })
}

# 4. AI /health
$code, $null = Get-Json "$AiUrl/health"
if ($code -eq 200) { Row "AI server.py (8001)" $true "/health 200" }
else { Row "AI server.py (8001)" $false $(if ($code -eq 0) { "không kết nối được: chạy scripts\start-demo.ps1" } else { "/health trả $code" }) }

# 5. API công khai: danh sách quán (không cần token)
$code, $s = Get-Json "$ServerUrl/api/v1/stores"
if ($code -eq 200) {
    $n = $null
    if ($s -and $s.PSObject.Properties["total"]) { $n = $s.total }
    elseif ($s -and $s.PSObject.Properties["items"]) { $n = @($s.items).Count }
    elseif ($s -is [array]) { $n = $s.Count }
    $ok = ($n -eq $null) -or ($n -gt 0)
    Row "GET /api/v1/stores" $(if ($ok) { $true } else { $null }) $(if ($n -ne $null) { "200, $n quán$(if (-not $ok) { ' (DB rỗng? chưa seed)' })" } else { "200" })
} else {
    Row "GET /api/v1/stores" $false $(if ($code -eq 0) { "không kết nối được" } else { "trả $code (DB lỗi?)" })
}

# 6. AI đoán 1 ảnh mẫu
if (-not $Image) {
    Row "AI /predict" $null "bỏ qua: chưa có ảnh mẫu (-Image <file.jpg> hoặc biến môi trường PBL4_ANH_MAU)"
} elseif (-not (Test-Path $Image)) {
    Row "AI /predict" $false "không thấy file ảnh $Image"
} else {
    $want = if ($Expect) { $Expect } else { [IO.Path]::GetFileNameWithoutExtension($Image).ToLower() }
    try {
        $r = Invoke-WebRequest -Uri "$AiUrl/predict" -Method Post -InFile $Image -ContentType "image/jpeg" -UseBasicParsing -TimeoutSec 30
        $top = ($r.Content | ConvertFrom-Json).predictions | Select-Object -First 1
        $got = "$($top.label) $([math]::Round([double]$top.confidence * 100))%"
        if ($top.label -eq $want) { Row "AI /predict" $true "đoán $got (đúng $want)" }
        elseif ($Expect) { Row "AI /predict" $false "đoán $got, mong đợi $want" }
        else { Row "AI /predict" $null "đoán $got, khác tên file '$want' (nếu '$want' là mã món thì AI đoán sai; thêm -Expect <mã món> để báo đỏ)" }
    } catch {
        Row "AI /predict" $false "gửi ảnh lỗi: $($_.Exception.Message)"
    }
}

Write-Host ""
Write-Host "=== Kiểm demo PBL4 ===" -ForegroundColor Cyan
foreach ($r in $Rows) {
    $mark, $color = if ($r.Ok -eq $true) { "[OK]", "Green" } elseif ($r.Ok -eq $false) { "[X] ", "Red" } else { "[!] ", "Yellow" }
    Write-Host ("  {0} {1,-20} {2}" -f $mark, $r.Part, $r.Note) -ForegroundColor $color
}
$bad = @($Rows | Where-Object { $_.Ok -eq $false }).Count
Write-Host ""
if ($bad -gt 0) { Write-Host "Còn $bad dòng đỏ." -ForegroundColor Red; exit 1 }
Write-Host "Không có dòng đỏ." -ForegroundColor Green
exit 0
