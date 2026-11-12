@echo off
rem One-click launcher: double-click this file (or run start.cmd) from the repository root.
rem It starts Neo4j, imports the Gdansk graph on the first run, starts the API and the frontend, and opens the browser.
rem Needs: Docker Desktop running, JDK 21+ with Maven on PATH, Node.js. For the first import a Geofabrik .osm.pbf must be in data\.
setlocal EnableExtensions
cd /d "%~dp0"

echo [1/5] Starting Neo4j (docker compose)...
docker compose up -d --wait
if errorlevel 1 (
  echo ERROR: Neo4j did not start. Is Docker Desktop running?
  pause
  exit /b 1
)

echo [2/5] Checking whether the graph is already in Neo4j...
set JUNCTIONS=0
for /f "usebackq delims=" %%N in (`docker exec osm-routing-neo4j cypher-shell -u neo4j -p routing-dev-password --format plain "MATCH (j:Junction) RETURN count(j)" 2^>nul`) do set JUNCTIONS=%%N
if "%JUNCTIONS%"=="count(j)" set JUNCTIONS=0
for /f "tokens=1" %%N in ("%JUNCTIONS%") do set JUNCTIONS=%%N

if "%JUNCTIONS%"=="0" goto :import
echo       Graph present (%JUNCTIONS% junctions), skipping import.
goto :serve

:import
set PBF=
for /f "delims=" %%F in ('dir /b /o-n "data\*.osm.pbf" 2^>nul') do if not defined PBF set PBF=data\%%F
if not defined PBF (
  echo ERROR: the graph is empty and no .osm.pbf was found in data\.
  echo        Download an extract from https://download.geofabrik.de/europe/poland/pomorskie.html into data\ and run this again.
  pause
  exit /b 1
)
echo [3/5] Importing %PBF% (Gdansk bounding box)... this takes a few minutes.
call mvn -f backend -q spring-boot:run "-Dspring-boot.run.arguments=--import.file=%~dp0%PBF%--import.bbox=54.27,18.40,54.45,18.95 --spring.main.web-application-type=none"
if errorlevel 1 (
  echo ERROR: the import failed.
  pause
  exit /b 1
)

:serve
for %%P in (8080 4200) do (
  netstat -ano | findstr /R /C:":%%P .*LISTENING" >nul
  if not errorlevel 1 (
    echo ERROR: port %%P is already in use by another program. Stop it and run this again.
    pause
    exit /b 1
  )
)
echo [4/5] Starting the API (loads the graph into memory, about half a minute)...
start "Kartografia API" cmd /k "cd /d %~dp0 && mvn -f backend spring-boot:run"

if not exist "frontend\node_modules" (
  echo       Installing frontend dependencies...
  call npm --prefix frontend ci
)
echo [5/5] Starting the frontend...
start "Kartografia frontend" cmd /k "cd /d %~dp0 && npm --prefix frontend start"

echo Waiting for the frontend on http://localhost:4200 ...
:wait
timeout /t 3 /nobreak >nul
powershell -NoProfile -Command "try { (Invoke-WebRequest -UseBasicParsing http://localhost:4200 -TimeoutSec 2).StatusCode } catch { exit 1 }" >nul 2>&1
if errorlevel 1 goto :wait

echo Waiting for the API to load the graph (http://localhost:8080/api/meta) ...
:waitapi
timeout /t 3 /nobreak >nul
powershell -NoProfile -Command "try { (Invoke-WebRequest -UseBasicParsing http://localhost:8080/api/meta -TimeoutSec 2).StatusCode } catch { exit 1 }" >nul 2>&1
if errorlevel 1 goto :waitapi
start "" http://localhost:4200

echo.
echo Running. The map is ready.
echo To stop: close the "Kartografia API" and "Kartografia frontend" windows, then run: docker compose stop
pause
