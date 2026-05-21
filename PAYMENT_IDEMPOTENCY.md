# Thanh toán Idempotent — Tài liệu thiết kế (Lab / Project)

Bài toán: **tránh trừ tiền / gọi cổng PSP hai lần** khi client retry, double tap, hoặc timeout.

---

## 1. Mục tiêu

| Mục tiêu | Mô tả |
|----------|--------|
| Idempotent | Cùng một lần “ý định thanh toán” chỉ **gọi PSP tối đa một lần** |
| Trạng thái rõ ràng | Lưu trên **Redis** (KV): `PENDING` → `SUCCESS` / `FAILED` |
| Response thống nhất | Body theo trạng thái; message tiếng Việt như mục 5 |

**Ngoài scope (phase sau):** hoàn tiền, webhook phức tạp, multi-PSP, ledger kế toán đầy đủ.

---

## 2. Thuật ngữ

### PSP (Payment Service Provider)

Bên cung cấp dịch vụ thanh toán thật (cổng thẻ, ví, ngân hàng qua API). Ví dụ: VNPay, MoMo, Stripe (trong lab dùng **PSP mock**).

```
Client  →  Payment API (hệ thống bạn)  →  PSP  →  ngân hàng / mạng thẻ
```

Payment API **không** tự trừ tiền; chỉ điều phối và lưu trạng thái.

### Idempotency-Key / payment_id

| Khái niệm | Ai tạo | Vai trò |
|-----------|--------|---------|
| `Idempotency-Key` | Client (UUID mỗi lần bấm Pay) | Nhận diện **cùng một lần thử** (retry, double tap) |
| `payment_id` | Server khi tạo record | Tra cứu, poll, log |

---

## 3. Luồng nghiệp vụ (tóm tắt)

### 3.1. Lần gọi đầu tiên (Pay)

1. Client gọi `POST /api/v1/payments` kèm `Idempotency-Key`.
2. Payment API tạo record **`PENDING`** trên Redis (ưu tiên `SET NX` — chỉ một request thắng khi concurrent).
3. Payment API **gọi PSP** (mock hoặc HTTP thật).
4. Nhận kết quả PSP → cập nhật Redis: **`SUCCESS`** hoặc **`FAILED`**.
5. Trả response cho client (thành công / thất bại — mục 5.3).

### 3.2. Lần gọi thứ hai trở đi (double tap / retry)

1. Client gửi **cùng** `Idempotency-Key` (hoặc tra theo `payment_id` đã biết).
2. Payment API **đọc Redis** — **không gọi PSP** lại.
3. Trả body theo trạng thái hiện tại (mục 5.2, 5.4).

```mermaid
sequenceDiagram
    participant C as Client
    participant API as Payment API
    participant R as Redis
    participant PSP as PSP (mock)

    C->>API: POST /payments<br/>Idempotency-Key: abc-123
    API->>R: SET idem:... NX → PENDING
    alt Key mới (NX OK)
        API->>PSP: charge
        PSP-->>API: SUCCESS / FAILED
        API->>R: UPDATE SUCCESS / FAILED
        API-->>C: PAYMENT_SUCCESS / PAYMENT_FAILED
    else Key đã tồn tại
        API->>R: GET idem:...
        alt status = PENDING
            API-->>C: PAYMENT_PROCESSING
        else status = SUCCESS hoặc FAILED
            API-->>C: PAYMENT_ALREADY_PROCESSED
        end
    end
```

---

## 4. State machine

```
                    ┌─────────────┐
                    │   PENDING   │  ← tạo record (SET NX)
                    └──────┬──────┘
                           │ gọi PSP (chỉ lần đầu)
              ┌────────────┴────────────┐
              ▼                         ▼
       ┌─────────────┐           ┌─────────────┐
       │   SUCCESS   │           │   FAILED    │
       └─────────────┘           └─────────────┘
              │                         │
              └──────── retry ──────────┘
                    → PAYMENT_ALREADY_PROCESSED
                    (không gọi PSP)
```

| Trạng thái | Ý nghĩa | Retry (cùng Idempotency-Key) |
|------------|---------|------------------------------|
| `PENDING` | Đang xử lý / chưa xong PSP | Message: **Giao dịch đang xử lý.** |
| `SUCCESS` | Đã thanh toán thành công | Message: **Giao dịch đã được xử lý.** |
| `FAILED` | Đã thanh toán thất bại | Message: **Giao dịch đã được xử lý.** |

---

## 5. API & Response body

