# Reserva de Canchas Deportivas con Pago Dividido de Cuotas

Aplicación web desarrollada en **Java 21 + Spring Boot 3.5.16 (Spring JDBC, Spring Security, Thymeleaf y Bootstrap 5.3.3)** conectada a **PostgreSQL 14+**, diseñada para gestionar reservas de canchas deportivas con división automática de cuotas entre participantes.

---

## 1. Funcionalidades principales

- **Autenticación y roles (`ALUMNO`, `PROFESOR`, `ADMINISTRADOR`)**:
  - Login por correo y contraseña (`BCrypt`) y registro público (`/registro`).
  - Panel de **acceso rápido** en `/login` con usuarios de demostración (`es_demo = TRUE`).
- **Reserva y armado de participantes**:
  - Selección de deporte, cancha disponible, fecha y horario (07:00–23:00, horas enteras, **mínimo 24 horas de anticipación**).
  - Visualización en vivo de tarifa por hora, monto total y horarios ocupados del día.
  - Creación de reserva en estado `BORRADOR` (*Armando lista (30 min)*), búsqueda de jugadores activos por correo o nombre completo, y agregado desde contactos recientes (`contacto`).
  - Vista previa SQL del reparto de cuotas (múltiplos de S/ 0.10 hacia abajo para invitados; el organizador absorbe la diferencia mínima) y envío de cuotas con notificación automática.
- **Pagos divididos, cancelación y vencimientos**:
  - Plazo de **20 horas para pagar** (o hasta 1 hora antes del partido, lo que ocurra primero), con cuenta regresiva.
  - Pago simulado de cuota individual (`/pagos`) con Yape, Plin o Transferencia.
  - Confirmación automática de la reserva al pagarse la última cuota.
  - Opción **"Pagar lo restante"** y **"Cancelar reserva"** para el organizador; en cancelaciones, las cuotas pagadas pasan a `REEMBOLSO_PENDIENTE` (simulado).
  - Tarea programada cada 60 segundos (`fn_actualizar_estados_reservas()`) que expira borradores, cancela reservas vencidas, envía recordatorios a 4 horas del cierre y finaliza reservas concluidas.
- **Inicio, historial y reseñas**:
  - Panel `/inicio` con próximas reservas, cuotas por pagar, notificaciones sin leer y últimas 5 reservas del historial.
  - Calificación con 1 a 5 estrellas (`★` por CSS) y comentario en reservas `FINALIZADA` para participantes que pagaron.
- **Panel de administrador (`/admin`)**:
  - Resumen de reservas por estado, recaudación y próximas reservas.
  - Listado completo de reservas con filtro por estado y reporte de pagos.
  - Gestión de estado de canchas (`DISPONIBLE`, `MANTENIMIENTO`, `INACTIVA`), edición de tarifas y límites mín/máx por deporte (`tipo_cancha`), revisión de reseñas y activación/retiro de matrícula de alumnos en el semestre vigente.

### Decisiones de diseño simples adoptadas
- Las cuotas de reserva en `/reservas/{id}/participantes` se previsualizan vía SQL (`SELECT TRUNC(... / 0.10) * 0.10`) y los pagos se registran de forma simulada sin pasarela bancaria real.
- El acceso rápido (`/demo-login/{id}`) está habilitado por defecto (`app.demo-login.enabled=true`) para facilitar la evaluación.
- Los contactos recientes (`contacto`) se pueblan automáticamente en la base de datos cuando una reserva pasa a `CONFIRMADA` (por ejemplo, tras confirmarse la reserva de Carlos en Vóley 1 o la reserva de Lucía en Frontón 1).

---

## 2. Requisitos e instalación previa

- **JDK 21** (verificar en consola con `java -version`).
- **PostgreSQL 14 o superior** junto con **pgAdmin 4**.
- **Git** (opcional, para clonar el repositorio).
- **No hace falta instalar Maven ni Node.js**: el proyecto incluye **Maven Wrapper** (`mvnw` / `mvnw.cmd`) y Bootstrap 5.3.3 se carga por CDN (jsDelivr).

