# Informes de Isleta Ayuda en otro equipo

Las evidencias corresponden a pruebas con H2. El correo se recibió en un servidor SMTP local de prueba sin reenvío. Los PDF de ejemplo están en [02-JsReport/H2](02-JsReport/H2). La captura 22 muestra la tabla de la descarga original sin la ruta del perfil de Windows.

## Descargar ambos repositorios

Usa Git, JDK 21 y Node.js 24 con npm. Desde PowerShell en una carpeta nueva, ejecuta una sola vez

```powershell
git clone --branch feature/informes-jsreport https://github.com/Erik2007-bot/isleta-ayuda-backend.git Isleta-Ayuda-Backend
git clone --branch feature/informes-jsreport https://github.com/Erik2007-bot/isleta-ayuda-web.git Isleta-Ayuda/web-dad
```

Abre cada terminal en esa carpeta común. La primera instalación requiere conexión para descargar dependencias y el navegador de Puppeteer.

## 1. jsReport local

```powershell
cd Isleta-Ayuda-Backend/jsreport
npm.cmd ci
npm.cmd start
```

Mantén la terminal abierta. Comprueba [Studio](http://127.0.0.1:5489/studio/templates/iaReport01). La plantilla ya está en el repositorio. La carpeta de ejemplos JsReportApp es opcional.

## 2. Backend

Para comprobar la generación sin MariaDB, ejecuta las pruebas con las variables SMTP sin configurar.

```powershell
cd Isleta-Ayuda-Backend
.\mvnw.cmd "-DprobarJsReport=true" test
```

Los PDF aparecen en `target/informes-h2`. Las pruebas terminan y cierran H2. No dejan una API en ejecución.

Para usar la aplicación con MariaDB, prepara primero una copia local autorizada con el esquema y los datos. Git no incluye la base de datos en ejecución. Consulta el [README del backend](../../README.md) para los parámetros de conexión. En esta terminal configura de forma privada `DB_PASSWORD` y `JWT_SECRET` (al menos 32 bytes aleatorios en Base64). Si cambia la conexión, usa `SPRING_DATASOURCE_URL` y `SPRING_DATASOURCE_USERNAME`. Usa validación del esquema para evitar el valor predeterminado `update`.

```powershell
$env:FRONTEND_ORIGIN = "http://localhost:5173"
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = "validate"
$env:SPRING_SQL_INIT_MODE = "never"
.\mvnw.cmd spring-boot:run
```

Si la validación falla, revisa la copia de la base de datos antes de continuar. El envío externo es opcional. Mantén MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, MAIL_FROM y MAIL_LOCAL_TEST sin definir hasta preparar el proveedor. Nunca guardes credenciales en Git.

## 3. React

```powershell
cd Isleta-Ayuda/web-dad
npm.cmd ci
npm.cmd run dev -- --host localhost --port 5173 --strictPort
```

Abre [Isleta Ayuda](http://localhost:5173), inicia sesión con una cuenta USER o ADMIN y entra en Informes. Vite reenvía las peticiones de la API al puerto 8080. Genera un informe y comprueba la vista previa, la descarga y el CSV. Los informes temporales caducan a los 15 minutos o al reiniciar el backend.
