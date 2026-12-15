#!/bin/bash
# BookMate 한 번에 실행: 오라클 켜기 → DB 채우기 → 서버 실행
cd "$(dirname "$0")"
export PATH="$PATH:/usr/local/bin:/opt/homebrew/bin:/Applications/Docker.app/Contents/Resources/bin"
J21=$(/usr/libexec/java_home -v 21 2>/dev/null) && export JAVA_HOME="$J21" && export PATH="$J21/bin:$PATH"
echo "Java: $(java -version 2>&1 | head -1)"
pause(){ read -r -p "엔터를 누르면 창이 닫힙니다." _; }
C=bookmate-oracle

echo "[1/4] Docker 확인"
docker info >/dev/null 2>&1 || { open -a Docker; for i in $(seq 1 90); do docker info >/dev/null 2>&1 && break; sleep 2; done; }
docker info >/dev/null 2>&1 || { echo "Docker가 켜지지 않았습니다."; pause; exit 1; }

echo "[2/4] BookMate 전용 오라클($C) 준비"
docker stop team-oracle-db oracle-study >/dev/null 2>&1
START=$(date -u +%Y-%m-%dT%H:%M:%SZ)
if docker inspect $C >/dev/null 2>&1; then
  docker start $C >/dev/null
else
  APP_PW=$(grep -E '^DB_PASSWORD=' .env | head -1 | cut -d= -f2-)
  SYS_PW="Bm$(LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 12)1"
  echo "새 오라클 컨테이너를 만듭니다 (처음 한 번만, 1~3분)"
  docker run -d --name $C -p 1521:1521 \
    -e ORACLE_PASSWORD="$SYS_PW" -e APP_USER=bookmate -e APP_USER_PASSWORD="$APP_PW" \
    gvenzl/oracle-free:23-slim-faststart >/dev/null || { echo "컨테이너 생성 실패"; pause; exit 1; }
fi
READY=0
for i in $(seq 1 180); do
  if [ "$(docker inspect -f '{{.State.Running}}' $C)" != "true" ]; then
    echo "오라클이 꺼졌습니다. 마지막 로그:"; docker logs --tail 30 $C
    echo "--- 네트워크 정보 ---"; docker inspect -f '{{json .NetworkSettings.Networks}}' $C; docker version --format '{{.Server.Version}}'
    pause; exit 1
  fi
  docker exec $C healthcheck.sh >/dev/null 2>&1 && { READY=1; break; }
  sleep 2
done
[ $READY = 1 ] || { echo "오라클 준비가 늦어지고 있습니다."; docker logs --tail 30 $C; pause; exit 1; }
echo "오라클 준비 완료"

echo "[3/4] 기존 서버 종료 후 DB 채우기"
lsof -ti tcp:8080 | xargs kill 2>/dev/null; sleep 2
if command -v mvn >/dev/null 2>&1; then MVN=mvn; else chmod +x backend/mvnw; MVN=backend/mvnw; fi
$MVN -q -f backend/pom.xml clean compile exec:java -Dexec.mainClass=util.DBInit || { echo "DB 채우기에 실패했습니다."; pause; exit 1; }

echo "[4/4] 서버 실행 → http://localhost:8080"
$MVN -f backend/pom.xml compile exec:java
pause
