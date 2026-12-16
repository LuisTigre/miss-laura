#!/bin/bash
# Miss Laura launcher (Linux / macOS): backend on 8081, frontend on 5175.
set -e
cd "$(dirname "$0")"

kill_port() {
  local pid
  pid=$(lsof -t -i:"$1" 2>/dev/null || true)
  if [ -n "$pid" ]; then kill -9 $pid; fi
}
kill_port 8081
kill_port 5175

echo "[1/2] Backend..."
(cd apps/backend && ./mvnw spring-boot:run > backend.log 2>&1) &
echo "[2/2] Frontend..."
(cd apps/frontend && npm run dev > frontend.log 2>&1) &

echo "Backend:  http://localhost:8081/swagger-ui.html"
echo "Frontend: http://localhost:5175"
wait
