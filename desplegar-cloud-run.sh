#!/usr/bin/env bash
# =====================================================================
# Despliega la API en Cloud Run desde Cloud Shell (Linux).
#
# Uso:
#   export DB_PASSWORD='password_real'
#   export JWT_SECRET="$(openssl rand -base64 48)"
#   export MP_ACCESS_TOKEN='APP_USR-...'      # opcional: sin el, modo simulado
#   export MP_WEBHOOK_SECRET='...'            # opcional: sin el, webhook 403
#   export MP_URL_FRONTEND='https://...'      # opcional: default = web.app
#   export MP_URL_BACKEND='https://...'       # URL de Cloud Run; sin ella no hay webhook
#   export MP_USAR_SANDBOX='false'            # true solo con vendedor de prueba
#   export SIMPLEAPI_KEY='...'                # opcional: sin ella no hay boletas
#   export SIMPLEAPI_AMBIENTE='PRODUCCION'    # CERTIFICACION (default) o PRODUCCION
#   export CERT_ENCRYPTION_KEY='...'          # base64 de 32 bytes; cifra certificados
#   ./desplegar-cloud-run.sh
#
# El script se ubica siempre en la carpeta del proyecto, para que
# "--source ." apunte al backend y no a la carpeta personal (~).
# =====================================================================
set -euo pipefail

cd "$(dirname "$0")"

PROYECTO=enfoca-optica
REGION=southamerica-west1
SERVICIO=opticas-back
INSTANCIA="${PROYECTO}:${REGION}:enfoca-optica-web-instance"
BASE_DATOS=enfoca-db

if [[ -z "${DB_PASSWORD:-}" ]]; then
  echo "ERROR: falta definir DB_PASSWORD."
  echo "  export DB_PASSWORD='tu_password'"
  exit 1
fi

if [[ -z "${JWT_SECRET:-}" ]]; then
  echo "ERROR: falta definir JWT_SECRET."
  echo "  export JWT_SECRET=\"\$(openssl rand -base64 48)\""
  exit 1
fi

if [[ "${#JWT_SECRET}" -lt 64 ]]; then
  echo "ERROR: JWT_SECRET debe tener al menos 64 caracteres (HS512)."
  echo "  export JWT_SECRET=\"\$(openssl rand -base64 48)\""
  exit 1
fi

# Cloud Run no permite convertir una variable de entorno que apunta a un
# secreto en un valor literal ("already been set with a different type").
# Si el servicio ya existia con las variables definidas de otra forma, hay
# que quitarlas antes de volver a crearlas.
limpiar_variables() {
  local vars="DB_URL,DB_USER,DB_PASSWORD,JWT_SECRET,CORS_ORIGINS,MP_ACCESS_TOKEN,MP_WEBHOOK_SECRET,MP_URL_FRONTEND,MP_URL_BACKEND,MP_USAR_SANDBOX,GOOGLE_CLIENT_ID,SIMPLEAPI_KEY,SIMPLEAPI_AMBIENTE,SIMPLEAPI_URL_VENTAS,SIMPLEAPI_URL_SERVICIOS,CERT_ENCRYPTION_KEY,FLYWAY_BASELINE_ON_MIGRATE,SERVER_ERROR_INCLUDE_MESSAGE"
  gcloud run services update "${SERVICIO}" \
    --project "${PROYECTO}" --region "${REGION}" \
    --remove-env-vars "${vars}" >/dev/null 2>&1 || true
  gcloud run services update "${SERVICIO}" \
    --project "${PROYECTO}" --region "${REGION}" \
    --remove-secrets "${vars}" >/dev/null 2>&1 || true
}

DB_URL="jdbc:postgresql:///${BASE_DATOS}?cloudSqlInstance=${INSTANCIA}&socketFactory=com.google.cloud.sql.postgres.SocketFactory&socketFactoryArg=${INSTANCIA}&connectRetries=3"

echo
echo "Desplegando ${SERVICIO} en ${PROYECTO} / ${REGION} ..."
echo "Origen: $(pwd)"
echo

limpiar_variables

# El delimitador ^@^ evita que las comas de CORS_ORIGINS se interpreten
# como separador de variables.
gcloud run deploy "${SERVICIO}" \
  --source . \
  --project "${PROYECTO}" \
  --region "${REGION}" \
  --platform managed \
  --allow-unauthenticated \
  --add-cloudsql-instances "${INSTANCIA}" \
  --set-env-vars "^@^DB_URL=${DB_URL}@DB_USER=opticas@DB_PASSWORD=${DB_PASSWORD}@JWT_SECRET=${JWT_SECRET}@CORS_ORIGINS=https://enfocaoptica.cl,https://www.enfocaoptica.cl,https://${PROYECTO}.web.app,http://localhost:5173@MP_ACCESS_TOKEN=${MP_ACCESS_TOKEN:-}@MP_WEBHOOK_SECRET=${MP_WEBHOOK_SECRET:-}@MP_URL_FRONTEND=${MP_URL_FRONTEND:-https://enfocaoptica.cl}@MP_URL_BACKEND=${MP_URL_BACKEND:-}@MP_USAR_SANDBOX=${MP_USAR_SANDBOX:-false}@GOOGLE_CLIENT_ID=${GOOGLE_CLIENT_ID:-}@SIMPLEAPI_KEY=${SIMPLEAPI_KEY:-}@SIMPLEAPI_AMBIENTE=${SIMPLEAPI_AMBIENTE:-CERTIFICACION}@SIMPLEAPI_URL_VENTAS=${SIMPLEAPI_URL_VENTAS:-https://api.simpleapi.cl}@SIMPLEAPI_URL_SERVICIOS=${SIMPLEAPI_URL_SERVICIOS:-https://servicios.simpleapi.cl}@CERT_ENCRYPTION_KEY=${CERT_ENCRYPTION_KEY:-}@FLYWAY_BASELINE_ON_MIGRATE=${FLYWAY_BASELINE_ON_MIGRATE:-false}@SERVER_ERROR_INCLUDE_MESSAGE=${SERVER_ERROR_INCLUDE_MESSAGE:-never}" \
  --memory 1Gi \
  --cpu 1 \
  --timeout 300 \
  --port 8080

echo
echo "Despliegue completado. Verificando salud del servicio..."
URL="$(gcloud run services describe "${SERVICIO}" \
  --project "${PROYECTO}" --region "${REGION}" \
  --format='value(status.url)')"
echo "URL: ${URL}"
sleep 10

# La revision placeholder de Cloud Run responde 200 a cualquier ruta, asi que
# el codigo HTTP por si solo no sirve: hay que validar el Content-Type.
SALUD="$(curl -s -o /dev/null -w '%{http_code} %{content_type}' "${URL}/actuator/health")"
echo "health: ${SALUD}"

if [[ "${SALUD}" != 200*json* ]]; then
  echo
  echo "ADVERTENCIA: la respuesta no parece de la API (se esperaba JSON)."
  echo "El servicio podria seguir sirviendo la revision placeholder."
  echo "Revisar con:"
  echo "  gcloud run revisions list --service ${SERVICIO} --project ${PROYECTO} --region ${REGION}"
  exit 1
fi
