# Guía de instalación (Windows 11)

Reserva de canchas con pago dividido de cuotas. Esta guía lleva desde descargar el proyecto de GitHub hasta verlo funcionando en el navegador. Tiempo estimado: 10 a 15 minutos (la primera ejecución descarga dependencias).

## 0. Requisitos

| Programa | Versión | Cómo comprobarlo |
|---|---|---|
| JDK (Java) | **21** | En una terminal: `java -version` debe mostrar `21` |
| PostgreSQL con pgAdmin 4 | PostgreSQL **14 o superior** (probado con 18.6) | pgAdmin 4 → Query Tool → `SELECT version();` |
| Git | cualquiera reciente (opcional, solo para clonar) | `git --version` |
| Navegador | Edge, Chrome, Brave o Firefox | |
| Internet | necesario | Maven y las dependencias se descargan solas; las fuentes e iconos de la web también |

No hace falta instalar Maven (el proyecto trae `mvnw.cmd`) ni Node.js.

**Si te falta algo:**
- **JDK 21:** descarga el instalador `.msi` de Temurin 21 (LTS) en https://adoptium.net y, durante la instalación, activa las opciones *Add to PATH* y *Set JAVA_HOME*. También puedes ejecutar `winget install EclipseAdoptium.Temurin.21.JDK` en una terminal. Cierra y abre la terminal después de instalar.
- **PostgreSQL y pgAdmin 4:** descarga el instalador de Windows en https://www.postgresql.org/download/windows/ y deja marcados *PostgreSQL Server* y *pgAdmin 4*. Anota la **contraseña del usuario `postgres`** que elijas y deja el puerto **5432**.
- **Git:** `winget install Git.Git`, o descarga el instalador en https://git-scm.com.

## 1. Descargar el proyecto

**Opción A: con Git**

Abre la **Terminal** (clic derecho en el botón Inicio → *Terminal*) y ejecuta:

```powershell
git clone https://github.com/USUARIO/REPOSITORIO.git
cd REPOSITORIO
```

**Opción B: sin Git**

1. En la página del repositorio en GitHub pulsa **Code → Download ZIP**.
2. En el Explorador de archivos, clic derecho sobre el ZIP → **Extraer todo…** → **Extraer**.
3. Abre la carpeta extraída hasta llegar a la que contiene el archivo `pom.xml` (puede haber una carpeta dentro de otra).
4. Clic derecho en un espacio vacío de esa carpeta → **Abrir en Terminal**.

Para comprobar que estás en la carpeta correcta, escribe `dir`: debes ver `pom.xml`, `mvnw.cmd`, `src` y `database`.

## 2. Crear la base de datos (pgAdmin 4)

1. Abre **pgAdmin 4** (Menú Inicio) e ingresa la contraseña que elegiste al instalar PostgreSQL.
2. En el panel izquierdo: **Servers → PostgreSQL** (si pide contraseña, escribe la del usuario `postgres`).
3. Clic derecho en **Databases → Create → Database…**, escribe el nombre **`alquiler_canchas`** y pulsa **Save**.
4. Clic derecho sobre **`alquiler_canchas`** → **Query Tool**.
5. Comprueba la base activa ejecutando `SELECT current_database();`: debe decir `alquiler_canchas`.
6. Pulsa el ícono de carpeta (**Open File**), elige `database\alquiler_canchas_v2.sql` y ejecútalo completo con **F5**.
   - Los mensajes `NOTICE` son normales. No debe aparecer ningún `ERROR`.
   - El script instala las extensiones `btree_gist` y `pgcrypto`; con el usuario `postgres` no hay que hacer nada más.
7. Verifica la carga (ejecuta cada consulta por separado: selecciónala y pulsa F5):
   ```sql
   SELECT COUNT(*) FROM usuario;
   ```
   Debe devolver **12**.
   ```sql
   SELECT id_reserva, cancha, estado FROM vw_reserva_detalle ORDER BY id_reserva;
   ```
   Debe devolver 3 reservas: Frontón 1 `FINALIZADA`, Vóley 1 `CONFIRMADA` y Básquet 1 `PENDIENTE_PAGO`.

> **Importante:** la reserva de demostración de Básquet 1 queda "por cancelar" con **20 horas** de plazo contadas desde que ejecutas el script. Pasado ese plazo la aplicación la cancela sola. Ejecuta el script **el mismo día que vayas a probar**. Para recuperar los datos de demostración, vuelve a ejecutarlo: es re-ejecutable y reinicia todo.

## 3. Configurar la contraseña de PostgreSQL

La aplicación lee tres variables de entorno (entre paréntesis, su valor por defecto):

| Variable | Significado | Por defecto |
|---|---|---|
| `DB_PASSWORD` | Contraseña de PostgreSQL | `postgres` |
| `DB_USER` | Usuario de PostgreSQL | `postgres` |
| `DB_URL` | Dirección de la base | `jdbc:postgresql://localhost:5432/alquiler_canchas` |

Si la contraseña que elegiste al instalar PostgreSQL **no es `postgres`**, defínela en la terminal donde vas a ejecutar la aplicación (usa comillas simples):

```powershell
$env:DB_PASSWORD='tu_contraseña_de_postgres'
```

Esta variable dura solo mientras la terminal esté abierta. Si quieres dejarla guardada para siempre en tu usuario de Windows, ejecuta una vez esto y abre una terminal nueva:

```powershell
setx DB_PASSWORD "tu_contraseña_de_postgres"
```

`DB_USER` y `DB_URL` solo cambian si usas otro usuario, puerto o nombre de base.

## 4. Ejecutar la aplicación

