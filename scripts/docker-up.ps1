# Tạo và start container redis + redis-commander (KHÔNG tạo container mới từ tab Images)
Set-Location $PSScriptRoot\..

Write-Host "Creating/starting containers: redis, redis-commander ..."
docker compose up -d redis redis-commander

Write-Host ""
Write-Host "Done. Check Docker Desktop -> Containers -> stack 'demo-kv':"
Write-Host "  - redis"
Write-Host "  - redis-commander"
Write-Host ""
Write-Host "Redis UI: http://localhost:8089"
docker compose ps