---

## 3. Preparar la base de datos paso a paso (pgAdmin 4)

La aplicación **no ejecuta** scripts SQL al iniciar (`spring.sql.init.mode=never`). Debes ejecutar el script manualmente en pgAdmin:

1. Abre **pgAdmin 4** y conéctate a tu servidor PostgreSQL local.
2. Verifica la versión del servidor ejecutando en cualquier Query Tool:
   ```sql
   SELECT version();
   ```
   Debe ser **PostgreSQL 14 o superior**.
3. Comprueba que las extensiones necesarias estén disponibles:
   ```sql
   SELECT name FROM pg_available_extensions WHERE name IN ('btree_gist', 'pgcrypto');
   ```
   Debe devolver **2 filas** (`btree_gist` y `pgcrypto`).
4. Crea la base de datos: clic derecho en **Databases** → **Create** → **Database...** → nombre: `alquiler_canchas` → **Save**.
5. Selecciona la base de datos `alquiler_canchas` y abre **Query Tool** (clic derecho sobre `alquiler_canchas` → **Query Tool**).
6. Haz clic en el ícono de carpeta (**Open File**), selecciona `database/alquiler_canchas_v2.sql` y ejecútalo completo (**Execute/Refresh**, `F5`).
7. Si vuelves a ejecutar `database/alquiler_canchas_v2.sql` en el futuro, **es re-ejecutable**: elimina y recrea todas las tablas, funciones, triggers, vistas y datos de prueba desde cero.

---

## 4. Configurar usuario y contraseña de PostgreSQL

La configuración en `src/main/resources/application.properties` usa variables de entorno con valores por defecto:

- `DB_URL` (por defecto: `jdbc:postgresql://localhost:5432/alquiler_canchas`)
- `DB_USER` (por defecto: `postgres`)
- `DB_PASSWORD` (por defecto: `postgres`)

Si tu contraseña de PostgreSQL es distinta de `postgres`, configúrala antes de ejecutar:

### En Windows (PowerShell)
```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/alquiler_canchas"
$env:DB_USER="postgres"
$env:DB_PASSWORD="tu_password_postgres"
```

### En VS Code
- En la terminal integrada (PowerShell) ejecuta los comandos anteriores antes de correr `./mvnw.cmd spring-boot:run`, **o**
- Crea el archivo local `src/main/resources/application-local.properties` (ignorado por `.gitignore`) o edita temporalmente `src/main/resources/application.properties` sin subir tus credenciales a GitHub.

---

## 5. Ejecutar la aplicación

Desde la raíz del proyecto:

- **Windows (PowerShell o CMD):**
  ```powershell
  .\mvnw.cmd spring-boot:run
  ```
- **Linux / macOS:**
  ```bash
  ./mvnw spring-boot:run
  ```

Luego abre en tu navegador: **http://localhost:8080**

---

## 6. Usuarios de prueba

Todos los usuarios de prueba tienen la contraseña común **`Demo2026!`** y aparecen en el panel de acceso rápido en `/login`:

