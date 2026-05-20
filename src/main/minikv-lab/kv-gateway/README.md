# kv-gateway — OMS API & coordinator đơn hàng

**Cửa vào** cho app đặt hàng / CSKH: tạo đơn, tra cứu, cập nhật trạng thái. Điều phối ghi/đọc **N=3** storage theo `orderId`, quorum **W/R**.

📘 **Kịch bản:** [LAB_SCENARIO_ORDER_STORE.md](../LAB_SCENARIO_ORDER_STORE.md)

**Demo lab — chỉ 3 API:** `POST /orders` · `GET /orders/{id}` · `PATCH /orders/{id}/status` (→ PAID).

| Java **21** · Spring Boot **3.5.14** |

**Phụ thuộc:** [kv-common](../kv-common/README.md) · **Gọi:** [kv-storage](../kv-storage/README.md) (×3).

---

## Vai trò trong bài toán

| Thành phần | Ví dụ thực tế |
|------------|----------------|
| **API public** | Mobile đặt hàng, CSKH tra `ORD-2025-00042` |
| **Sinh `orderId`** | `ORD-2025-00042` (UUID / sequence — gateway) |
| **Partition** | `HashRing` trên `order:ORD-2025-00042` |
| **Replication** | Cùng đơn trên 3 node |
| **Quorum** | PATCH `PAID` cần W=2,R=2 — tránh mất xác nhận thanh toán |
| **Version** | `expectedVersion` khi đổi status — tránh ghi đè |

Storage chỉ **cất/tỉa** JSON đơn; gateway giữ **luồng nghiệp vụ** phân tán.

---

## Kiến trúc

```
[App OMS / Postman]
        │  :8080
        ▼
   kv-gateway  ← POST/GET/PATCH orders, hash, W/R
        │
   ┌────┼────┐
   ▼    ▼    ▼
 storage ×3  → Redis (mỗi node 1 bản order:...)
```

---

## API Public

### Tạo đơn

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

```json
{
  "success": true,
  "orderId": "ORD-2025-00042",
  "storageKey": "order:ORD-2025-00042",
  "replicasAcked": 2,
  "replicaNodes": ["node-2", "node-3", "node-1"]
}
```

### Tra cứu

```http
GET /api/v1/orders/ORD-2025-00042
```

### Cập nhật trạng thái (sau thanh toán / giao hàng)

```http
PATCH /api/v1/orders/ORD-2025-00042/status
Content-Type: application/json

{ "status": "PAID", "expectedVersion": 1 }
```

---

## `CoordinatorService` (logic chính)

**POST (tạo đơn):**

1. Sinh `orderId`, build `OrderRecord` (`CREATED`, `version=1`).
2. `key = OrderKeys.storageKey(orderId)`, `nodes = hashRing.locate(key, N)`.
3. PUT song song internal → đủ **W** ack.

**GET:**

1. `locate` → GET **R** node → chọn bản `version` cao nhất.

**PATCH status:**

1. GET (quorum R) → kiểm tra `expectedVersion`.
2. Cập nhật `status`, `version++`, `updatedAt`.
3. PUT song song → **W=2** (khuyến nghị cho PAID/CANCELLED).

---

## Cấu hình (`application.yml`)

```yaml
server:
  port: 8080

minikv:
  hash:
    virtual-nodes-per-physical: 64
  replication:
    n: 3
    w: 2
    r: 2
  storage-nodes:
    - { id: node-1, url: http://localhost:8081 }
    - { id: node-2, url: http://localhost:8082 }
    - { id: node-3, url: http://localhost:8083 }
```

Profile `docker`: URL `http://storage-1:8080`, …

---

## Chạy & test

```powershell
# 1. kv-common install
# 2. 3 storage (node1..3)
cd kv-gateway
.\mvnw.cmd spring-boot:run
```

```powershell
curl -X POST http://localhost:8080/api/v1/orders `
  -H "Content-Type: application/json" `
  -d "{\"customerId\":\"CUS-1001\",\"items\":[{\"sku\":\"SKU-A1\",\"name\":\"Ao\",\"qty\":1,\"unitPrice\":100000}]}"

curl http://localhost:8080/api/v1/orders/ORD-2025-00042

curl -X PATCH http://localhost:8080/api/v1/orders/ORD-2025-00042/status `
  -H "Content-Type: application/json" `
  -d "{\"status\":\"PAID\",\"expectedVersion\":1}"
```

---

## Phase lab

| Phase | Mục tiêu đơn hàng |
|-------|-------------------|
| P1 | POST/GET qua gateway, 1 storage |
| P2 | 3 orderId khác → log node khác nhau |
| P3 | PATCH PAID + stop 1 storage → vẫn quorum |
| P4 | `docker compose up` |

**Demo CAP:** W=2,R=2 vs W=1,R=1 sau PATCH — xem [scenario doc](../LAB_SCENARIO_ORDER_STORE.md).

---

## Docker

```powershell
cd d:\Learning\Doc\minikv-lab
docker compose up -d --build
```

Chỉ **gateway** expose `8080` ra host.

---

## Liên kết

- [LAB_SCENARIO_ORDER_STORE.md](../LAB_SCENARIO_ORDER_STORE.md)
- [kv-storage](../kv-storage/README.md) · [kv-common](../kv-common/README.md)
