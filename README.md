# Demo KV — Payment Idempotency (Java 21 + Spring Boot 4)

Demo **thanh toán idempotent** theo [PAYMENT_IDEMPOTENCY.md](PAYMENT_IDEMPOTENCY.md): Redis lưu trạng thái `PENDING` → `SUCCESS` / `FAILED`, PSP mock, không gọi cổng hai lần khi retry.

## Stack

| Thành phần | Phiên bản |
|------------|-----------|
| Java | 21 |
| Spring Boot | 4.0.6 |
| Redis | 7 |

## Cấu trúc package

```
vn.trivd.demo_kv/
├── component/      PaymentResponseFactory
├── config/         Redis, PaymentProperties
├── constants/
├── controller/     PaymentController
├── documents/data/ PaymentRecord, PaymentResponse
├── enums/
├── exceptions/
├── filter/
├── repository/ + impl/   Redis SET NX
├── request/
├── services/ + impl/       PaymentService, MockPspService
└── utils/
```

## Chạy Docker (`docker-compose.yml` ở thư mục gốc)

**2 container infra mặc định** (`redis`, `redis-commander`) — stack **demo-kv** trên Docker Desktop. App Docker tùy chọn (`--profile with-app`).  
Chi tiết: **[src/DOCKER.md](src/DOCKER.md)**

```powershell
# Lần đầu — tạo container redis + redis-commander (một lần)
docker compose up -d
# hoặc: .\scripts\docker-up.ps1

# Các lần sau — chỉ start container đã có (không tạo mới)
docker compose start

# Dừng
docker compose stop
```

- API: http://localhost:8080  
- Redis UI: http://localhost:8089  
- **Không** Run image trên Docker Desktop (sẽ sinh container tên random).

## Chạy local (debug Java trên máy)

### 1. Chỉ Redis + UI

```powershell
docker compose up -d redis redis-commander
```

### 2. Ứng dụng

```powershell
.\mvnw spring-boot:run
```

Test **PENDING + double tap** (delay PSP 3s):

```powershell
$env:PSP_MOCK_DELAY_MS="3000"
.\mvnw spring-boot:run
```

### 3. API

**Thanh toán (lần 1):**

```powershell
curl -X POST http://localhost:8080/api/v1/payments `
  -H "Content-Type: application/json" `
  -H "Idempotency-Key: demo-key-001" `
  -d '{\"merchant_id\":\"m_001\",\"amount\":150000,\"currency\":\"VND\",\"order_id\":\"ord_999\"}'
```

**Double tap (lần 2 — cùng key):** → `PAYMENT_ALREADY_PROCESSED` / *Giao dịch đã được xử lý.*

**Thất bại PSP mock:** `order_id` = `ord_fail` (hoặc cấu hình `payment.psp.mock-fail-order-ids`).

**GET payment theo `payment_id`** (lấy từ response POST, field `payment_id`):

```powershell
# Thay pay_xxxxxxxx bằng payment_id thật sau POST
curl.exe -s -X GET "http://localhost:8080/api/v1/payments/pay_xxxxxxxx"
```

Ví dụ đầy đủ (POST rồi GET — PowerShell):

```powershell
# 1) POST — lưu payment_id từ JSON trả về
curl.exe -s -X POST "http://localhost:8080/api/v1/payments" `
  -H "Content-Type: application/json" `
  -H "Idempotency-Key: demo-key-001" `
  -d "{\"merchant_id\":\"m_001\",\"amount\":150000,\"currency\":\"VND\",\"order_id\":\"ord_999\"}"

# 2) GET — dùng payment_id vừa nhận
curl.exe -s -X GET "http://localhost:8080/api/v1/payments/pay_xxxxxxxx"
```

Script tự động POST + GET:

```powershell
.\scripts\curl-payment.ps1
.\scripts\curl-payment.ps1 -PaymentId pay_abc123
```

**Response GET mẫu** (đã xử lý xong):

```json
{
  "code": "PAYMENT_ALREADY_PROCESSED",
  "message": "Giao dịch đã được xử lý.",
  "payment_id": "pay_...",
  "status": "SUCCESS",
  "original_result": "SUCCESS"
}
```

Đang `PENDING`: `code` = `PAYMENT_PROCESSING`. Không tồn tại: HTTP `404`, `PAYMENT_NOT_FOUND`.

**Xem Redis:**

```powershell
docker exec -it redis redis-cli KEYS "idem:*"
```

## Cấu hình

`src/main/resources/application.yml`:

| Property | Mặc định |
|----------|----------|
| `payment.idempotency.ttl-seconds` | 86400 |
| `payment.psp.mock-delay-ms` | 0 |
| `payment.psp.mock-fail-order-ids` | `ord_fail` |

## Build

```powershell
.\mvnw clean package -DskipTests
```

## IDE: import thư viện (Spring, Redis, Jakarta…)

**Maven build OK** (`.\mvnw compile`) nhưng IDE báo đỏ import → IDE chưa load classpath Maven.

### IntelliJ IDEA

1. Mở project tại thư mục có **`pom.xml`** (không mở subfolder `src/main/minikv-lab`).
2. Cửa sổ **Maven** → icon **Reload All Maven Projects**.
3. **File → Project Structure → Project SDK** = **Java 21**.
4. Bỏ tick profile **`native`** / **`nativeTest`** trong Maven (không cần cho lab).
5. Nếu vẫn lỗi: **File → Invalidate Caches → Restart**.

### Cursor / VS Code

1. Cài extension **Extension Pack for Java**.
2. `Ctrl+Shift+P` → **Java: Clean Java Language Server Workspace** → Restart.
3. `Ctrl+Shift+P` → **Java: Force Java Compilation** → Full.
4. Đợi status bar hiện “Building workspace” xong.

Project đã tắt import Gradle (`.vscode/settings.json`) — chỉ dùng **Maven** + `pom.xml`.
