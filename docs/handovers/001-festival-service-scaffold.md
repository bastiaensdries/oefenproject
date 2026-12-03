# Handover 001 — festival-service scaffold

## Doel van deze sessie
Stap 1 van `docs/opdracht.md` opstarten: de festival-service (MySQL, poort 8081) als Spring Boot-project opzetten, met de gelaagde architectuur en conventies vastgelegd in `AGENTS.md`.

## Wat is gedaan
- `AGENTS.md` — sectie **Conventies** toegevoegd (lagen/packages, DTO's naar buiten, constructor injection, env-vars met standaardwaarde, `ddl-auto=update` + seeder, `GlobalExceptionHandler`, commit per deeltaak). Daarna Spring Boot 3.x vervangen door **4.x** met reden.
- `docs/opdracht.md` — regel toegevoegd dat het project Spring Boot 4.x gebruikt (gegenereerd met 4.2.0) en waarom.
- `festival-service/` — volledige Initializr-scaffold:
  - `pom.xml` (parent `org.springframework.boot:spring-boot-starter-parent:4.2.0`, Java 21, starters: `data-jpa`, `validation`, `webmvc`, `mysql-connector-j`, `lombok`, teststarters per module)
  - `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties` (Maven 3.10.2)
  - `src/main/java/be/dries/festivalservice/FestivalServiceApplication.java`
  - `src/main/resources/application.properties` (bevat alleen `spring.application.name`)
  - `src/test/java/be/dries/festivalservice/FestivalServiceApplicationTests.java` (`contextLoads`)
  - `.gitignore`, `.gitattributes` (let op: `.gitignore` negeert ook `HELP.md`, dus dat bestand is bewust niet gecommit)

Commits: `c70543b` (conventies), `7aaa087` (Boot 4.x), `a8490fa` (scaffold).

## Beslissingen en waarom
- **Spring Boot 4.2.0 i.p.v. 3.x.** 3.5 is sinds 30 juni 2026 end-of-life en start.spring.io accepteert alleen `bootVersion >= 4.0.0` (3.5.9 geeft HTTP 400). Gevolg: starters heten anders (`spring-boot-starter-webmvc` i.p.v. `-web`, teststarters per module zoals `spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`).
- **Scaffold via start.spring.io `starter.zip`** (PowerShell + `curl.exe`), niet handmatig; daarna alleen de parent-versie gecorrigeerd.
- **DTO's, geen entity naar buiten:** `FestivalRequest` (bean validation) en `FestivalResponse` als records; handmatige mapper, geen MapStruct.
- **Foutafhandeling:** eigen exceptions + `GlobalExceptionHandler` (`@RestControllerAdvice`) met JSON-body.
- **Database lokaal:** `docker-compose.dev.yml` met alleen MySQL, naast de volledige compose van stap 7.
- **JPA:** `ddl-auto=update`; `DataSeeder` (`CommandLineRunner`) vult alleen als de tabel leeg is.
- **Git:** commit na elke afgeronde deeltaak.

## Problemen en valkuilen
- **`https://start.spring.io/starter.pom` bestaat niet meer** → 404. Gebruik `starter.zip` en pak die uit.
- **Zelf `bootVersion=4.2.0.RELEASE` meegegeven aan Initializr** → die waarde kwam zo in de `pom.xml`, maar in Maven Central heet de versie `4.2.0` → build faalde met "Non-resolvable parent POM". Oorzaak lag bij ons commando, niet bij Initializr. Bij de volgende services: laat `bootVersion` weg (dan kiest Initializr zelf de juiste standaardversie) of gebruik `4.2.0` zonder `.RELEASE`.
- **`Invoke-WebRequest` gaf vage fouten** (o.a. NonInteractive prompt). `curl.exe` werkt wel; gebruik dat voor de downloads.
- **Zip uitpakken:** de zip bevat al een map met de naam van het artifact (`festival-service/`). Pak dus uit in de projectroot (`-DestinationPath .`), niet in `.\festival-service`, anders krijg je `festival-service\festival-service\`.
- Spring Boot 4 brengt Jackson 3 en Spring Framework 7; lesstof/tutorials over Boot 3 kunnen afwijken.

## Huidige toestand
- Alleen de festival-service-scaffold bestaat; `review-service/` en `api-gateway/` nog niet.
- De build slaagt, maar de app kan nog **niet starten**: er is geen datasource-configuratie, dus Boot stopt met "Failed to configure a DataSource". De contexttest is daarom ook nog niet gedraaid.
- Controleren:
  ```powershell
  cd C:\Users\32498\Desktop\oefenproject\festival-service
  .\mvnw.cmd -B -DskipTests package
  ```
  Verwacht: `BUILD SUCCESS` en `target\festival-service-0.0.1-SNAPSHOT.jar`.
- Git: `git log --oneline` toont de drie commits hierboven; `AGENTS.md` en `opencode.json` hebben op het moment van deze handover nog niet-gecommitte wijzigingen (Context7-regel in `AGENTS.md`).

## Volgende stap
Deeltaak 2 van stap 1 (festival-service lokaal werkend):
1. `festival-service/src/main/resources/application.properties` vullen:
   `spring.application.name=festival-service`, `server.port=8081`,
   `spring.datasource.url=jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:festivaldb}`,
   `spring.datasource.username=${DB_USER:festival}`, `spring.datasource.password=${DB_PASSWORD:festival}`,
   `spring.jpa.hibernate.ddl-auto=update`, `spring.jpa.open-in-view=false`.
2. `docker-compose.dev.yml` in de projectroot met alleen MySQL (database `festivaldb`, user/wachtwoord `festival`, poort 3306, named volume).
3. Starten en testen:
   ```powershell
   cd C:\Users\32498\Desktop\oefenproject
   docker compose -f docker-compose.dev.yml up -d
   cd festival-service
   .\mvnw.cmd test
   ```
4. Committen. Daarna de lagen bouwen (entity, repository, service-interface + impl, mapper, DTO's, controller, exception handler, `DataSeeder`) en met `curl`/`Invoke-RestMethod` tegen poort 8081 verifiëren.

## Open vragen
- MySQL-image: `mysql:8.4` (LTS) of `mysql:8.0`? En moeten de dev-credentials `festival`/`festival` blijven of iets anders?
- Moet de dev-compose een healthcheck krijgen (handig voor `depends_on: condition: service_healthy` in stap 7)?
- Teststrategie voor stap 3: Testcontainers of een andere aanpak (H2 / embedded MongoDB)? Nu nog niet besloten.
- Voor stap 4: welke Spring Cloud release train hoort bij Boot 4.2 (2026.x)? Bij het bouwen van de gateway controleren via Context7/officiële docs.
