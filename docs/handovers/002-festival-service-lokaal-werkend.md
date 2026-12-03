# Handover 002 — festival-service lokaal werkend

## Doel van deze sessie
Stap 1 van `docs/opdracht.md` afronden: de festival-service (MySQL, poort 8081) echt laten werken — datasource, dev-database in Docker, alle lagen (entity → controller), seed-data en foutafhandeling — en met HTTP-verzoeken bewijzen dat het werkt.

## Wat is gedaan

Database en configuratie:
- `docker-compose.dev.yml` (projectroot) — alleen MySQL: image `mysql:8.4`, database `festivaldb`, user/wachtwoord `festival`/`festival`, root-wachtwoord `root`, named volume `festival-mysql-data`, host-poort **3307** → container 3306, healthcheck via `mysqladmin ping` met de `festival`-user.
- `festival-service/src/main/resources/application.properties` — `server.port=8081`, datasource-URL `jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3307}/${DB_NAME:festivaldb}`, user/password via `${DB_USER:festival}` / `${DB_PASSWORD:festival}`, `spring.jpa.hibernate.ddl-auto=update`, `spring.jpa.open-in-view=false`.

Java-code (allemaal nieuw, onder `festival-service/src/main/java/be/dries/festivalservice/`):
- `model/Festival.java` — entity `festivals` (`id` IDENTITY, `name`, `location`, `startDate` als `LocalDate`, alle drie `nullable = false`), Lombok `@Getter/@Setter/@Builder/@NoArgsConstructor/@AllArgsConstructor`.
- `repository/FestivalRepository.java` — `JpaRepository<Festival, Long>`.
- `dto/FestivalRequest.java` — record met `@NotBlank @Size(max = 255)` op name en location, `@NotNull` op startDate.
- `dto/FestivalResponse.java` — record `id, name, location, startDate`.
- `dto/ErrorResponse.java` — record `timestamp, status, error, message, path, fieldErrors` (map, leeg bij niet-validatiefouten).
- `mapper/FestivalMapper.java` — `@Component`, `toEntity` / `toResponse`.
- `service/FestivalService.java` — interface `findAll`, `findById`, `create`.
- `service/FestivalServiceImpl.java` — `@Transactional(readOnly = true)` op de GET's, `@Transactional` op `create`, gooit `FestivalNotFoundException`.
- `controller/FestivalController.java` — `GET /festivals`, `GET /festivals/{id}`, `POST /festivals` (`@Valid`, 201 Created).
- `exception/FestivalNotFoundException.java` — message bevat de id.
- `exception/GlobalExceptionHandler.java` — `@RestControllerAdvice` met vier handlers: not-found → 404, `MethodArgumentNotValidException` → 400 + fieldErrors, `HttpMessageNotReadableException` → 400, `Exception` (catch-all) → 500 (of de eigen status als de exception `org.springframework.web.ErrorResponse` implementeert). `@Slf4j`; details alleen in de serverlog.
- `config/DataSeeder.java` — `CommandLineRunner`, seedt Tomorrowland (Boom, 2027-07-16), Rock Werchter (Werchter, 2027-07-01) en Pukkelpop (Hasselt, 2027-08-19) alleen als `repository.count() == 0`.

Overig:
- `.gitignore` (projectroot, nieuw) — `.idea/`, `*.iml`, `target/`.
- `festival-service/src/main/resources/ValidationMessages.properties` (nieuw) — Engelse teksten voor `NotBlank`, `NotNull` en `Size`.
- `AGENTS.md` — rij toegevoegd aan de componenttabel: dev-MySQL op host-poort 3307 → 3306, met uitleg waarom.

Commits: `1b81fb7` (datasource + dev compose), `027fa3f` (correcties handover 001), `674482e` (alle lagen + seeder), `4dc7a57` (Engelse validatie + foutafhandeling), `eb21ba1` (@Size-fix).

