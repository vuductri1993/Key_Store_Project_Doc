# Lab: Hệ lưu trữ đơn hàng phân tán (Order Store)

Thiết kế lại MiniKV theo bài toán **thực tế**: nền tảng lưu và truy vấn **đơn hàng** (Order) cho sàn TMĐT / OMS, vẫn học đủ Chương 6 (hash, replication, quorum, coordinator).

| Project | Vai trò trong bài toán |
|---------|------------------------|
| [kv-common](kv-common/README.md) | Model đơn hàng, `HashRing`, quy ước key `order:{orderId}` |
| [kv-storage](kv-storage/README.md) | Kho lưu bản ghi đơn (Redis) — API internal |
| [kv-gateway](kv-gateway/README.md) | API OMS cho app/CSKH — tạo đơn, tra cứu, đổi trạng thái |

---

## Phạm vi demo lab (chỉ 3 luồng — bắt buộc)

**Đủ để nộp/báo cáo lab:** chỉ implement và demo **3 luồng** sau. Không cần API hay nghiệp vụ khác.

| # | Luồng | API public (gateway) | Storage (internal) | Common |
|---|--------|----------------------|--------------------|--------|
| **1** | Tạo đơn | `POST /api/v1/orders` — sinh `orderId`, hash, ghi **W** node | `PUT /internal/orders/{id}` → Redis | Model + `HashRing` |
| **2** | Thanh toán | `PATCH .../status` → `PAID`, `expectedVersion`, đọc **R** rồi ghi **W=2** | `PUT` (nhận JSON, không parse PAID) | `UpdateOrderStatusRequest` |
| **3** | Tra cứu | `GET /api/v1/orders/{id}` — locate, đọc **R** node, `version` cao nhất | `GET /internal/orders/{id}` | `OrderResponse` |

**Không bắt buộc cho demo:** `SHIPPED`, `DELIVERED`, `CANCELLED`, tra cứu `customerId`, idempotency, commit log (mục 8).

**Script demo tối thiểu (Postman/curl):**

```http
POST   /api/v1/orders                          → lưu orderId
GET    /api/v1/orders/{orderId}                → status CREATED
PATCH  /api/v1/orders/{orderId}/status       → PAID
GET    /api/v1/orders/{orderId}                → status PAID
```

---

## 1. Bối cảnh nghiệp vụ

Công ty bán hàng online cần service **Order Store**:

- Lưu **hàng triệu đơn**, truy vấn theo `orderId` (tra cứu vận đơn, CSKH).
- **Scale ngang**: thêm máy khi tăng đơn Tết.
- **Chịu lỗi**: 1 server hỏng vẫn đọc/ghi được (replication).
- **Cập nhật trạng thái** (đã thanh toán, đang giao…) cần **nhất quán** hơn đọc thống kê đơn giản.

**Không làm trong lab (giới hạn có chủ đích):**

- SQL, join, báo cáo phức tạp.
- Tích hợp cổng thanh toán / kho thật.
- Tìm đơn theo `customerId` (phase mở rộng — mục 8).

**Làm trong lab (đủ 3 luồng demo):**

- Mỗi đơn = JSON dưới key `order:{orderId}`.
- **Consistent hashing** theo `orderId` (POST + GET + PATCH cùng key).
- **N=3, W/R** trên gateway cho POST, GET, PATCH PAID.

---

## 2. Ánh xạ “Key-Value Store” → “Order Store”

| Khái niệm KV (sách) | Trong lab đơn hàng |
|---------------------|-------------------|
| Key | `order:{orderId}` — ví dụ `order:ORD-2025-00042` |
| Value | JSON `OrderRecord` (khách, dòng hàng, tổng tiền, status, version, …) |
| `put` | Tạo đơn / cập nhật toàn bộ record (hoặc merge status) |
| `get` | Tra cứu đơn theo `orderId` |
| Partition | Hash **`orderId`** (không hash customerId) |
| Replication | Cùng key `order:ORD-…` trên 3 storage node |
| Coordinator | Gateway — API REST cho OMS / app |

---

## 3. Mô hình dữ liệu (`kv-common`)

### 3.1. `OrderRecord` (value lưu Redis)

