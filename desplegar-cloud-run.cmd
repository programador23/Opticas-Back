@echo off
REM =====================================================================
REM Despliega la API en Cloud Run.
REM
REM Uso (desde cualquier carpeta):
REM   desplegar-cloud-run.cmd
REM
REM Antes de ejecutar, definir las variables de entorno (o editar abajo):
REM   DB_PASSWORD  -> password real del usuario "opticas" en Cloud SQL
REM   JWT_SECRET   -> clave de al menos 32 bytes
REM
REM El script se ubica siempre en la carpeta del proyecto, para que
REM "--source ." apunte al backend y no a la carpeta personal.
REM =====================================================================

setlocal

cd /d "%~dp0"

set PROYECTO=enfoca-optica
set REGION=southamerica-west1
set SERVICIO=opticas-back
set INSTANCIA=%PROYECTO%:%REGION%:enfoca-optica-web-instance

if "%DB_PASSWORD%"=="" (
  echo ERROR: falta definir DB_PASSWORD.
  echo   set DB_PASSWORD=tu_password
  exit /b 1
)

if "%JWT_SECRET%"=="" (
  echo ERROR: falta definir JWT_SECRET ^(minimo 32 bytes^).
  echo   set JWT_SECRET=una-clave-larga-y-aleatoria-de-32-bytes-o-mas
  exit /b 1
)

REM El & de la URL rompe el parseo de cmd: se escapa con ^&.
set DB_URL=jdbc:postgresql:///enfoca-db?cloudSqlInstance=%INSTANCIA%^&socketFactory=com.google.cloud.sql.postgres.SocketFactory^&socketFactoryArg=%INSTANCIA%^&connectRetries=3

echo.
echo Desplegando %SERVICIO% en %PROYECTO% / %REGION% ...
echo Origen: %CD%
echo.

REM El delimitador ^@^ evita que las comas de CORS_ORIGINS se interpreten
REM como separador de variables.
call gcloud run deploy %SERVICIO% ^
  --source . ^
  --project %PROYECTO% ^
  --region %REGION% ^
  --platform managed ^
  --allow-unauthenticated ^
  --add-cloudsql-instances %INSTANCIA% ^
  --set-env-vars "^@^DB_URL=%DB_URL%@DB_USER=opticas@DB_PASSWORD=%DB_PASSWORD%@JWT_SECRET=%JWT_SECRET%@CORS_ORIGINS=https://%PROYECTO%.web.app,http://localhost:5173" ^
  --memory 1Gi ^
  --cpu 1 ^
  --timeout 300 ^
  --port 8080

if errorlevel 1 (
  echo.
  echo El despliegue fallo. Revise los logs con:
  echo   gcloud run services logs read %SERVICIO% --project %PROYECTO% --region %REGION% --limit 50
  exit /b 1
)

echo.
echo Despliegue completado. Verificando salud del servicio...
timeout /t 10 /nobreak >nul
curl -s -o nul -w "health: %%{http_code}\n" https://%SERVICIO%-%PROYECTO%.%REGION%.run.app/actuator/health

endlocal