### 5.1. Tạo / thực hiện thanh toán

```http
POST /api/v1/payments
Content-Type: application/json
Idempotency-Key: 7f3c2e1a-b2c3-4d5e-8f9a-0b1c2d3e4f5a

{
  "merchant_id": "m_001",
  "amount": 150000,
  "currency": "VND",
  "order_id": "ord_999"
}
```

**Request validation (gợi ý):**

- `Idempotency-Key`: bắt buộc, UUID hoặc chuỗi đủ dài, unique theo merchant trong TTL.
- Cùng key nhưng **khác** `amount` / `currency` / `order_id` → `422` conflict idempotency (tùy implement).

### 5.2. Retry — `PENDING`

**HTTP gợi ý:** `202 Accepted` hoặc `409 Conflict` (chọn một và giữ cố định trong project).

```json
{
  "code": "PAYMENT_PROCESSING",
  "message": "Giao dịch đang xử lý.",
  "payment_id": "pay_01H...",
  "status": "PENDING"
}
```

### 5.3. Lần đầu — vừa xử lý xong PSP

**Thành công — HTTP `200`:**

```json
{
  "code": "PAYMENT_SUCCESS",
  "message": "Thanh toán thành công.",
  "payment_id": "pay_01H...",
  "status": "SUCCESS",
  "psp_ref": "mock_psp_123",
  "amount": 150000,
  "currency": "VND"
}
```

**Thất bại — HTTP `402` hoặc `422` (chọn một trong lab):**

```json
{
  "code": "PAYMENT_FAILED",
  "message": "Thanh toán thất bại.",
  "payment_id": "pay_01H...",
  "status": "FAILED",
  "psp_ref": null,
  "amount": 150000,
  "currency": "VND"
}
```

### 5.4. Retry — đã `SUCCESS` hoặc `FAILED`

**HTTP gợi ý:** `200 OK` (phân biệt bằng `code` / `status` trong body).

Cùng message cho cả hai trạng thái đã xử lý xong:

```json
{
  "code": "PAYMENT_ALREADY_PROCESSED",
  "message": "Giao dịch đã được xử lý.",
  "payment_id": "pay_01H...",
  "status": "SUCCESS",
  "original_result": "SUCCESS"
}
```

```json
{
  "code": "PAYMENT_ALREADY_PROCESSED",
  "message": "Giao dịch đã được xử lý.",
  "payment_id": "pay_01H...",
  "status": "FAILED",
  "original_result": "FAILED"
}
```

### 5.5. Tra cứu theo payment_id (tùy chọn)

```http
GET /api/v1/payments/{payment_id}
```

Trả cùng cấu trúc body theo `status` hiện tại trên Redis (không gọi PSP).

---

## 6. Redis — mô hình dữ liệu

### 6.1. Key

```
idem:{merchant_id}:{idempotency_key}
```

Ví dụ: `idem:m_001:7f3c2e1a-b2c3-4d5e-8f9a-0b1c2d3e4f5a`

### 6.2. Value (JSON)

```json
{
  "payment_id": "pay_01H...",
  "status": "PENDING",
  "merchant_id": "m_001",
  "order_id": "ord_999",
  "amount": 150000,
  "currency": "VND",
  "request_hash": "sha256(...)",
  "psp_ref": null,
  "created_at": 1716000000,
  "updated_at": 1716000005
}
```

| Field | Ghi chú |
|-------|---------|
| `request_hash` | Hash body request; detect cùng key nhưng payload khác |
| `psp_ref` | Mã giao dịch PSP sau khi gọi thành công |
| `status` | `PENDING` \| `SUCCESS` \| `FAILED` |

### 6.3. TTL

- **24–72 giờ** (đủ window retry + demo).
- Hết TTL → key mới có thể tạo lại (cần chính sách merchant nếu production).

### 6.4. Thao tác gợi ý

| Bước | Lệnh / logic |
|------|----------------|
| Tạo PENDING | `SET idem:... <json> NX EX 86400` |
| NX fail | `GET idem:...` → branch theo `status` (mục 5.2 / 5.4) |
| Sau PSP | `GET` + chỉ `SET`/`HSET` nếu `status == PENDING` (Lua hoặc WATCH) |
| Không gọi PSP lại | Mọi retry khi `SUCCESS`/`FAILED` chỉ đọc Redis |

---

## 7. PSP mock (lab)

Interface gợi ý:

```
charge(payment_id, amount, currency) → SUCCESS | FAILED
```