En la terminal, dentro de la carpeta que contiene `pom.xml`:

```powershell
.\mvnw.cmd spring-boot:run
```

- La **primera vez** descarga Maven y las dependencias: puede tardar varios minutos. Es normal ver mucho texto.
- Si Windows muestra una ventana de **Firewall de Windows Defender** pidiendo permiso para Java, puedes pulsar *Cancelar* o *Permitir*: para abrir la web en tu propio equipo no hace falta.
- La aplicación está lista cuando aparece una línea parecida a `Started AlquilerCanchasApplication` y `Tomcat started on port 8080`.
- Abre el navegador en **http://localhost:8080**.
- Para detenerla, pulsa `Ctrl + C` en la terminal. Si pregunta si deseas terminar el trabajo por lotes, escribe `S` y Enter.

También puedes hacerlo desde **Visual Studio Code**: abre la carpeta del proyecto (*Archivo → Abrir carpeta…*), abre una terminal (`Ctrl + ñ`) y ejecuta los mismos comandos de los pasos 3 y 4.

## 5. Probar la aplicación

En `http://localhost:8080/login` verás el panel **"Usuarios de prueba para acceso y revisión rápida"**: pulsa **Entrar** en cualquier usuario, sin escribir contraseña. Si prefieres el login normal, la contraseña de todos es **`Demo2026!`**.

| Rol | Correo | Qué permite probar |
|---|---|---|
| Administradora | `rosa.paredes@institucion.edu.pe` | Panel con recaudación, canchas, tarifas, reseñas, reservas y matrículas |
| Profesor | `carlos.mendoza@institucion.edu.pe` | Organiza sin matrícula; tiene Vóley 1 reservada |
| Alumna | `lucia.ramos@institucion.edu.pe` | Organiza Básquet 1 (por cancelar) y tiene Frontón 1 finalizada para calificar |
| Alumno sin matrícula vigente | `diego.torres@institucion.edu.pe` | Puede ser invitado, pero no organizar |
| Alumno con cuota pendiente | `sebastian.nunez@institucion.edu.pe` | Paga su cuota de Básquet 1 en **Mis cuotas** |
| Otros alumnos matriculados | `marco.salazar`, `valeria.cruz`, `andrea.flores`, `camila.rivera`, `jorge.castillo`, `fiorella.ayala`, `renzo.gutierrez` (todos `@institucion.edu.pe`) | Jugadores para armar listas de 10 o más participantes |

**Recorrido sugerido (5 minutos):**
1. Entra como **Lucía** → **Nueva reserva**: elige deporte, cancha, una fecha con al menos 24 horas de anticipación y las horas en la tira de horarios; el total se calcula en vivo.
2. Agrega jugadores por **búsqueda** (nombre o correo) o desde **contactos recientes** y pulsa **Confirmar y enviar cuotas**.
3. Pulsa **Salir**, entra como uno de los invitados, abre **Mis cuotas** (o la campana de notificaciones) y paga con Yape, Plin o Transferencia usando un número de operación de 6 a 20 caracteres (por ejemplo `OP123456`).
4. Vuelve a entrar como Lucía y revisa el detalle: alineación de jugadores, quién pagó y quién falta, cuenta regresiva. Prueba **Pagar lo restante** o **Cancelar reserva**.
5. Cuando todos pagan, la reserva pasa sola a **Reservada**.
6. Entra como **Rosa** (administradora) para ver el panel de recaudación y editar tarifas.

Los usuarios nuevos se crean en `/registro`.

## 6. Solución de problemas

| Mensaje o síntoma | Causa y solución |
|---|---|
| `.\mvnw.cmd` no se reconoce | La terminal no está en la carpeta del proyecto. Entra a la carpeta que contiene `pom.xml` (comprueba con `dir`). |
| `JAVA_HOME not found` o `java` no se reconoce | JDK 21 no está instalado o la terminal se abrió antes de instalarlo. Instálalo (sección 0) y abre una terminal nueva. |
| `release version 21 not supported` | Tienes un Java anterior a 21. Instala JDK 21 y confirma con `java -version`. |
| No descarga Maven o dependencias | Falta conexión a internet o hay un proxy. Comprueba la conexión y vuelve a ejecutar. |
| `password authentication failed for user "postgres"` | `DB_PASSWORD` no coincide con tu contraseña de PostgreSQL. Defínela (sección 3) en la misma terminal. |
| `database "alquiler_canchas" does not exist` | No creaste la base (sección 2) o `DB_URL` apunta a otro nombre. |
| `Connection refused` en `localhost:5432` | El servicio de PostgreSQL está detenido: `Win + R` → `services.msc` → inicia el servicio `postgresql-x64-…`. |
| `Port 8080 was already in use` | Otro programa usa el puerto 8080. Ciérralo, o ejecuta: `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"` y abre `http://localhost:8081`. |
| Error con `btree_gist` o `pgcrypto` al ejecutar el script | Ejecútalo con el usuario `postgres` y comprueba que `SELECT name FROM pg_available_extensions WHERE name IN ('btree_gist','pgcrypto');` devuelva 2 filas. |
| El login rápido no muestra usuarios | El script no se ejecutó en la base `alquiler_canchas`, o la contraseña de conexión es incorrecta. Revisa los mensajes de la terminal. |
| La reserva "por cancelar" de Básquet ya no aparece | Pasaron más de 20 horas desde que ejecutaste el script. Vuelve a ejecutarlo. |
| La web se ve sin tipografías ni iconos | Las fuentes (Google Fonts) y los iconos (Bootstrap Icons) se cargan desde internet. Sin conexión funciona igual, con fuentes del sistema. |