| Rol | Nombre | Correo | Código | Notas |
|---|---|---|---|---|
| `ADMINISTRADOR` | Rosa Paredes León | `rosa.paredes@institucion.edu.pe` | `ADM001` | Gestiona canchas, tarifas, reseñas, reservas y matrículas |
| `PROFESOR` | Carlos Mendoza Silva | `carlos.mendoza@institucion.edu.pe` | `P2026001` | Puede organizar sin matrícula; tiene Vóley 1 reservada |
| `ALUMNO` | Lucía Ramos Quispe | `lucia.ramos@institucion.edu.pe` | `A2026001` | Matriculada; organiza Básquet 1 (por cancelar) y Frontón 1 (finalizada) |
| `ALUMNO` | Diego Torres Huamán | `diego.torres@institucion.edu.pe` | `A2025014` | **Sin matrícula vigente**: puede ser invitado, pero no organizar |
| `ALUMNO` | Marco Salazar Rojas | `marco.salazar@institucion.edu.pe` | `A2026002` | Alumno matriculado |
| `ALUMNO` | Valeria Cruz Medina | `valeria.cruz@institucion.edu.pe` | `A2026003` | Alumna matriculada (ya pagó en Básquet 1) |
| `ALUMNO` | Andrea Flores Vega | `andrea.flores@institucion.edu.pe` | `A2026004` | Alumna matriculada (ya pagó en Básquet 1) |
| `ALUMNO` | Sebastián Núñez Campos | `sebastian.nunez@institucion.edu.pe` | `A2026005` | Alumno matriculado (cuota pendiente en Básquet 1) |
| `ALUMNO` | Camila Rivera Soto | `camila.rivera@institucion.edu.pe` | `A2026006` | Alumna matriculada (cuota pendiente en Básquet 1) |
| `ALUMNO` | Jorge Castillo Ponce | `jorge.castillo@institucion.edu.pe` | `A2026007` | Alumno matriculado (cuota pendiente en Básquet 1) |
| `ALUMNO` | Fiorella Ayala Díaz | `fiorella.ayala@institucion.edu.pe` | `A2026008` | Alumna matriculada |
| `ALUMNO` | Renzo Gutiérrez Luna | `renzo.gutierrez@institucion.edu.pe` | `A2026009` | Alumna/o matriculado |

---

## 7. Guía de prueba rápida para el profesor

Usa el panel **"Usuarios de prueba para acceso y revisión rápida"** en `http://localhost:8080/login`:

1. **Ver reserva "Por cancelar (pago pendiente)" y pagar como Sebastián Núñez:**
   - Entra como **Lucía Ramos** → en `/inicio` o `/reservas` abre la reserva de **Básquet 1** (`PENDIENTE_PAGO`). Verás el reparto de S/ 100.00 en 6 jugadores (`5 × S/ 16.60 + S/ 17.00` del organizador; el script inicial carga 2 pagos realizados por Valeria y Andrea).
   - Sal de sesión y entra como **Sebastián Núñez** → ve a **Mis cuotas** (`/pagos`), elige medio de pago (`YAPE`, `PLIN` o `TRANSFERENCIA`), escribe un N° de operación (ej. `YAPE-778899`) y paga su cuota de `S/ 16.60`.
2. **Ver reserva ya reservada (`CONFIRMADA`):**
   - Entra como **Carlos Mendoza** → revisa su reserva en **Vóley 1** en estado **Reservada** con el reporte completo de los 6 pagos.
3. **Ver historial y reseña de reserva `FINALIZADA`:**
   - Entra como **Lucía Ramos** (o **Carlos Mendoza**) → en **Últimas 5 reservas (historial)** abre la reserva de **Frontón 1** (`FINALIZADA`). Lucía aún puede calificarla en `/reservas/{id}/resena` con estrellas CSS y ver la reseña ya registrada por Carlos.
4. **Probar restricción de matrícula (Diego):**
   - Entra como **Diego Torres** → intenta crear una reserva en `/reservas/nueva`: la BD bloqueará el intento con el mensaje *"El alumno no tiene matrícula activa en el semestre vigente"*.
5. **Crear nueva reserva (Fútbol, mínimo 10 jugadores), enviar cuotas, notificaciones y "Pagar lo restante":**
   - Entra como **Lucía Ramos** → **Nueva reserva** → elige `FUTBOL`, fecha dentro de 2 o más días, horario (ej. `18:00`, 2 h = `S/ 160.00`). Verifica los horarios ocupados del día y la regla de 24 h.
   - Agrega 9 jugadores más (por búsqueda de correo/nombre y desde **Contactos recientes**) hasta completar al menos 10 participantes (`10 de 10–14`), luego pulsa **Confirmar y enviar cuotas**.
   - Entra como alguno de los invitados para comprobar su notificación en la barra superior (`/notificaciones`), vuelve como **Lucía Ramos** al detalle de la reserva y prueba **Pagar lo restante** (confirma inmediatamente) o **Cancelar reserva** (marca pagos previos con reembolso pendiente).