- Có thể delay 1–3s để test `PENDING` + double tap.
- Log `psp_ref` giả: `mock_psp_{uuid}`.

---

## 8. Kiến trúc project gợi ý

### 8.1. Stack

| Thành phần | Gợi ý |
|------------|--------|
| Runtime | Java 21 + Spring Boot 3.x **hoặc** Node/Python (tối giản) |
| Store | **Redis 7** (một instance đủ cho lab basic) |
| Infra local | `docker compose` chỉ Redis (+ Redis Commander tùy chọn) |

### 8.2. Module / package

```
payment-idempotency/
├── PAYMENT_IDEMPOTENCY.md          # File này
├── docker-compose.yml              # redis:6379
├── src/
│   ├── api/PaymentController.java
│   ├── service/
│   │   ├── PaymentService.java     # orchestration
│   │   ├── IdempotencyStore.java   # Redis SET NX / GET
│   │   └── PspClient.java          # mock
│   └── model/PaymentRecord.java
└── README.md                       # lệnh chạy + curl mẫu
```

### 8.3. Luồng trong code (pseudo)

```
handlePayment(request, idempotencyKey):
  key = "idem:" + merchantId + ":" + idempotencyKey
  if SET NX key → PENDING:
      try:
        result = psp.charge(...)
        update Redis → SUCCESS | FAILED
        return firstTimeResponse(result)
      catch:
        update FAILED hoặc giữ PENDING + job recovery
  else:
      record = GET key
      if record.status == PENDING:
        return PAYMENT_PROCESSING
      else:
        return PAYMENT_ALREADY_PROCESSED(record)
```

---

## 9. Kịch bản test (checklist)

| # | Thao tác | Kỳ vọng |
|---|----------|---------|
| 1 | POST lần 1, PSP mock SUCCESS | `PAYMENT_SUCCESS`, Redis `SUCCESS` |
| 2 | POST lần 2 **cùng** Idempotency-Key | `PAYMENT_ALREADY_PROCESSED`, **không** gọi PSP |
| 3 | POST lần 1, PSP delay; POST lần 2 ngay | `PAYMENT_PROCESSING` |
| 4 | POST lần 1 FAILED; POST lần 2 | `PAYMENT_ALREADY_PROCESSED`, `original_result: FAILED` |
| 5 | Cùng key, khác `amount` | `422` idempotency conflict (nếu implement hash) |
| 6 | `redis-cli GET idem:...` | Một key, status đúng |

### curl mẫu

```bash
# Lần 1
curl -X POST http://localhost:8080/api/v1/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-001" \
  -d '{"merchant_id":"m_001","amount":150000,"currency":"VND","order_id":"ord_999"}'

# Lần 2 (double tap)
curl -X POST http://localhost:8080/api/v1/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-key-001" \
  -d '{"merchant_id":"m_001","amount":150000,"currency":"VND","order_id":"ord_999"}'
```

---

## 10. Lỗi thường gặp

| Triệu chứng | Nguyên nhân | Hướng xử lý |
|-------------|-------------|-------------|
| Double charge | Gọi PSP trước khi `SET NX` hoặc không check status | Luôn `SET NX` → PENDING trước PSP |
| PENDING mãi | Crash sau PSP, trước update Redis | Job reconcile hoặc timeout → FAILED |
| Retry trả khác lần 1 | Không lưu đủ field trên Redis | Lưu snapshot / `original_result` |
| Trùng key khác payload | Không có `request_hash` | So sánh hash → 422 |

---

## 11. Bảng response nhanh

| Tình huống | `code` | `message` |
|------------|--------|-----------|
| Lần đầu thành công | `PAYMENT_SUCCESS` | Thanh toán thành công. |
| Lần đầu thất bại | `PAYMENT_FAILED` | Thanh toán thất bại. |
| Retry, Redis `PENDING` | `PAYMENT_PROCESSING` | **Giao dịch đang xử lý.** |
| Retry, Redis `SUCCESS` / `FAILED` | `PAYMENT_ALREADY_PROCESSED` | **Giao dịch đã được xử lý.** |

---

## 12. Phase mở rộng (sau lab basic)

- Webhook PSP at-least-once (cùng logic: chỉ update từ `PENDING`).
- Outbox / event `PaymentCompleted`.
- Redis Cluster thay single node.
- Metric: số lần `PAYMENT_ALREADY_PROCESSED` (đo double tap).

---

*Tài liệu dùng để tạo project lab — chỉnh HTTP status / stack trong README project khi implement.*
