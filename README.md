# Isleta Ayuda — Backend

## 1. Descripción del proyecto

**Isleta Ayuda** es una aplicación destinada a facilitar el acceso a recursos de ayuda social, empleo y formación para personas vulnerables, especialmente en el barrio de La Isleta, en Las Palmas de Gran Canaria.

El proyecto está dividido en dos partes:

- **Frontend.** React y Vite proporcionan la interfaz web.
- **Backend.** Java y Spring Boot exponen una API REST. Spring Data JPA gestiona la persistencia en MariaDB.

### Repositorios

- **Frontend:** https://github.com/Erik2007-bot/isleta-ayuda-web
- **Backend:** https://github.com/Erik2007-bot/isleta-ayuda-backend

## Documentación del proyecto

| Documento | Contenido |
| --- | --- |
| [Manual de instalación](docs/Manual_Instalacion_Isleta_Ayuda.pdf) | Explica cómo configurar MariaDB, el backend con Spring Boot y el frontend con React. |
| [Manual de usuario](docs/Manual_Usuario_Isleta_Ayuda.pdf) | Explica cómo utilizar la aplicación, buscar recursos, registrarse, acceder al perfil y consultar la ayuda. |

## 2. Funcionalidades implementadas

- **En React.** Catálogo público de recursos activos con búsqueda y filtros, registro, inicio de sesión, consulta del perfil y cambio de nombre.
- **Solo mediante la API.** La cuenta propia puede eliminarse con un JWT válido. La creación, edición y eliminación de recursos y categorías requieren el rol `ADMIN`.

### Conexión entre React y Spring Boot

React usa `/api` como URL base. En desarrollo, Vite reenvía esas peticiones a `http://localhost:8080`. Si el backend está en otro origen, configura `VITE_API_URL` con su URL base, incluido el prefijo `/api`. Spring Boot permite mediante CORS el origen de React indicado en `FRONTEND_ORIGIN`.

El inicio de sesión devuelve un JWT. React lo envía en la cabecera `Authorization: Bearer <token>` al consultar el perfil o cambiar el nombre. Las rutas y los permisos están detallados en [AUTH.md](AUTH.md).

## 3. Modelo de datos

La base de datos de Isleta Ayuda está desarrollada con MariaDB. Su estructura permite almacenar recursos de ayuda, las organizaciones que los ofrecen, sus categorías y los usuarios registrados.

El modelo se ha diseñado mediante tres diagramas: Entidad-Relación, UML de clases y relacional.

### 3.1. Diagrama Entidad-Relación (E/R)

![Diagrama Entidad-Relación](docs/diagramas/modelo-er.png)

En el código actual, cada recurso pertenece a una organización y puede tener cero o varias categorías. Una organización puede ofrecer cero o varios recursos y una categoría puede agrupar cero o varios recursos. En la imagen E/R, queda pendiente cambiar la participación de Recurso en «Se clasifica en» de `(1,N)` a `(0,N)`.

### 3.2. Diagrama UML de clases

![Diagrama UML de clases](docs/diagramas/modelo-uml.png)

Las cuatro entidades Java usan `Integer` para su identificador. En la imagen UML queda pendiente sustituir los cuatro `Long`. `Usuario` es independiente y utiliza la enumeración `Rol` con los valores `USER` y `ADMIN`.

### 3.3. Modelo relacional

![Modelo relacional](docs/diagramas/modelo-relacional.png)

### 3.4. Restricciones y claves

`recurso.id_organizacion` es una clave foránea obligatoria. En `recurso_categoria`, las claves foráneas `id_recurso` e `id_categoria` forman una clave primaria compuesta que impide repetir una asociación. `usuario.email`, `categoria.nombre` y `categoria.slug` tienen restricciones de unicidad.

### 3.5. Diccionario de datos

El siguiente diccionario describe los campos de las tablas de Isleta Ayuda, tomando como referencia el modelo relacional.

**Tabla `organizacion`**

| Campo | Tipo | Descripción |
|---|---|---|
| `id_organizacion` | INT | Clave primaria (PK). |
| `nombre` | VARCHAR(150) | Nombre de la organización. |
| `descripcion` | TEXT | Descripción de la organización. |
| `telefono` | VARCHAR(25) | Teléfono de contacto. |
| `email` | VARCHAR(150) | Correo electrónico. |
| `web` | VARCHAR(255) | Página web. |
| `direccion` | VARCHAR(255) | Dirección de la organización. |

**Tabla `recurso`**

| Campo | Tipo | Descripción |
|---|---|---|
| `id_recurso` | INT | Clave primaria (PK). |
| `nombre` | VARCHAR(150) | Nombre del recurso. |
| `descripcion` | TEXT | Descripción del recurso. |
| `direccion` | VARCHAR(255) | Lugar donde se ofrece. |
| `telefono` | VARCHAR(25) | Teléfono de contacto. |
| `web` | VARCHAR(255) | Página web del recurso. |
| `horario` | VARCHAR(150) | Horario de atención. |
| `activo` | BOOLEAN | Indica si el recurso está activo. |
| `id_organizacion` | INT | Clave foránea (FK) hacia `organizacion`. |

**Tabla `categoria`**

| Campo | Tipo | Descripción |
|---|---|---|
| `id_categoria` | INT | Clave primaria (PK). |
| `nombre` | VARCHAR(100) | Nombre de la categoría. |
| `slug` | VARCHAR(100) | Identificador textual de la categoría. |
| `descripcion` | TEXT | Descripción de la categoría. |

**Tabla `usuario`**

