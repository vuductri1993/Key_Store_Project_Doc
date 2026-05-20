# kv-storage — Node lưu đơn hàng (Order persistence)

Mỗi instance là **một node** trong cluster: nhận lệnh internal từ gateway, lưu **bản ghi đơn** vào Redis dưới key `order:{orderId}`.

📘 **Kịch bản:** [LAB_SCENARIO_ORDER_STORE.md](../LAB_SCENARIO_ORDER_STORE.md)

**Demo lab — chỉ hỗ trợ gateway:** `PUT` + `GET /internal/orders/{orderId}` (+ health). Không API public.

| Thành phần | Phiên bản |
|------------|-----------|
| Java **21** · Spring Boot **3.5.14** · Redis **7** |

**Phụ thuộc:** [kv-common](../kv-common/README.md).  
**Gọi bởi:** [kv-gateway](../kv-gateway/README.md).

---

## Vai trò (bài toán thực tế)

| Việc | Không làm | Có làm |
|------|-----------|--------|
| Tiếp khách OMS | ❌ API public | ✅ API **internal** |
| Hash chọn node | ❌ | ✅ Gateway đã chọn node |
| Lưu đơn | | ✅ `SET order:{id}` = JSON `OrderRecord` |
| Logic nghiệp vụ phức tạp | ❌ thanh toán, kho | ✅ CRUD document đơn |

**Replication:** gateway ghi **cùng** `order:ORD-…` lên 3 storage — mỗi node một Redis.

```
kv-gateway ──PUT/GET internal/orders/{orderId}──► kv-storage (×3)
                                                      │
                                                   Redis
```

---

## Cấu trúc package

```
vn.nextpay.minikv.storage/
├── StorageApplication.java
├── controller/       # InternalOrderController
├── services/impl/    # OrderStorageServiceImpl
├── config/
└── ...
```

Đổi tên gợi ý: `InternalKvController` → `InternalOrderController`, `KvStorageService` → `OrderStorageService`.

---

## API Internal

```http
PUT /internal/orders/{orderId}
Content-Type: application/json

{ "orderId": "ORD-2025-00042", "customerId": "CUS-1001", "status": "CREATED", "version": 1, ... }
```

```http
GET /internal/orders/{orderId}
GET /internal/health
```

**Redis:** key = `OrderKeys.storageKey(orderId)` từ kv-common.

---

## Cấu hình & chạy local

Giữ nguyên 3 profile `node1` / `node2` / `node3` (port 8081–8083, Redis 6379–6381).

```powershell
cd ..\kv-common
.\mvnw.cmd clean install -DskipTests

cd ..\kv-storage
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=node1"
# node2, node3 — terminal khác
```

**Test trực tiếp (debug):**

```powershell
curl -X PUT http://localhost:8081/internal/orders/ORD-TEST-001 `
  -H "Content-Type: application/json" `
  -d "{\"orderId\":\"ORD-TEST-001\",\"customerId\":\"CUS-1\",\"status\":\"CREATED\",\"version\":1,\"totalAmount\":100000,\"items\":[]}"

curl http://localhost:8081/internal/orders/ORD-TEST-001
```

Client OMS dùng gateway `:8080` — xem [kv-gateway](../kv-gateway/README.md).

---

## Checklist

- [ ] `putOrder(OrderRecord)` → Redis SET `order:{id}`
- [ ] `getOrder(orderId)` → GET + deserialize JSON
- [ ] Health trả `node-id`
- [ ] (Bonus) commit log trước Redis

| Phase | Xong khi |
|-------|----------|
| P0 | PUT/GET internal một đơn trên 1 node |

---

## Docker

Build context = `minikv-lab/`. Xem gateway README — `docker compose up`.

---

## Liên kết

- [kv-common](../kv-common/README.md) — `OrderRecord`, `OrderKeys`
- [kv-gateway](../kv-gateway/README.md) — POST/PATCH/GET public