6. **Revisar el panel de administrador:**
   - Entra como **Rosa Paredes** → revisa `/admin` (totales y conteo por estado), `/admin/reservas` (filtro por estado y detalle de pagos), `/admin/canchas` (cambio de estado), `/admin/tarifas` (edición de tarifa y mín/máx), `/admin/resenas` (promedios y comentarios) y `/admin/alumnos` (activar la matrícula de Diego para comprobar que luego sí puede organizar).

---

## 8. Reglas de negocio resumidas y su ubicación en la BD

| Regla | Implementación en `database/alquiler_canchas_v2.sql` |
|---|---|
| Horario 07:00–23:00 y horas enteras | Constraints `ck_reserva_horas`, `ck_reserva_enteras`, `ck_reserva_atencion` |
| Sin cruce de horarios | Constraint `ex_reserva_sin_cruce` (`EXCLUDE USING gist`, SQLState `23P01`) |
| 24 h de anticipación, cancha disponible, cálculo de tarifa/total y borrador de 30 min | Trigger `tg_reserva_preparar` → `fn_preparar_reserva()` |
| Matrícula activa obligatoria solo para `ALUMNO` organizador | Trigger `tg_reserva_validar_matricula` → `fn_validar_matricula_reserva()` |
| Organizador incluido automáticamente en `cuota` | Trigger `tg_reserva_agregar_organizador` → `fn_agregar_organizador()` |
| Máximo de participantes y bloqueo fuera de `BORRADOR` | Triggers `tg_cuota_validar` / `tg_cuota_validar_baja` |
| Mín/máx, reparto a S/ 0.10, plazo de 20 h (o 1 h antes) y notificaciones | Función `fn_enviar_cuotas(id_reserva)` |
| Validación de pago, confirmación automática al pagar todos y registro en `contacto` | Triggers `tg_pago_validar` / `tg_pago_confirmar` |
| Pago restante por organizador | Función `fn_pagar_restante(...)` |
| Cancelación y paso a `REEMBOLSO_PENDIENTE` | Función `fn_cancelar_reserva(...)` |
| Expiración de borradores, cancelación por vencimiento, recordatorio a 4 h y finalización | Función `fn_actualizar_estados_reservas()` (invocada cada 60 s) |
| Reseña solo en `FINALIZADA` y por participante que pagó | Trigger `tg_resena_validar` → `fn_validar_resena()` |

---

## 9. Estructura, tecnologías y DER

### Tecnologías y versiones
- **Java 21** + **Maven Wrapper** (Apache Maven 3.10.0)
- **Spring Boot 3.5.16**: `spring-boot-starter-web`, `spring-boot-starter-thymeleaf`, `spring-boot-starter-security`, `spring-boot-starter-jdbc`, `spring-boot-starter-validation`
- **Thymeleaf Extras Spring Security 6** + **Bootstrap 5.3.3** (CDN jsDelivr)
- **PostgreSQL 14+** (`org.postgresql:postgresql` en runtime)

### Estructura de paquetes
- `pe.edu.canchas.config`: configuración de seguridad, `UserDetails`, atributos globales de barra superior.
- `pe.edu.canchas.comun`: traducción de errores PostgreSQL (`P0001`, `23P01`) y etiquetas de estado.
- `pe.edu.canchas.usuario`: login, registro, acceso rápido de demostración e `/inicio`.
- `pe.edu.canchas.reserva`: disponibilidad, creación de `BORRADOR`, gestión de participantes y tarea programada.
- `pe.edu.canchas.cuota`: pago individual, pago restante, cancelación y detalle de cuotas.
- `pe.edu.canchas.notificacion`: listado y lectura de notificaciones.
- `pe.edu.canchas.resena`: calificación con estrellas CSS y comentarios.
- `pe.edu.canchas.admin`: resumen, reservas, canchas, tarifas, reseñas y matrículas.

