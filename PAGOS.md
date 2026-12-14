# Cobro de suscripciones con Mercado Pago

El cobro se hace por óptica (sucursal) con **Checkout Pro**: el administrador de
la óptica elige plan y ciclo, paga en Mercado Pago y la suscripción se activa
sola. El master conserva la activación manual desde `/opticas` para cortesías y
compensaciones.

## Flujo

1. `POST /api/pagos/checkout` con `{planCodigo, ciclo}`. El backend calcula el
   monto (precio del plan con la mejor promoción vigente), crea un pago
   `PENDIENTE` y devuelve `urlCheckout`.
2. El frontend redirige a esa URL. El cliente paga en Mercado Pago.
3. Mercado Pago notifica a `POST /api/publico/pagos/webhook`. El backend valida
   la firma, consulta el pago real y, si está aprobado, activa la suscripción.
4. El cliente vuelve a `/pago?pago={id}`, que consulta `GET /api/pagos/{id}`.

El paso 4 es también la red de seguridad: si el webhook no llega (túnel caído,
red, reintento perdido), ese `GET` consulta Mercado Pago y reconcilia el estado.

## Endpoints

| Método | Ruta | Rol |
|---|---|---|
| `POST` | `/api/pagos/checkout` | ADMIN_OPTICA (óptica activa) |
| `POST` | `/api/opticas/{opticaId}/pagos/checkout` | MASTER |
| `GET` | `/api/pagos/{pagoId}` | ADMIN_OPTICA (solo su óptica) |
| `GET` | `/api/pagos` | ADMIN_OPTICA (solo su óptica) |
| `GET` | `/api/pagos/todos` | MASTER |
| `POST` | `/api/pagos/{pagoId}/simular-aprobacion` | ADMIN_OPTICA, solo sin credenciales |
| `POST` | `/api/publico/pagos/webhook` | Público, autenticado por firma HMAC |

## Reglas de negocio

- **El monto se congela al abrir el checkout.** `ServicioSuscripciones.activarPagada`
  usa el monto y el descuento guardados en el pago, no el precio actual del plan.
  Un cambio de precio posterior no altera lo que el cliente pagó.
- **Un solo checkout pendiente por óptica.** El índice único parcial
  `ux_pagos_suscripcion_pendiente` lo garantiza; al crear uno nuevo, el anterior
  pasa a `EXPIRADO`.
- **El webhook solo corta con 403 ante firma inválida.** Mercado Pago reintenta
  ante cualquier respuesta que no sea 2xx, así que los errores transitorios
  (pago no encontrado, API caída) se registran y responden 200. El estado se
  reconcilia igual al consultar el pago.
- **Idempotencia.** Un webhook repetido sobre un pago ya resuelto no hace nada.
- **Estados:** `PENDIENTE`, `APROBADO`, `RECHAZADO`, `CANCELADO`, `EXPIRADO`.

## Variables de entorno

| Variable | Obligatoria | Descripción |
|---|---|---|
| `MP_ACCESS_TOKEN` | No | Access Token del entorno de prueba o producción. **Sin ella la plataforma opera en modo simulado.** |
| `MP_WEBHOOK_SECRET` | No | Clave secreta del panel de webhooks. Sin ella el webhook responde 403. |
| `MP_URL_FRONTEND` | No | Origen público del frontend. Se usa en `back_urls`. Default `http://localhost:5173`. |
| `MP_URL_BACKEND` | No | URL pública del backend, solo para `notification_url`. Vacía = sin webhook. |
| `MP_URL_BASE` | No | Default `https://api.mercadopago.com`. |
| `MP_USAR_SANDBOX` | No | `true` fuerza el checkout de sandbox. **Obligatorio cuando el vendedor es un usuario de prueba.** Default `false`. |

### Dónde se obtiene cada credencial

