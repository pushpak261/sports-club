# SportsHub — Sports E-commerce Application

A full-stack sports commerce project with a Java/Spring Boot backend and React frontend. This repository contains the application source, build configuration and deployment manifests.

## Features

- Account registration and authentication using Spring Security and JWT components.
- Product and category management, customer addresses and order workflows.
- Layered REST API with controllers, DTOs, services, repositories and centralized exception handling.
- MySQL persistence through Spring Data JPA.
- React frontend with routing and PayPal UI dependencies.
- Docker configuration and Render deployment manifest. Caffeine caching and Spring Boot Actuator dependencies are included.

## Architecture

```mermaid
flowchart LR
  UI[React client] --> API[Spring Boot REST API]
  API --> S[Service layer]
  S --> R[Spring Data repositories]
  R --> DB[(MySQL)]
```

## Repository structure

| Path | Purpose |
| --- | --- |
| `src/main/java/com/ecommerce/sportshub/` | Backend API, services, security, persistence and configuration |
| `src/main/resources/` | Application configuration and SQL resources |
| `src/test/` | Backend test sources |
| `client/` | React frontend |
| `pom.xml` | Maven build and backend dependencies |
| `Dockerfile`, `render.yaml` | Container and deployment configuration |

## Getting started locally

Prerequisites: Java 21, a compatible Node.js/npm installation, and a local MySQL database.

```bash
git clone https://github.com/pushpak261/sports-club-deployed.git
cd sports-club-deployed
```

Configure database connectivity and application authentication settings for your own local environment before starting the API. Do not commit real credentials or reuse production secrets.

Start the backend using the Maven wrapper:

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd spring-boot:run`.

In another terminal, install and start the frontend:

```bash
cd client
npm ci
npm start
```

Check the client API configuration points to your local backend. Deployment manifests are included, but the current availability of a hosted instance is not asserted here.

## Related project material

[Project overview and demonstration](https://github.com/pushpak261/sports-club-v2).

## Author

Pushpak Rajendra Pandharpatte · [GitHub](https://github.com/pushpak261)