### Diagrama Entidad-Relación (de [`docs/DER.md`](docs/DER.md))

```mermaid
erDiagram
    TIPO_USUARIO ||--o{ USUARIO : clasifica
    USUARIO ||--o{ MATRICULA : tiene
    SEMESTRE ||--o{ MATRICULA : agrupa
    TIPO_CANCHA ||--o{ CANCHA : define
    CANCHA ||--o{ RESERVA : "es reservada en"
    USUARIO ||--o{ RESERVA : organiza
    RESERVA ||--|{ CUOTA : "se divide en"
    USUARIO ||--o{ CUOTA : participa
    CUOTA ||--o| PAGO : "se paga con"
    MEDIO_PAGO ||--o{ PAGO : "se usa en"
    USUARIO ||--o{ PAGO : realiza
    USUARIO ||--o{ NOTIFICACION : recibe
    RESERVA ||--o{ NOTIFICACION : genera
    USUARIO ||--o{ CONTACTO : agrega
    USUARIO ||--o{ CONTACTO : "es contacto de"
    RESERVA ||--o{ RESENA : recibe
    USUARIO ||--o{ RESENA : escribe

    TIPO_USUARIO {
        smallint id_tipo_usuario PK
        varchar nombre UK
        varchar descripcion
    }
    USUARIO {
        bigint id_usuario PK
        smallint id_tipo_usuario FK
        varchar codigo_institucional UK
        varchar nombres
        varchar apellidos
        varchar email UK
        varchar password_hash
        varchar telefono
        boolean activo
        boolean es_demo
        timestamp fecha_registro
    }
    SEMESTRE {
        smallint id_semestre PK
        varchar codigo UK
        date fecha_inicio
        date fecha_fin
    }
    MATRICULA {
        bigint id_matricula PK
        bigint id_usuario FK
        smallint id_semestre FK
        date fecha_matricula
        varchar estado
    }
    TIPO_CANCHA {
        smallint id_tipo_cancha PK
        varchar nombre UK
        varchar descripcion
        numeric tarifa_hora
        smallint min_participantes
        smallint max_participantes
    }
    CANCHA {
        integer id_cancha PK
        smallint id_tipo_cancha FK
        varchar nombre UK
        varchar ubicacion
        varchar estado
    }
    RESERVA {
        bigint id_reserva PK
        bigint id_usuario FK "organizador"
        integer id_cancha FK
        date fecha
        time hora_inicio
        time hora_fin
        numeric tarifa_hora_aplicada
        numeric monto_total
        varchar estado
        timestamp enviada_en
        timestamp vence_en
        boolean aviso_enviado
        varchar motivo_cancelacion
        timestamp fecha_creacion
    }
    CUOTA {
        bigint id_cuota PK
        bigint id_reserva FK
        bigint id_usuario FK
        boolean es_organizador
        numeric monto
        varchar estado
        timestamp fecha_creacion
    }
    MEDIO_PAGO {
        smallint id_medio_pago PK
        varchar nombre UK
        varchar descripcion
        boolean activo
    }
    PAGO {
        bigint id_pago PK
        bigint id_cuota FK "UK"
        bigint id_usuario_pagador FK
        smallint id_medio_pago FK
        varchar numero_operacion
        numeric monto
        timestamp fecha_pago
    }
    NOTIFICACION {
        bigint id_notificacion PK
        bigint id_usuario FK
        bigint id_reserva FK
        varchar tipo
        varchar mensaje
        boolean leida
        timestamp fecha
    }
    CONTACTO {
        bigint id_usuario PK, FK
        bigint id_contacto PK, FK
        date ultima_vez
    }
    RESENA {
        bigint id_resena PK
        bigint id_reserva FK
        bigint id_usuario FK
        smallint puntuacion
        varchar comentario
        timestamp fecha
    }
```