- **`MP_ACCESS_TOKEN`**: panel de Mercado Pago → tu aplicación → **Credenciales**
  → selector de entorno **Prueba** → *Access Token*. Empieza con `APP_USR-` o
  `TEST-`. Nunca debe exponerse en el frontend.
- **`MP_WEBHOOK_SECRET`**: panel → tu aplicación → **Webhooks** → **Configurar
  notificaciones** → guardar → **Revelar** la clave secreta. Es un hash
  hexadecimal de 64 caracteres; **no** empieza con `APP_USR-`.
- **`MP_URL_FRONTEND`** y **`MP_URL_BACKEND`** no vienen de Mercado Pago: son
  URLs propias.

Mercado Pago exige **HTTPS** en `back_urls` y `notification_url`. Si la URL no
es HTTPS, el backend omite ese campo en lugar de fallar.

## Modo simulado

Sin `MP_ACCESS_TOKEN` el checkout no llama a Mercado Pago: `urlCheckout` apunta a
`/pago?pago={id}` y la confirmación se hace con
`POST /api/pagos/{id}/simular-aprobacion`. Sirve para probar el flujo completo
sin credenciales. Con credenciales configuradas ese endpoint responde 403.

## Desarrollo local con webhook

Mercado Pago no puede notificar a `localhost`. Para probar el webhook hace falta
un túnel HTTPS:

```powershell
cloudflared tunnel --url http://localhost:8080
```

La URL cambia en cada reinicio, así que hay que actualizar `MP_URL_BACKEND`, el
panel de Mercado Pago y reiniciar el backend. Si además se quiere probar el
retorno automático, se necesita un segundo túnel para el frontend y actualizar
`MP_URL_FRONTEND` y `CORS_ORIGINS`.

Sin túnel el pago funciona igual: el estado se reconcilia al consultar
`GET /api/pagos/{id}`.

## Pruebas con tarjetas de Mercado Pago Chile

El comprador debe ser un **usuario de prueba**. Si se paga con una cuenta real a
un vendedor de prueba, Mercado Pago rechaza con *"Una de las partes con la que
intentas hacer el pago es de prueba"*. Se crea con:

```bash
curl -X POST https://api.mercadopago.com/users/test_user \
  -H "Authorization: Bearer $MP_ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"site_id":"MLC","description":"comprador de prueba"}'
```

### `MP_USAR_SANDBOX`

Cuando el vendedor es un usuario de prueba hay que activar `MP_USAR_SANDBOX=true`.
Sin esa variable el backend devuelve el `init_point` de **producción**, y el
checkout de producción rechaza a los compradores de prueba con *"No puedes pagar
con un e-mail corporativo de Mercado Libre"*.

Con `MP_USAR_SANDBOX=true` el backend devuelve `sandbox_init_point`
(`https://sandbox.mercadopago.cl/...`), que sí acepta compradores de prueba.

En producción real, con credenciales de producción y un vendedor real, debe
quedar en `false` (o sin definir).

| Tarjeta | Número | Resultado |
|---|---|---|
| Mastercard | `5416 7526 0258 2580` | APRO |
| Mastercard | `5031 7557 3453 0604` | OTHE (rechazo) |
| Visa | `4235 6477 2802 5682` | APRO |

Titular `APRO` (o `OTHE` para rechazo), vencimiento futuro, CVV `123`, documento
un RUT válido como `11111111-1`.

## Despliegue

El orden importa: el backend aplica la migración V13 y expone los endpoints
nuevos; el frontend necesita `/pago` para iniciar el cobro.

### Antes del primer despliegue: revisar las migraciones de datos

`origin/main` solo tiene V1–V8. Las migraciones V9–V22 viven en la rama de
integración. **V2 y V4 son idénticas en `main` y en la rama**, así que
producción ya las ejecutó: los datos demo (`admin@miradasur.cl` / `demo1234`,
`master@opticas.cl` / `master1234`) **ya existen en producción**. Flyway no las
vuelve a correr, así que desplegar no agrega datos nuevos.

Lo que sí escriben las migraciones nuevas:

