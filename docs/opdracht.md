# Opdracht — Festival Tracker (oefenproject)

## Achtergrond: het echte schoolproject (vak APT)
Het eindproject is een microservice-backend die later gebruikt wordt door een Flutter-app.
Technische minimumeisen van de docent:

- Minimaal 3 Java Spring Boot microservices + een API Gateway
- Minstens 3 GET- en 2 POST-endpoints op de API Gateway, gebaseerd op de eigen services
- Minstens 1 keer MongoDB en minstens 1 keer een SQL-databank
- Unit- en integratietests
- README.md met beschrijving van thema, microservices en andere componenten (lijst + schema) en uitbreidingen
- Agent Readiness: minstens niveau L2 op elke repository (schaal van https://github.com/kodustech/agent-readiness)
- Docker-container voor elke service en de gateway, automatisch gebouwd door GitHub Actions
- Deployment van alle containers via Docker Compose

## Dit oefenproject: verkleinde versie
Zelfde technieken, maar **2 services** in plaats van 3. Alle code staat in deze ene map (monorepo).

- **Spring Boot 4.x** (gegenereerd met 4.2.0), niet 3.x: 3.5 is sinds 30 juni 2026 end-of-life en start.spring.io levert geen 3.x meer. Daardoor heten de starters anders dan in 3.x (bv. `spring-boot-starter-webmvc` i.p.v. `spring-boot-starter-web`).

- **festival-service** (MySQL): festivals met `id`, `name`, `location`, `startDate` (LocalDate).
  Wordt bij opstart gevuld met testdata (o.a. Tomorrowland, Rock Werchter).
- **review-service** (MongoDB): reviews met `id`, `festivalId`, `author`, `rating` (1–5), `comment`.
- **api-gateway** (Spring Cloud Gateway): de enige toegang van buitenaf.

### Endpoints via de gateway
| Methode | Pad | Doorgestuurd naar |
|---|---|---|
| GET | `/festivals` | festival-service |
| GET | `/festivals/{id}` | festival-service |
| POST | `/festivals` | festival-service |
| GET | `/reviews/festival/{festivalId}` | review-service |
| POST | `/reviews` | review-service |

## Stappen (één per keer, altijd wachten op akkoord)
1. **festival-service** lokaal werkend: entity, repository, service-laag, controller, MySQL in Docker
2. **review-service** lokaal werkend met MongoDB in Docker
3. **Tests**: unit tests (service-laag, Mockito) en integratietests per service
4. **api-gateway** met routes naar beide services
5. **Dockerfile** per component (multi-stage: Maven-build → klein JRE-image)
6. **GitHub Actions**: build → test → image pushen naar Docker Hub
7. **docker-compose.yml**: alle containers + databases, met netwerk, volumes, depends_on en omgevingsvariabelen
8. **README.md** met beschrijving en schema
9. *(optioneel)* rate limiting op de gateway

## Bewust buiten scope
OAuth2/Keycloak, Kubernetes, Prometheus/Grafana. Die komen pas in het eindproject.