---

## 10. Solución de problemas

- **Puerto 8080 ocupado:** cierra la otra aplicación que usa el puerto 8080 o inicia con `--server.port=8081` (`.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"`).
- **`password authentication failed for user "postgres"`:** la variable `DB_PASSWORD` no coincide con tu contraseña real de PostgreSQL. Configura `$env:DB_PASSWORD="tu_clave"` en la misma terminal antes de ejecutar `mvnw.cmd`.
- **`database "alquiler_canchas" does not exist`:** aún no creaste la base de datos en pgAdmin o el nombre en `DB_URL` es diferente. Créala como se indica en la sección 3.
- **Error de extensiones faltantes (`btree_gist` o `pgcrypto`):** verifica en pgAdmin con `SELECT name FROM pg_available_extensions WHERE name IN ('btree_gist','pgcrypto');`. En instalaciones estándar de PostgreSQL 14+ para Windows/Linux vienen incluidas; en Linux asegúrate de tener instalado `postgresql-contrib`.
- **`java -version` distinto de 21 (o `JAVA_HOME` no configurado):** instala JDK 21 (ej. Eclipse Temurin 21) y asegúrate de que `JAVA_HOME` apunte al JDK 21 antes de ejecutar `mvnw.cmd`.
- **Error de zona horaria (`America/Lima`):** la aplicación fija `TimeZone.setDefault` y `connection-init-sql=SET TIME ZONE 'America/Lima'`. Si usas una versión antigua de Java o Windows sin datos tz actualizados, actualiza el JDK 21 a la versión más reciente.
- **"No se puede conectar" / `Connection refused` a `localhost:5432`:** el servicio de PostgreSQL está detenido. En Windows abre **Servicios** (`services.msc`), busca `postgresql-x64-...` e inícialo.

---

## 11. Diseño

- **Concepto visual ("la cancha"):** interfaz clara inspirada en las líneas de demarcación deportivas, marcadores numéricos tabulares, insignias tipo tarjeta de árbitro y colores diferenciados por deporte.
- **Librerías y tipografías por CDN:**
  - **Bootstrap 5.3.3** y **Bootstrap Icons 1.11.3** (vía jsDelivr).
  - **Google Fonts (`display=swap`):** `Barlow Condensed` (pesos 600 y 700, para titulares, montos y contadores) y `Figtree` (pesos 400, 500 y 600, para texto y formularios).
  - *Nota sin conexión:* las fuentes de Google Fonts y los iconos de Bootstrap Icons requieren acceso a internet; si se abre sin conexión, la aplicación funciona normalmente utilizando las fuentes de respaldo del sistema (`system-ui`, `-apple-system`, `Segoe UI`, `Roboto`, `sans-serif`).
- **JavaScript progresivo:** `src/main/resources/static/js/app.js` (JavaScript puro cargado con `defer`) agrega mejoras interactivas (toasts, selector visual de deporte/cancha, tira de horas, búsqueda parcial, cuentas regresivas y confirmaciones en página) manteniendo todos los flujos operativos incluso si JS está deshabilitado.
- **Personalizar la paleta de colores:** todas las variables de color están centralizadas en `:root` dentro de `src/main/resources/static/css/app.css` (`--azul-noche`, `--amarillo`, `--rojo`, `--tiza`, `--tinta`, `--gris-linea`, `--futbol`, `--basquet`, `--voley`, `--fronton`, `--pingpong`).
- **Agregar una imagen de fondo en la cabecera:** coloca la imagen en `src/main/resources/static/img/` (por ejemplo `cancha.jpg`) y cambia la variable en `src/main/resources/static/css/app.css`:
  ```css
  --hero-imagen: url('../img/cancha.jpg');
  ```
