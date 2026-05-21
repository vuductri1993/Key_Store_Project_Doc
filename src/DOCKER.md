# Docker — Images vs Containers

## Vì sao tab Containers trống nhưng Images có redis?

| Tab | Ý nghĩa |
|-----|---------|
| **Images** | Bản tải sẵn (template). Có image **chưa** có container chạy. |
| **Containers** | Instance đã tạo từ compose. Chỉ xuất hiện sau `docker compose up -d`. |

Bấm **Run** trên image → tạo container tên random, **không** nằm trong stack `demo-kv`.

---

## Cấu trúc mong muốn (sau khi chạy đúng)

```
Containers (Docker Desktop)
└── demo-kv                    ← tên stack (từ docker-compose.yml)
    ├── redis                  ← service redis
    └── redis-commander        ← service redis-commander
```

(App `demo-kv` chỉ khi bật profile `with-app`.)

---

## Lệnh bắt buộc (tạo container từ file compose)

Thư mục gốc project:

```powershell
cd D:\ProjectIndividual\KEY_VALUE_STORE_PROJECT

docker compose up -d
```

Hoặc:

```powershell
.\scripts\docker-up.ps1
```

Sau đó mở **Docker Desktop → Containers** (không phải tab Images). Bạn sẽ thấy stack **demo-kv** với 2 service.

---

## Start / Stop container đã tạo (không tạo mới)

```powershell
docker compose start
docker compose stop
docker compose ps
```

---

## Chạy thêm Spring Boot trong Docker (tùy chọn)

```powershell
docker compose --profile with-app up -d
```

Khi đó stack có thêm container `demo-kv` (port 8080).

---

## Debug local: chỉ Redis Docker, app chạy IDE

```powershell
docker compose up -d redis redis-commander
.\mvnw spring-boot:run
```

---

## Dọn container cũ (tên random từ Run image)

```powershell
docker container prune
```

Rồi chạy lại `docker compose up -d`.

---

## Kiểm tra

```powershell
docker compose ps
docker exec -it redis redis-cli ping
```

- Redis: `localhost:6379`
- UI: http://localhost:8089