```json
{
  "orderId": "ORD-2025-00042",
  "customerId": "CUS-1001",
  "items": [
    { "sku": "SKU-A1", "name": "Áo thun", "qty": 2, "unitPrice": 150000 }
  ],
  "totalAmount": 300000,
  "currency": "VND",
  "status": "CREATED",
  "version": 1,
  "createdAt": "2025-05-19T10:00:00Z",
  "updatedAt": "2025-05-19T10:00:00Z"
}
```

### 3.2. Trạng thái đơn (`OrderStatus`)

**Demo lab — chỉ cần 2 giá trị:**

| Status | Dùng trong luồng |
|--------|------------------|
| `CREATED` | Sau **POST** (5.1) |
| `PAID` | Sau **PATCH** (5.2) |

*(Tùy chọn sau: `SHIPPED`, `DELIVERED`, `CANCELLED` — không cần cho demo 3 luồng.)*

### 3.3. Quy ước key

```java
// kv-common — OrderKeys.java
public static String storageKey(String orderId) {
    return "order:" + orderId;
}
```

`HashRing.locate(storageKey(orderId), N)` — mọi thao tác đơn đều hash theo **orderId**.

### 3.4. Class gợi ý trong `kv-common`

| Package | Class |
|---------|--------|
| `common.model` | `OrderRecord`, `OrderLineItem`, `OrderStatus` (enum) |
| `common.model` | `CreateOrderRequest`, `UpdateOrderStatusRequest` |
| `common.model` | `OrderResponse`, `WriteOrderResponse` (replicasAcked, …) |
| `common.hash` | `HashRing`, `NodeRef` |
| `common.constants` | `OrderKeys` |

---

## 4. API

### 4.1. Public — `kv-gateway` (3 endpoint demo)

| Method | Path | Luồng §5 |
|--------|------|----------|
| `POST` | `/api/v1/orders` | **5.1** Tạo đơn |
| `GET` | `/api/v1/orders/{orderId}` | **5.3** Tra cứu |
| `PATCH` | `/api/v1/orders/{orderId}/status` | **5.2** → `PAID` |

**Tạo đơn — request:**

```http
POST /api/v1/orders
Content-Type: application/json

{
  "customerId": "CUS-1001",
  "items": [
    { "sku": "SKU-A1", "name": "Áo thun", "qty": 2, "unitPrice": 150000 }
  ]
}
```

**Response (gateway sinh `orderId`, quorum ghi):**

```json
{
  "success": true,
  "orderId": "ORD-2025-00042",
  "storageKey": "order:ORD-2025-00042",
  "replicasAcked": 2,
  "replicaNodes": ["node-2", "node-3", "node-1"]
}
```

**Tra cứu:**

```http
GET /api/v1/orders/ORD-2025-00042
```

**Cập nhật trạng thái (sau thanh toán):**

```http
PATCH /api/v1/orders/ORD-2025-00042/status
Content-Type: application/json

{ "status": "PAID", "expectedVersion": 1 }
```

Gateway: đọc record → kiểm tra version → ghi lại với `version+1` → quorum **W=2**.

### 4.2. Internal — `kv-storage` (chỉ gateway)

| Method | Path | Body |
|--------|------|------|
| `PUT` | `/internal/orders/{orderId}` | Toàn bộ `OrderRecord` JSON |
| `GET` | `/internal/orders/{orderId}` | — |
| `GET` | `/internal/health` | node-id, Redis OK |

Redis key thực tế: `order:{orderId}` (gateway có thể gửi nguyên key hoặc chỉ `orderId` — thống nhất một cách trong code).

---

## 5. Luồng nghiệp vụ

> **Phạm vi triển khai (đọc trước khi code)**  
> Các luồng dưới đây là **đặc tả cần implement** — **chưa có sẵn** trong repo (hiện chỉ có `pom.xml`, Docker, README).  
> Bạn **tự code** theo phase mục 7; **không** có project thứ tư — logic nằm trong 3 project sau:

| Luồng §5 | kv-common | kv-storage | kv-gateway |
|----------|-----------|------------|------------|
| **5.1** Tạo đơn (POST) | `OrderRecord`, `OrderKeys`, `HashRing` | `PUT /internal/orders/{id}` → Redis | `POST /orders`, sinh `orderId`, ghi song song W |
| **5.2** PATCH → PAID | `UpdateOrderStatusRequest`, version | `PUT` (gateway gửi record mới) | Đọc R → check version → PUT W=2 |
| **5.3** GET tra cứu | `OrderResponse` | `GET /internal/orders/{id}` | `GET /orders/{id}`, locate, đọc R node, merge version |

