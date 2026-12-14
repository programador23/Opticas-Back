@echo off
REM =====================================================================
REM Despliega la API en Cloud Run.
REM
REM Uso (desde cualquier carpeta):
REM   desplegar-cloud-run.cmd
REM
REM Antes de ejecutar, definir las variables de entorno (o editar abajo):
REM   DB_PASSWORD       -> password real del usuario "opticas" en Cloud SQL
REM   JWT_SECRET        -> clave de al menos 64 caracteres (HS512)
REM   MP_ACCESS_TOKEN   -> access token de Mercado Pago (sin el: modo simulado)
REM   MP_WEBHOOK_SECRET -> secreto del panel de webhooks (sin el: webhook 403)
REM   MP_URL_BACKEND    -> URL de Cloud Run; sin ella no hay webhook
REM   GOOGLE_CLIENT_ID  -> Client ID de OAuth 2.0; sin el no hay login con Google
REM   SIMPLEAPI_KEY     -> API key de SimpleAPI-DTE (sin ella no hay boletas)
REM   SIMPLEAPI_AMBIENTE -> CERTIFICACION (default) o PRODUCCION
REM   CERT_ENCRYPTION_KEY -> base64 de 32 bytes; cifra el certificado del SII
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
REM MP_USAR_SANDBOX debe quedar en false con credenciales y vendedor reales.
REM CORS_ORIGINS incluye el dominio propio y el de Firebase Hosting: el
REM navegador envia el origen que ve el usuario, no el que resuelve el DNS.
call gcloud run deploy %SERVICIO% ^
  --source . ^
  --project %PROYECTO% ^
  --region %REGION% ^
  --platform managed ^
  --allow-unauthenticated ^
  --add-cloudsql-instances %INSTANCIA% ^
  --set-env-vars "^@^DB_URL=%DB_URL%@DB_USER=opticas@DB_PASSWORD=%DB_PASSWORD%@JWT_SECRET=%JWT_SECRET%@CORS_ORIGINS=https://enfocaoptica.cl,https://www.enfocaoptica.cl,https://%PROYECTO%.web.app,http://localhost:5173@MP_ACCESS_TOKEN=%MP_ACCESS_TOKEN%@MP_WEBHOOK_SECRET=%MP_WEBHOOK_SECRET%@MP_URL_FRONTEND=https://enfocaoptica.cl@MP_URL_BACKEND=%MP_URL_BACKEND%@MP_USAR_SANDBOX=false@GOOGLE_CLIENT_ID=%GOOGLE_CLIENT_ID%@SIMPLEAPI_KEY=%SIMPLEAPI_KEY%@SIMPLEAPI_AMBIENTE=%SIMPLEAPI_AMBIENTE%@SIMPLEAPI_URL_VENTAS=https://api.simpleapi.cl@SIMPLEAPI_URL_SERVICIOS=https://servicios.simpleapi.cl@CERT_ENCRYPTION_KEY=%CERT_ENCRYPTION_KEY%@FLYWAY_BASELINE_ON_MIGRATE=false@SERVER_ERROR_INCLUDE_MESSAGE=never" ^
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
