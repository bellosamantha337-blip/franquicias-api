# API de Franquicias

[![CI](https://github.com/bellosamantha337-blip/franquicias-api/actions/workflows/ci.yml/badge.svg)](https://github.com/bellosamantha337-blip/franquicias-api/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F?logo=springboot&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-Atlas-47A248?logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-ready-2496ED?logo=docker&logoColor=white)
![Terraform](https://img.shields.io/badge/Terraform-IaC-7B42BC?logo=terraform&logoColor=white)

API REST para administrar franquicias, sus sucursales y los productos de cada sucursal.
Está construida con Spring Boot 3 sobre WebFlux (programación reactiva y funcional) y usa MongoDB como base de datos.

> **Demo desplegada:** https://franquicias-api-j208.onrender.com/api/v1/franchises
>
> La API corre en Render y la base de datos en MongoDB Atlas. Como está en el plan gratuito, la primera petición puede tardar unos 50 segundos mientras el servicio se activa.

## Contenido

- [Stack](#stack)
- [Arquitectura](#arquitectura)
- [Endpoints](#endpoints)
- [Cómo correrlo en local](#cómo-correrlo-en-local)
- [Pruebas](#pruebas)
- [Ejemplo de uso con curl](#ejemplo-de-uso-con-curl)
- [Infraestructura como código (MongoDB Atlas)](#infraestructura-como-código-mongodb-atlas)
- [Despliegue en la nube](#despliegue-en-la-nube)
- [Flujo de trabajo con Git](#flujo-de-trabajo-con-git)

## Stack

- Java 21
- Spring Boot 3.4 (WebFlux con endpoints funcionales, Spring Data MongoDB Reactive, Bean Validation, Actuator)
- MongoDB 7 (local con Docker o MongoDB Atlas en la nube)
- JUnit 5, Mockito, Reactor Test y Testcontainers
- Docker y Docker Compose
- Terraform para aprovisionar MongoDB Atlas
- GitHub Actions para compilar y correr pruebas en cada push / PR

## Arquitectura

El proyecto sigue una arquitectura hexagonal sencilla, separada por paquetes:

```
com.franquicias.api
├── domain            -> modelo y reglas de negocio, sin dependencias de Spring
│   ├── model         -> Franchise, Branch, Product (records inmutables)
│   ├── exception     -> errores de negocio
│   └── port          -> contratos que implementa la infraestructura (FranchiseRepository, IdGenerator)
├── application       -> casos de uso (FranchiseUseCase)
└── infrastructure
    ├── persistence   -> adaptador de MongoDB
    └── web           -> router, handler, DTOs y manejo global de errores
```

Algunas decisiones que vale la pena explicar:

- **Franquicia como agregado.** Una franquicia se guarda como un solo documento en MongoDB con sus sucursales y productos embebidos. Las consultas que pide la prueba (por ejemplo, el producto con más stock por sucursal) se resuelven leyendo un único documento, sin joins.
- **Modelo inmutable.** `Franchise`, `Branch` y `Product` son records. Cada operación devuelve una copia nueva, y las validaciones (nombres obligatorios, nombres únicos dentro de su contenedor, stock no negativo) viven en el dominio.
- **Concurrencia optimista.** El documento lleva un campo `@Version`. Si dos peticiones modifican la misma franquicia al mismo tiempo, la segunda falla al guardar y el caso de uso la reintenta (hasta 3 veces) sobre el estado más reciente. Si se agotan los reintentos se responde `409`.
- **Endpoints funcionales.** Se usa `RouterFunction` + `HandlerFunction` en lugar de controladores anotados. Todo el flujo es no bloqueante, desde el handler hasta el driver reactivo de MongoDB.
- **Errores consistentes.** Un `ErrorWebExceptionHandler` convierte las excepciones a un JSON con el mismo formato en toda la API.

## Endpoints

Base: `/api/v1/franchises`

| Método | Ruta | Descripción | Respuesta |
|---|---|---|---|
| POST | `/api/v1/franchises` | Crear franquicia | 201 |
| GET | `/api/v1/franchises` | Listar franquicias | 200 |
| GET | `/api/v1/franchises/{franchiseId}` | Consultar una franquicia | 200 |
| PATCH | `/api/v1/franchises/{franchiseId}/name` | Actualizar nombre de la franquicia | 200 |
| POST | `/api/v1/franchises/{franchiseId}/branches` | Agregar sucursal | 201 |
| PATCH | `/api/v1/franchises/{franchiseId}/branches/{branchId}/name` | Actualizar nombre de la sucursal | 200 |
| POST | `/api/v1/franchises/{franchiseId}/branches/{branchId}/products` | Agregar producto a la sucursal | 201 |
| DELETE | `/api/v1/franchises/{franchiseId}/branches/{branchId}/products/{productId}` | Eliminar producto | 204 |
| PATCH | `/api/v1/franchises/{franchiseId}/branches/{branchId}/products/{productId}/stock` | Modificar stock | 200 |
| PATCH | `/api/v1/franchises/{franchiseId}/branches/{branchId}/products/{productId}/name` | Actualizar nombre del producto | 200 |
| GET | `/api/v1/franchises/{franchiseId}/top-stock-products` | Producto con más stock de cada sucursal | 200 |

Cuerpos de petición:

```json
// crear franquicia / sucursal, o actualizar cualquier nombre
{ "name": "Frisby" }

// crear producto
{ "name": "Pollo apanado", "stock": 25 }

// modificar stock
{ "stock": 40 }
```

Respuesta de `top-stock-products`:

```json
[
  { "branchId": "8b1f...", "branchName": "Centro", "productId": "c2a9...", "productName": "Papas", "stock": 50 },
  { "branchId": "41d7...", "branchName": "Norte",  "productId": "e0b3...", "productName": "Gaseosa", "stock": 25 }
]
```

Notas sobre este endpoint: las sucursales sin productos no aparecen en el resultado y, si dos productos de una sucursal tienen el mismo stock, se devuelve el primero en orden alfabético.

Formato de error:

```json
{
  "timestamp": "2026-12-09T15:20:11.532Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Invalid request",
  "path": "/api/v1/franchises",
  "details": ["name is required"]
}
```

| Código | Cuándo |
|---|---|
| 400 | Cuerpo vacío o mal formado, nombre vacío, stock negativo |
| 404 | La franquicia, sucursal o producto no existe |
| 409 | Nombre duplicado (franquicia a nivel global, sucursal dentro de la franquicia, producto dentro de la sucursal) o conflicto de concurrencia |

## Cómo correrlo en local

### Opción 1: Docker Compose (recomendada)

Solo se necesita Docker. Levanta MongoDB y la API:

```bash
docker compose up --build
```

La API queda en `http://localhost:8080`. Para verificar que esté arriba:

```bash
curl http://localhost:8080/actuator/health
```

Para detener todo: `docker compose down` (agregar `-v` si también se quiere borrar el volumen de datos).

### Opción 2: Maven

Requisitos: JDK 21, Maven 3.9+ y un MongoDB accesible.

```bash
# MongoDB local con Docker, si no se tiene uno instalado
docker run -d --name mongo -p 27017:27017 mongo:7.0

mvn spring-boot:run
```

Por defecto la aplicación se conecta a `mongodb://localhost:27017/franquicias`. Para usar otra base de datos (por ejemplo Atlas) se define la variable `MONGODB_URI`:

```bash
export MONGODB_URI="mongodb+srv://usuario:clave@cluster.xxxxx.mongodb.net/franquicias"
mvn spring-boot:run
```

| Variable | Default | Descripción |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/franquicias` | Conexión a MongoDB |
| `PORT` | `8080` | Puerto HTTP |

## Pruebas

```bash
mvn verify
```

- `FranchiseTest`: reglas del dominio.
- `FranchiseUseCaseTest`: casos de uso con el repositorio simulado (Mockito + StepVerifier), incluido el reintento por concurrencia.
- `FranchiseRouterTest`: rutas, códigos HTTP, validaciones y formato de errores con `WebTestClient`.
- `FranchiseApiIntegrationTest`: flujo completo contra un MongoDB real con Testcontainers. Si la máquina no tiene Docker esta prueba se omite automáticamente.

El reporte de cobertura de JaCoCo queda en `target/site/jacoco/index.html`.

## Ejemplo de uso con curl

```bash
BASE=http://localhost:8080/api/v1/franchises

# 1. Crear franquicia
curl -s -X POST $BASE -H "Content-Type: application/json" -d '{"name":"Frisby"}'
# guardar el id de la respuesta
FID=<franchiseId>

# 2. Agregar sucursales
curl -s -X POST $BASE/$FID/branches -H "Content-Type: application/json" -d '{"name":"Centro"}'
BID=<branchId>

# 3. Agregar productos
curl -s -X POST $BASE/$FID/branches/$BID/products -H "Content-Type: application/json" -d '{"name":"Pollo apanado","stock":25}'
PID=<productId>

# 4. Modificar stock
curl -s -X PATCH $BASE/$FID/branches/$BID/products/$PID/stock -H "Content-Type: application/json" -d '{"stock":60}'

# 5. Producto con más stock por sucursal
curl -s $BASE/$FID/top-stock-products

# 6. Eliminar producto
curl -s -X DELETE $BASE/$FID/branches/$BID/products/$PID -i
```

También está el archivo `docs/requests.http` con todas las peticiones, para ejecutarlas desde IntelliJ o VS Code (extensión REST Client).

## Infraestructura como código (MongoDB Atlas)

En `infra/terraform` está la definición para crear en MongoDB Atlas:

- un proyecto,
- un cluster M0 (capa gratuita, sobre AWS),
- un usuario de base de datos con rol `readWrite` sobre la base `franquicias`,
- la regla de acceso por IP.

Pasos:

1. Crear una API key de organización en Atlas (Organization Access Manager → API Keys) con rol *Organization Project Creator*.
2. Copiar el archivo de variables y completarlo:

   ```bash
   cd infra/terraform
   cp terraform.tfvars.example terraform.tfvars
   ```

3. Aprovisionar:

   ```bash
   terraform init
   terraform plan
   terraform apply
   ```

4. Obtener la URI y usarla en la aplicación:

   ```bash
   export MONGODB_URI=$(terraform output -raw mongodb_uri)
   ```

Para eliminar los recursos: `terraform destroy`.

> `terraform.tfvars` y el estado de Terraform están en el `.gitignore` porque contienen credenciales.

## Despliegue en la nube

La versión actual está desplegada así:

| Componente | Servicio |
|---|---|
| API | Render (Web Service con el `Dockerfile` del repositorio, región US East) |
| Base de datos | MongoDB Atlas (cluster M0 en AWS us-east-1) |

Configuración usada en Render:

- Runtime: Docker, rama `main`, con auto-deploy en cada commit.
- Variable de entorno `MONGODB_URI` con la cadena de conexión de Atlas. Render define `PORT` y la aplicación la toma automáticamente.
- Health check en `/actuator/health`.

En Atlas el acceso por IP está abierto (`0.0.0.0/0`) porque el plan gratuito de Render no tiene IP fija. La base sigue protegida con usuario y contraseña. En un entorno productivo se restringiría a IPs fijas o a una conexión privada (VPC peering / Private Endpoint).

La imagen Docker no depende de ningún proveedor, así que también puede desplegarse en otros servicios de contenedores (AWS App Runner, Azure Container Apps, Google Cloud Run). Ejemplo con AWS App Runner:

```bash
# construir y publicar la imagen en ECR
aws ecr create-repository --repository-name franquicias-api
aws ecr get-login-password | docker login --username AWS --password-stdin <account>.dkr.ecr.<region>.amazonaws.com
docker build -t <account>.dkr.ecr.<region>.amazonaws.com/franquicias-api:latest .
docker push <account>.dkr.ecr.<region>.amazonaws.com/franquicias-api:latest
```

Luego, en App Runner, se crea el servicio a partir de esa imagen con puerto `8080`, health check en `/actuator/health` y la variable de entorno `MONGODB_URI`.

## Flujo de trabajo con Git

- `main`: versión estable.
- `develop`: integración.
- `feature/*`: una rama por funcionalidad, integrada a `develop` mediante pull request.

Los commits siguen el formato de [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `test:`, `docs:`, `chore:`). En cada push y pull request GitHub Actions compila el proyecto, ejecuta las pruebas y construye la imagen Docker.
