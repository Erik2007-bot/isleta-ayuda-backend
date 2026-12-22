# Informes de Isleta Ayuda en otro equipo

Las primeras pruebas usaron [H2](02-JsReport/H2) y un servidor SMTP local sin reenvío. La prueba final usó MariaDB y Gmail. La [captura de pruebas](05-Pruebas/37_pruebas_finales.png) recoge 124 pruebas Java, 40 de frontend y 7 de Playwright. Las comprobaciones manuales de Gmail se cuentan aparte.

## Demostración en clase

1. Arranca los tres servicios siguiendo las instrucciones de abajo. Usa el puerto 5173. Si está ocupado, comprueba si ya tienes el frontend abierto. El origen configurado en el backend debe coincidir con la URL del navegador.
2. Desde Informes, muestra los [filtros](07-Final-MariaDB/37b_formulario_filtros.png). Pulsa **Generar informe** sin filtros y enseña la [vista previa en React](07-Final-MariaDB/37c_informe_integrado_react.png) antes de descargar el PDF.
3. Explica el [gráfico](07-Final-MariaDB/37d_informe_grafico_estadisticas.png). En la [prueba con MariaDB](07-Final-MariaDB/react_completo.png) había tres recursos y cuatro asignaciones. Orientación laboral y formación pertenece a Empleo y Formación, pero solo suma una vez al total. Los porcentajes pueden sumar más del 100 %.
4. Selecciona **Empleo** y genera de nuevo. Con los datos de la prueba aparecen dos recursos. Añade la organización y el nombre completo del primer recurso para obtener uno. Busca `sin-coincidencias-ia-2026` para mostrar el caso vacío. Los recuentos dependen del catálogo actual.
5. Limpia los filtros, vuelve a generar y descarga PDF y CSV. Compara los nombres y el número de filas del CSV con el listado del PDF.
6. Para una prueba real, usa un destinatario autorizado. **Confirmar envío** envía el mensaje. Distingue la [aceptación por SMTP](07-Final-MariaDB/39_envio_correcto.png) de la [apertura del adjunto en Gmail](07-Final-MariaDB/41_pdf_recibido_gmail.png). Si la red del aula bloquea SMTP, muestra estas evidencias de la ejecución anterior.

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
$env:SPRING_DATASOURCE_HIKARI_READ_ONLY = "true"
.\mvnw.cmd spring-boot:run
```

Si la validación falla, revisa la copia de la base de datos. El modo de lectura está pensado para la demostración con una cuenta existente. Para garantizar que la base no admite escrituras usa un usuario de MariaDB con permisos de solo lectura.

El envío externo es opcional. Para Gmail, antes de arrancar el backend configura en el entorno local `MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`, `MAIL_LOCAL_TEST=false`, la misma cuenta en `MAIL_USERNAME` y `MAIL_FROM` y una contraseña de aplicación en `MAIL_PASSWORD`. Reinicia el backend tras un cambio y genera un informe nuevo. Mantén las claves, las copias SQL y las capturas del buzón fuera de Git.

## 3. React

```powershell
cd Isleta-Ayuda/web-dad
npm.cmd ci
npm.cmd run dev -- --host localhost --port 5173 --strictPort
```

Abre [Isleta Ayuda](http://localhost:5173), inicia sesión con una cuenta USER o ADMIN y entra en Informes. Vite reenvía las peticiones de la API al puerto 8080. Genera un informe y comprueba la vista previa, la descarga y el CSV. Los informes temporales caducan a los 15 minutos o al reiniciar el backend.