| Campo | Tipo | Descripción |
|---|---|---|
| `id_usuario` | INT | Clave primaria (PK). |
| `nombre` | VARCHAR(100) | Nombre del usuario. |
| `email` | VARCHAR(150) | Correo electrónico único. |
| `password_hash` | VARCHAR(255) | Contraseña almacenada mediante hash. |
| `rol` | VARCHAR(20) | Rol del usuario (`USER` o `ADMIN`). |
| `fecha_registro` | TIMESTAMP | Fecha y hora del registro. |

**Tabla `recurso_categoria`**

| Campo | Tipo | Descripción |
|---|---|---|
| `id_recurso` | INT | FK hacia `recurso`. |
| `id_categoria` | INT | FK hacia `categoria`. |

## 4. Mapeo objeto-relacional (ORM)

Spring Data JPA permite consultar y guardar entidades Java y sus relaciones en MariaDB.

### 4.1. Entidades JPA

Las entidades principales del proyecto son:

| Clase Java | Tabla de MariaDB | Función |
|---|---|---|
| `Usuario` | `usuario` | Almacenar los usuarios registrados y sus datos de autenticación. |
| `Organizacion` | `organizacion` | Representar las entidades que ofrecen recursos de ayuda. |
| `Recurso` | `recurso` | Almacenar los recursos de ayuda disponibles. |
| `Categoria` | `categoria` | Clasificar los recursos según el tipo de ayuda. |

Las entidades utilizan anotaciones como `@Entity`, `@Table`, `@Id` y `@Column` para definir su correspondencia con las tablas y columnas.

### 4.2. Relación entre Recurso y Organizacion

En `Recurso.java` se utiliza `@ManyToOne` para indicar que varios recursos pueden pertenecer a una misma organización.

La anotación `@JoinColumn(name = "id_organizacion")` identifica la clave foránea que conecta ambas tablas.

Además, la relación está marcada como obligatoria mediante `optional = false` y `nullable = false`.

### 4.3. Relación entre Recurso y Categoria

En `Recurso.java`, `@ManyToMany` y `@JoinTable` mapean la asociación mediante `recurso_categoria`. El campo `Set<Categoria>` permite mantener la colección vacía y evita repetir categorías en ella.

## 5. Casos de uso

### CU-01. Consultar recursos de ayuda

**Actor.** Cualquier visitante.

**Precondiciones.** React, el backend y MariaDB están en funcionamiento.

**Flujo.** El visitante abre «Recursos». React solicita `GET /api/recursos`, Spring Boot consulta los recursos activos mediante JPA y la interfaz muestra las tarjetas con su organización y categorías.

**Variantes.** La búsqueda por palabras clave y el filtro por categoría se pueden combinar y se aplican en React sobre los datos recibidos. La interfaz muestra el estado de carga, distingue entre un catálogo vacío y una búsqueda sin coincidencias y ofrece «Volver a intentar» si falla la petición.

**Resultado.** El visitante consulta los recursos disponibles o recibe un mensaje sobre el estado de la consulta. Intervienen `Recurso`, `Categoria` y `Organizacion`.

### Diagrama UML del caso de uso

![Diagrama UML del caso de uso Consultar recursos](docs/diagramas/caso-uso-consultar-recursos.png)

### Otros casos de uso

| Caso de uso | Disponible en | Flujo |
| --- | --- | --- |
| CU-02. Registrarse | React y API | El visitante envía su nombre, correo y contraseña a `POST /api/auth/registro`. El backend crea una cuenta con rol `USER`. |
| CU-03. Iniciar sesión | React y API | El usuario envía el correo y la contraseña a `POST /api/auth/login`. Si son correctos, recibe un JWT válido durante 15 minutos. |
| CU-04. Consultar el perfil | React y API | El usuario autenticado consulta sus datos con `GET /api/auth/me`. |
| CU-05. Modificar el perfil | React y API | El usuario autenticado cambia su nombre con `PUT /api/auth/me/nombre`. |
| CU-06. Eliminar la cuenta propia | API | El usuario autenticado solicita su baja con `DELETE /api/auth/me`. |
| CU-07. Administrar recursos | API, rol `ADMIN` | El administrador crea, edita o elimina recursos en `/api/recursos`. Al crear o editar, indica una organización existente y puede asociar categorías. |
| CU-08. Administrar categorías | API, rol `ADMIN` | El administrador crea, edita o elimina categorías en `/api/categorias`. La API impide borrar las categorías asociadas a recursos. |

## 6. Requisitos y ejecución local

Instala el **JDK 21** y prepara **MariaDB**. La configuración del backend apunta a `jdbc:mariadb://localhost:3307/isleta_ayuda` con el usuario `isleta_app`. Crea la base de datos y concede a ese usuario permisos para trabajar con ella y actualizar su esquema, tal como requiere la configuración de Hibernate (`ddl-auto=update`).

Define estas variables de entorno en la terminal desde la que arranques el backend.

| Variable | Valor |
| --- | --- |
| `DB_PASSWORD` | Contraseña de `isleta_app`. |
| `JWT_SECRET` | Al menos 32 bytes aleatorios codificados en Base64. |
| `FRONTEND_ORIGIN` | Origen exacto de React, por ejemplo `http://localhost:5173`, sin ruta ni barra final. |

Desde la raíz del backend, ejecuta el comando correspondiente a tu sistema.

```powershell
.\mvnw.cmd spring-boot:run
```

```bash
./mvnw spring-boot:run
```

La API queda disponible en `http://localhost:8080/api`. Puedes comprobar la conexión con `curl http://localhost:8080/api/recursos` (`curl.exe` en PowerShell).