## Beslissingen en waarom
- **MySQL 8.4 (LTS)** in plaats van 8.0; dev-credentials `festival`/`festival` zijn bewust zwak, het is alleen lokaal.
- **Host-poort 3307**: poort 3306 is op deze Windows-machine bezet door de service `MySQL80`. Binnen Docker blijft de DB op 3306; in stap 7 krijgen de services `DB_HOST=<servicenaam>` en `DB_PORT=3306`. De standaard in `application.properties` is daarom 3307.
- **Healthcheck met credentials** (`mysqladmin ping -h 127.0.0.1 -u festival -p...`): tijdens de initialisatie draait een tijdelijke server zonder TCP, dus `healthy` betekent echt "klaar voor verbindingen". Wordt hergebruikt voor `depends_on: condition: service_healthy` in stap 7.
- **Seeder op `count() == 0`** in plaats van vaste id's of `saveAll` zonder check: herstart voegt niets dubbel toe en door de gebruiker aangemaakte festivals blijven staan.
- **`@Size(max = 255)` op name/location**: gelijk aan de `VARCHAR(255)` die Hibernate maakt. Zonder die annotatie gaf een te lange naam een databasefout → 500, terwijl het een clientfout is.
- **Catch-all die Spring's eigen status respecteert**: een kale `@ExceptionHandler(Exception.class)` vangt ook `NoResourceFoundException` (onbekend pad) en `HttpRequestMethodNotSupportedException`, waardoor 404/405 ineens 500 werden. Daarom: `instanceof org.springframework.web.ErrorResponse` → eigen status teruggeven.
- **Engelse validatieboodschappen via `ValidationMessages.properties`** in plaats van `Locale.setDefault(ENGLISH)`: de user bundle gaat vóór de ingebouwde vertalingen van Hibernate Validator, en omdat er alleen een basisbundel is valt elke locale daarop terug. Geen globale JVM-bijwerking. Nadeel: per annotatie een regel nodig (zie Open vragen).
- **Teststrategie** (stap 3): voorkeur Testcontainers met echte MySQL/MongoDB, geen H2 — beslissing valt in stap 3.

## Problemen en valkuilen
- **`docker compose up` faalde met "ports are not available ... 0.0.0.0:3306"**: lokale Windows-service `MySQL80` luistert al op 3306. Opgelost met host-poort 3307. Controleer met `Get-NetTCPConnection -LocalPort 3306 -State Listen`.
- **`.\mvnw.cmd -B test 2>&1 | Select-Object ...` gaf "Exit code: 1" terwijl de build `BUILD SUCCESS` was**: PowerShell 5.1 behandelt stderr van native commando's als fout in een pipeline. Gebruik `.\mvnw.cmd -B test *> $env:TEMP\mvn.log; $LASTEXITCODE` (is 0 bij succes).
- **Validatiemeldingen waren Nederlands** ("mag niet onbeschreven zijn") omdat de JVM-locale nl-BE is. Opgelost met `ValidationMessages.properties`; in CI (Engelse locale) was het al Engels, dus zonder die fix was de output omgevingsafhankelijk.
- **Naam van 300 tekens gaf 500** (MySQL "Data too long for column 'name'"). Opgelost met `@Size(max = 255)` → nu 400 met `fieldErrors.name`.
- **`mvnw test` schrijft in de dev-database**: `contextLoads` start de echte `DataSeeder` tegen `localhost:3307`, dus de seed-rijen (id 1–3) zijn tijdens de test ontstaan. Testcontainers in stap 3 moet dit oplossen.
- **`docker exec festival-mysql mysql -p...`** eindigt met exitcode 1 door de waarschuwing "Using a password on the command line interface can be insecure" op stderr; de query zelf werkt gewoon.
- **Mockito-waarschuwing** ("self-attaching to enable the inline-mock-maker") bij elke testrun: onschuldig, komt uit de teststarters.
- **PowerShell 5.1 heeft geen `-SkipHttpErrorCheck`**: om een 4xx/5xx-body te lezen moet je `Invoke-WebRequest` in een `try/catch [System.Net.WebException]` zetten en de response-stream lezen (zie het testscript hieronder).

## Huidige toestand
- Stap 1 is klaar: de service start, verbindt met MySQL 8.4, seedt 4 festivals (3 seed + 1 uit een POST-test) en alle drie de endpoints werken inclusief foutafhandeling.
- Container `festival-mysql` draait (healthy) op host-poort 3307. De app zelf draait **niet** op dit moment.
- Git: laatste commit `eb21ba1`; dit handover-bestand is nog niet gecommit.