**OMS App** trong sơ đồ = Postman/curl — **không** là project trong lab.

### 5.1. Tạo đơn (POST)

```mermaid
sequenceDiagram
    participant App as OMS App
    participant GW as kv-gateway
    participant S1 as storage node
    participant S2 as storage node
    participant S3 as storage node

    App->>GW: POST /orders
    GW->>GW: orderId = ORD-...
    GW->>GW: key = order:orderId, locate N=3
    par Ghi song song W=2
        GW->>S1: PUT internal/orders/{id}
        GW->>S2: PUT internal/orders/{id}
        GW->>S3: PUT internal/orders/{id}
    end
    GW->>App: success, replicasAcked
```

### 5.2. Xác nhận thanh toán (PATCH status → PAID)

- **W=2, R=2** — tránh đọc “chưa PAID” sau khi cổng thanh toán đã báo thành công.
- Optimistic lock: `expectedVersion` — nếu lệch → `409 Conflict`.

### 5.3. CSKH tra cứu (GET)

- Gateway: `locate(orderId, N)` → GET song song **R** node → chọn bản `version` / `updatedAt` lớn nhất.

### 5.4. Luồng nào có ở phase nào?

| Luồng | P0 | P1 | P2 | P3 | P4 |
|-------|----|----|----|----|-----|
| 5.1 POST (internal only) | ✅ storage | ✅ + gateway 1 node | ✅ 3 node, chưa đủ W/R | ✅ quorum W | ✅ Docker |
| 5.3 GET | ✅ internal | ✅ public | ✅ | ✅ R=2 | ✅ |
| 5.2 PATCH PAID | ❌ | ❌ (optional) | ❌ | ✅ W=2,R=2 + version | ✅ |

**Kết luận:** Cả **3 luồng mục 5** đều **nằm trong phạm vi lab** và **được tạo bằng code của bạn** trong `kv-common` + `kv-storage` + `kv-gateway` — hoàn thành đủ khi xong **P3/P4**, không tự sinh khi clone repo.

---

## 6. Cấu hình quorum (3 luồng demo)

| Luồng | W | R |
|-------|---|---|
| **5.1** POST tạo đơn | **2** | — |
| **5.3** GET tra cứu | — | **2** |
| **5.2** PATCH → PAID | **2** | **2** (đọc trước khi ghi) |

Config: `minikv.replication` trong `kv-gateway`.  
*(Tùy chọn báo cáo CAP: profile W=1,R=1 — không bắt buộc.)*

---

## 7. Phase lab (đủ 3 luồng demo)

| Phase | Bạn code gì | 3 luồng |
|-------|-------------|---------|
| **P0** | Storage: PUT/GET internal | Chuẩn bị cho 5.1, 5.3 (chưa public) |
| **P1** | Gateway proxy 1 node | **5.1** POST + **5.3** GET |
| **P2** | HashRing, 3 storage | **5.1** phân tán `orderId` |
| **P3** | N=3, W/R + version | Thêm **5.2** PATCH PAID |
| **P4** | `docker compose up` | E2E: POST → GET → PATCH → GET |

### Kịch bản demo báo cáo (chỉ 3 bước nghiệp vụ)

1. `POST /api/v1/orders` → nhận `orderId`.
2. `GET /api/v1/orders/{orderId}` → `CREATED`.
3. `PATCH .../status` `{ "status": "PAID", "expectedVersion": 1 }`.
4. `GET` lại → `PAID`.

*(Bonus không bắt buộc: 3 orderId khác nhau → log node; stop 1 storage → GET vẫn PAID.)*

---

## 8. Mở rộng (ngoài phạm vi demo 3 luồng)

| Yêu cầu | Gợi ý KV |
|---------|----------|
| Tra cứu theo `customerId` | Key phụ `customer:{id}:orders` → danh sách orderId (SET) — học secondary index |
| Idempotency tạo đơn | Key `idem:{uuid}` + TTL |
| Sinh `orderId` | Gateway: `ORD-{yyyy}-{seq}` hoặc UUID |

---

## 9. Kiến trúc triển khai (không đổi)

- 3× `kv-storage` + 1× `kv-gateway` + 3× Redis.
- `docker compose up` từ `minikv-lab/`.
- Build: `kv-common` → `install` → storage / gateway.

Chi tiết từng project: README trong từng thư mục.
