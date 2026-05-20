# kv-common — Model đơn hàng & HashRing

Thư viện dùng chung cho lab **Order Store** (lưu đơn hàng phân tán). **Chương 6** Alex Xu: consistent hashing + DTO nghiệp vụ.

📘 **Kịch bản đầy đủ:** [LAB_SCENARIO_ORDER_STORE.md](../LAB_SCENARIO_ORDER_STORE.md)

| Thành phần | Phiên bản |
|------------|-----------|
| Java | **21** |
| Maven | **3.9+** |

**Phụ thuộc:** không.  
**Dùng bởi:** [kv-storage](../kv-storage/README.md), [kv-gateway](../kv-gateway/README.md).

---

## Vai trò trong bài toán đơn hàng

| Thành phần | Trách nhiệm |
|------------|-------------|
| `OrderKeys.storageKey(orderId)` | Sinh key Redis: `order:ORD-2025-00042` |
| `HashRing` | Hash key → 3 storage node (partition theo **orderId**) |
| `OrderRecord`, `OrderStatus` | Document JSON lưu trên mỗi node |
| Request/Response DTO | Gateway ↔ Storage ↔ Client |

Gateway **không** tự định nghĩa lại key/hash — import JAR này.

---

## Cấu trúc thư mục

```
kv-common/
├── pom.xml
└── src/main/java/vn/nextpay/minikv/common/
    ├── constants/      # OrderKeys
    ├── enums/          # OrderStatus
    ├── model/          # OrderRecord, OrderLineItem, CreateOrderRequest, ...
    └── hash/           # HashRing, NodeRef
```

---

## Model chính

### `OrderStatus`

`CREATED` → `PAID` → `SHIPPED` → `DELIVERED` ; nhánh `CANCELLED`.

### `OrderRecord` (value)

`orderId`, `customerId`, `items[]`, `totalAmount`, `status`, `version`, `createdAt`, `updatedAt`.

### Key convention

```java
public final class OrderKeys {
    private OrderKeys() {}
    public static String storageKey(String orderId) {
        return "order:" + orderId;
    }
}
```

`HashRing.locate(OrderKeys.storageKey(orderId), replicaCount)`.

### DTO API (gợi ý)

| Class | Dùng ở |
|-------|--------|
| `CreateOrderRequest` | POST `/api/v1/orders` |
| `UpdateOrderStatusRequest` | PATCH `.../status` |
| `OrderResponse` | GET đơn |
| `WriteOrderResponse` | replicasAcked, replicaNodes |

---

## Build

```powershell
cd kv-common
.\mvnw.cmd clean install -DskipTests
```

---

## Checklist

### `HashRing`

- [ ] `addNode`, `locate(key, N)` — key = `order:{orderId}`
- [ ] Unit test: thêm node → chỉ một phần **orderId** đổi node

### Model

- [ ] `OrderRecord` + `OrderStatus`
- [ ] `OrderKeys.storageKey`
- [ ] DTO create / update status / write response

---

## Tài liệu

- [LAB_SCENARIO_ORDER_STORE.md](../LAB_SCENARIO_ORDER_STORE.md)
- Alex Xu — Chương 5, 6