Starten en testen (PowerShell):
```powershell
cd C:\Users\32498\Desktop\oefenproject
docker compose -f docker-compose.dev.yml up -d
docker compose -f docker-compose.dev.yml ps          # verwacht: Up (healthy), 3307->3306

cd festival-service
.\mvnw.cmd -B test                                  # verwacht: BUILD SUCCESS, exitcode 0

.\mvnw.cmd -B spring-boot:run                       # laat dit venster open; Tomcat op 8081
```

In een tweede venster:
```powershell
Invoke-RestMethod http://localhost:8081/festivals
# verwacht: 4 festivals (Tomorrowland, Rock Werchter, Pukkelpop, Graspop Metal Meeting)

# 404 met JSON-body
try { Invoke-WebRequest http://localhost:8081/festivals/999 -UseBasicParsing } catch {
  $_.Exception.Response.StatusCode.value__; (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd()
}

# 400 met Engelse fieldError
Invoke-WebRequest -Method Post -ContentType 'application/json' `
  -Body '{"name":"","location":"Gent","startDate":"2027-09-01"}' `
  http://localhost:8081/festivals

# 400 bij ongeldige datum
Invoke-WebRequest -Method Post -ContentType 'application/json' `
  -Body '{"name":"Test","location":"Gent","startDate":"2027-13-45"}' `
  http://localhost:8081/festivals

# 201 Created
Invoke-WebRequest -Method Post -ContentType 'application/json' `
  -Body '{"name":"Graspop Metal Meeting","location":"Dessel","startDate":"2027-06-17"}' `
  http://localhost:8081/festivals
```

App stoppen:
```powershell
Get-NetTCPConnection -LocalPort 8081 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

## Volgende stap
Stap 2 uit `docs/opdracht.md`: **review-service** lokaal werkend met MongoDB in Docker.
1. Eerst (zie Open vragen) de validatie-locale structureel op Engels zetten, zodat de review-service niet weer per annotatie regels nodig heeft.
2. `review-service/` scaffold via start.spring.io `starter.zip` (Spring Boot 4.2.0, Java 21, `spring-boot-starter-data-mongodb`, `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, Lombok, teststarters per module). **`bootVersion` weglaten** of `4.2.0` zonder `.RELEASE`; uitpakken in de projectroot met `-DestinationPath .`.
3. Package `be.dries.reviewservice`, poort 8082, database `reviewdb`, Mongo-URI via `${MONGO_HOST:localhost}` / `${MONGO_PORT:27017}` / `${MONGO_DB:reviewdb}` (default poort **27018** als 27017 bezet is — eerst controleren met `Get-NetTCPConnection -LocalPort 27017 -State Listen`).
4. `docker-compose.dev.yml` uitbreiden met een `mongo:8`-service (of de actuele LTS via Context7 controleren), eigen volume, healthcheck (`mongosh --eval "db.adminCommand('ping')"`).
5. Zelfde lagen als de festival-service: entity (`@Document`), repository, service-interface + impl, DTO's, mapper, controller (`GET /reviews/festival/{festivalId}`, `POST /reviews`), `GlobalExceptionHandler`, `DataSeeder` op `count() == 0`.
6. Testen met `Invoke-WebRequest` tegen poort 8082, daarna committen.

## Open vragen
- **Engelse validatieboodschappen zijn nu per annotatie opgelost** in `ValidationMessages.properties`; bij `@Size` moest er al een regel bij. Dat is fragiel. Onderzoek in de volgende sessie via Context7 een aanpak die de locale voor **alle** validatieboodschappen vastzet op Engels (bv. een vaste locale voor de `MessageInterpolator`/`LocalValidatorFactoryBean`), vóór we aan de review-service beginnen.
- **Teststrategie stap 3**: voorkeur is Testcontainers met echte MySQL/MongoDB (geen H2). Definitief beslissen bij de start van stap 3; let op dat Docker dan beschikbaar moet zijn in GitHub Actions.
- **Spring Cloud release train voor stap 4**: welke versie hoort bij Spring Boot 4.2? Opzoeken via Context7/officiële docs wanneer de gateway gebouwd wordt.
- **MongoDB-poort**: 27017 is nog niet gecontroleerd op deze machine; als die bezet is, dezelfde 3307-truc toepassen (andere host-poort, binnen Docker de standaardpoort).