| Migración | Qué escribe | Efecto en producción |
|---|---|---|
| `V9__planes_suscripciones.sql` | 3 planes + suscripción PREMIUM a 2099 para cada óptica existente | **Necesario.** Los planes son obligatorios; las suscripciones a 2099 dejan a toda óptica existente como PREMIUM sin cobro. |
| `V20__limite_usuarios_optica.sql` | `max_usuarios = 3` en todas las ópticas | Deja a las ópticas PREMIUM limitadas a 3 usuarios. |
| `V22__sincronizar_cupo_usuarios.sql` | `UPDATE` de `max_usuarios` según el plan activo | **Corrige** la inconsistencia que crean V9 y V20. Solo actualiza filas. |
| `V3`, `V6`, `V21` | `UPDATE` de normalización y FK | Bajo. Solo transforman datos existentes. |
| `V10`–`V19` | Nada: solo esquema | Sin riesgo. |

Ninguna migración hace `DELETE`. La restricción de no borrar nada de producción
se respeta.

**`FLYWAY_BASELINE_ON_MIGRATE` debe ir en `false` en producción.** Con `true`,
Flyway marca el esquema existente como baseline y **se salta V1–V22 completas**:
la base queda sin las tablas nuevas y la aplicación no arranca con
`ddl-auto: validate`. El script de despliegue ya lo fuerza a `false`.

### Pasos

1. **Desplegar el backend.** Aplica V13 y expone los endpoints de pago.

   ```bash
   export DB_PASSWORD='...'
   export JWT_SECRET="$(openssl rand -base64 48)"
   export MP_ACCESS_TOKEN='APP_USR-...'
   export MP_WEBHOOK_SECRET='...'
   export MP_URL_FRONTEND='https://enfoca-optica.web.app'
   ./desplegar-cloud-run.sh
   ```

   El script fija `MP_USAR_SANDBOX=false`, `FLYWAY_BASELINE_ON_MIGRATE=false` y
   `SERVER_ERROR_INCLUDE_MESSAGE=never`. No los sobrescribas en producción.

   Para las boletas electrónicas, exporta además `SIMPLEAPI_KEY`,
   `SIMPLEAPI_AMBIENTE` (`CERTIFICACION` o `PRODUCCION`) y
   `CERT_ENCRYPTION_KEY` (base64 de 32 bytes; sin ella no se pueden subir
   certificados del SII). Sin `SIMPLEAPI_KEY` el módulo de boletas responde
   503 y solo queda el comprobante no fiscal.

2. **Obtener la URL de Cloud Run** y usarla como `MP_URL_BACKEND`.

   ```bash
   gcloud run services describe opticas-back \
     --project enfoca-optica --region southamerica-west1 \
     --format='value(status.url)'
   ```

   Debe ser la URL **directa de Cloud Run**, no la de Firebase Hosting: el
   rewrite de Firebase añade latencia y puede alterar headers.

3. **Actualizar el webhook en el panel de Mercado Pago** con
   `{URL_CLOUD_RUN}/api/publico/pagos/webhook`, marcar el tópico **Pagos** y
   guardar. Volver a desplegar el backend con `MP_URL_BACKEND` definido.

4. **Desplegar el frontend** (`npm run build` y `firebase deploy`) para que
   `/pago` exista en producción.

## Verificación

```bash
# El webhook debe rechazar una firma inválida
curl -i -X POST "$MP_URL_BACKEND/api/publico/pagos/webhook?type=payment&data.id=1" \
  -H "x-signature: ts=1,v1=deadbeef" -H "Content-Type: application/json" \
  -d '{"type":"payment","data":{"id":"1"}}'
# Esperado: 403
```

Con un pago real aprobado, `pagos_suscripcion.estado` debe quedar `APROBADO` con
`suscripcion_id` y `pagado_en` completos, y la óptica debe pasar a tener una
suscripción `ACTIVA` con el fin correspondiente al ciclo.
