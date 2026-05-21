# Demo API — POST tạo payment rồi GET theo payment_id
# Chạy: .\scripts\curl-payment.ps1
#       .\scripts\curl-payment.ps1 -PaymentId pay_abc123

param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$IdempotencyKey = "demo-key-001",
    [string]$PaymentId = ""
)

$headers = @{
    "Content-Type"     = "application/json"
    "Idempotency-Key"  = $IdempotencyKey
}

$body = @{
    merchant_id = "m_001"
    amount      = 150000
    currency    = "VND"
    order_id    = "ord_999"
} | ConvertTo-Json

if (-not $PaymentId) {
    Write-Host "=== POST /api/v1/payments ===" -ForegroundColor Cyan
    $postResponse = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/payments" -Headers $headers -Body $body
    $postResponse | ConvertTo-Json -Depth 5
    $PaymentId = $postResponse.payment_id
    if (-not $PaymentId) {
        Write-Host "No payment_id in response. Stop." -ForegroundColor Red
        exit 1
    }
    Write-Host ""
}

Write-Host "=== GET /api/v1/payments/$PaymentId ===" -ForegroundColor Cyan
try {
    $getResponse = Invoke-RestMethod -Method Get -Uri "$BaseUrl/api/v1/payments/$PaymentId"
    $getResponse | ConvertTo-Json -Depth 5
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    $reader = [System.IO.StreamReader]::new($_.Exception.Response.GetResponseStream())
    $errorBody = $reader.ReadToEnd()
    Write-Host "HTTP $statusCode" -ForegroundColor Yellow
    Write-Host $errorBody
}
