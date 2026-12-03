# AGENTS.md — Festival Tracker (oefenproject)

## Wat dit project is
Een **oefenproject** dat een verkleinde versie is van een schoolproject (vak APT, Thomas More).
Doel: de werkwijze leren voor een microservice-backend in Java Spring Boot, gecontaineriseerd met Docker,
gebouwd met GitHub Actions en gedeployed met Docker Compose.
De volledige opdracht en de scope staan in `docs/opdracht.md`. Lees dat bestand altijd.

## Leesvolgorde bij de start van elke sessie
1. `AGENTS.md` (dit bestand)
2. `docs/opdracht.md`
3. Het bestand met het **hoogste nummer** in `docs/handovers/` (als er een is)

## Werkafspraken
- Werk **één stap tegelijk** (de stappen staan in `docs/opdracht.md`). Begin nooit aan een volgende stap zonder akkoord van de gebruiker.
- Leg bij elk bestand dat je maakt in 1–2 zinnen uit **wat** het doet en **waarom** het zo is opgebouwd. De gebruiker wil alles begrijpen.
- Voeg geen dependencies, services of bestanden toe die niet in de opdracht staan zonder het eerst te vragen.
- Is iets onduidelijk? Stel een vraag in plaats van te gokken.
- Schrijf code en commentaar in het **Engels**, uitleg aan de gebruiker in het **Nederlands**.
- De gebruiker werkt op **Windows** (PowerShell). Geef commando's in PowerShell-syntax.
- **Nooit `git push`** (of iets anders publiceren) zonder uitdrukkelijk akkoord van de gebruiker in dat bericht. Lokaal committen mag wel.

## Technische keuzes (vast)
- Java 21, Spring Boot 4.x, Maven (gebruik de Maven Wrapper `mvnw`)
  - **Waarom 4.x en niet 3.x:** Spring Boot 3.5 is sinds 30 juni 2026 end-of-life (geen OSS-ondersteuning meer) en start.spring.io genereert alleen nog 4.x. Let op de gewijzigde startnamen: `spring-boot-starter-webmvc` i.p.v. `spring-boot-starter-web` en teststarters per module (bv. `spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`). Ook eigenschappen zijn verplaatst: MongoDB gebruikt in 4.x `spring.mongodb.*` i.p.v. `spring.data.mongodb.*`; de oude prefix wordt **stil genegeerd** (je merkt het pas aan een niet-geauthenticeerde verbinding).
- **Scaffold-procedure (vast, geldt voor elke nieuwe service):** genereer met start.spring.io `starter.zip` via `curl.exe` en geef **altijd** `baseDir=<artifactId>` mee, maar **nooit** `bootVersion`. Zonder `bootVersion` kiest Initializr zelf de actuele 4.x-versie; `4.2.0.RELEASE` bestaat niet in Maven Central en geeft "Non-resolvable parent POM". Zonder `baseDir` pakt de zip plat uit in de projectroot en overschrijft hij onder andere de root-`.gitignore`. Voorbeeld:
  ```powershell
  curl.exe -s -o "$env:TEMP\review-service.zip" "https://start.spring.io/starter.zip?type=maven-project&language=java&groupId=be.dries&artifactId=review-service&name=review-service&packageName=be.dries.reviewservice&javaVersion=21&baseDir=review-service&dependencies=web,validation,data-mongodb,lombok"
  Expand-Archive -Path "$env:TEMP\review-service.zip" -DestinationPath .
  ```
- Group id: `be.dries` — package per service: `be.dries.<servicenaam zonder streepje>` (bv. `be.dries.festivalservice`)
- Lombok is toegestaan
- Elke service staat in een eigen submap in de root van dit project
- **Documentatie:** jouw kennis van Spring Boot 4 / Spring Cloud kan verouderd zijn. Gebruik de Context7-MCP om de actuele documentatie op te zoeken voor je configuratie-eigenschappen, starters of API's gebruikt waar je niet 100% zeker van bent.

| Component | Map | Poort | Database |
|---|---|---|---|
| festival-service | `festival-service/` | 8081 | MySQL (`festivaldb`) |
| review-service | `review-service/` | 8082 | MongoDB (`reviewdb`) |
| api-gateway | `api-gateway/` | 8080 | — |
| MySQL (dev-container) | `docker-compose.dev.yml` | **3307** → 3306 | `festivaldb` |
| MongoDB (dev-container) | `docker-compose.dev.yml` | 27017 → 27017 | `reviewdb` |

De dev-MySQL luistert op **host-poort 3307**, niet op 3306: poort 3306 is op deze machine al bezet door de lokale Windows-service `MySQL80`. Binnen het Docker-netwerk blijft de database op 3306 staan, dus in `docker-compose.yml` (stap 7) gebruiken de services `DB_PORT=3306` met de servicenaam als `DB_HOST`. De standaardwaarde in `application.properties` is daarom `DB_PORT:3307` (lokaal draaien vanaf de host) en kan via de omgevingsvariabele worden overschreven.

De dev-MongoDB luistert op de standaardpoort **27017** (die was vrij op deze machine) en heeft een dev-only root-user `review`/`review`, net als de zwakke `festival`/`festival` van MySQL. De root-user staat in de `admin`-database, daarom eindigt de Mongo-URI op `?authSource=admin`; de database `reviewdb` ontstaat pas bij de eerste schrijfactie. Net als bij MySQL worden `MONGO_HOST` en `MONGO_PORT` in stap 7 overschreven met de servicenaam en poort 27017.

## Conventies (gelden voor alle services)

### Lagen en packages
Onder `be.dries.<servicenaam>` staat per laag een eigen package:

- `controller/` — dun, alleen HTTP. `@Valid` op input, `ResponseEntity` terug, 200 voor GET en 201 Created voor POST. Roept nooit rechtstreeks de repository aan.
- `service/` — interface `<X>Service` + implementatie `<X>ServiceImpl`. De controller kent alleen de interface. `@Transactional` staat op de implementatie (alleen bij JPA-services, zie Afspraken).
- `repository/` — Spring Data-interfaces.
- `model/` — entities.
- `dto/` — request- en response-DTO's als Java records.
- `mapper/` — handmatige mapper entity ↔ DTO (geen MapStruct).
- `exception/` — eigen exceptions + `GlobalExceptionHandler` (`@RestControllerAdvice`) met JSON-foutbody.
- `config/` — `DataSeeder` (`CommandLineRunner`) die alleen seedt als de tabel leeg is.

### Afspraken
- De entity verlaat de service-laag nooit; naar buiten gaan alleen DTO's.
- Constructor injection via `@RequiredArgsConstructor` met `private final` velden; geen `@Autowired` op velden.
- Databankinstellingen via omgevingsvariabelen met standaardwaarde, bv. `${DB_HOST:localhost}`.
- JPA: `ddl-auto=update`; testdata via de seeder, die alleen vult als de tabel leeg is.
- **MongoDB-services gebruiken geen `@Transactional`**: MongoDB-transacties vereisen een replica set, en de dev-container is een losse `mongod`. Het is ook niet nodig: elke schrijfactie raakt één document en is op zichzelf al atomair. `@Transactional` zou hier alleen een fout opleveren of de boel onnodig complex maken.
- Foutafhandeling: eigen exceptions + `GlobalExceptionHandler` met een JSON-foutbody.
- Git: na elke afgeronde deeltaak een commit met een duidelijke boodschap.

### Tests
- **Geen enkele test raakt de dev-databank.** Integratietests draaien tegen een echte database in Docker via **Testcontainers**, met dezelfde images als `docker-compose.dev.yml`: `mysql:8.4` en `mongo:8`.
- Elke service heeft één `TestcontainersConfiguration` in `src/test/java`: een `@TestConfiguration(proxyBeanMethods = false)` met de container als `@Bean` + `@ServiceConnection`. Testklassen importeren die met `@Import(TestcontainersConfiguration.class)`.
  - **Waarom een bean en geen `@Container`:** Spring beheert dan de levenscyclus (container start vóór alle andere beans en stopt erna) en de container start **één keer per testrun**, omdat alle testklassen met dezelfde configuratie dezelfde gecachte Spring-context delen.
  - Daarom moeten alle integratietestklassen dezelfde annotaties hebben (`@SpringBootTest` + `@ActiveProfiles("test")` + `@Import(TestcontainersConfiguration.class)`). Wijkt er één af, dan maakt Spring een nieuwe context aan en start de container opnieuw.
- **Testcontainers 2.x:** de containerklassen zitten in `org.testcontainers.mysql` / `org.testcontainers.mongodb`, niet in de verouderde `org.testcontainers.containers`. Bij het `@Bean`-patroon is `testcontainers-junit-jupiter` **niet** nodig.
- Seeders zijn schakelbaar via `app.seed.enabled` (`@ConditionalOnProperty`, standaard `true`): `src/test/resources/application-test.properties` zet ze uit, zodat tests hun eigen data opbouwen.
- **Elke integratietest begint in `@BeforeEach` met `repository.deleteAll()`** en bouwt daarna pas de eigen testdata op. De container en de database worden gedeeld tussen testklassen, dus geen enkele test mag afhangen van wat een andere test heeft achtergelaten.
- `.\mvnw.cmd test` vereist een draaiende Docker (lokaal Docker Desktop; GitHub Actions heeft Docker standaard).
- Unit tests op de service-laag gebruiken Mockito (`@ExtendWith(MockitoExtension.class)`) en starten geen Spring-context.

## Handover
Aan het einde van een sessie gebruikt de gebruiker `/handover`. Dat maakt een nieuw bestand in `docs/handovers/`.
Bij de start van een nieuwe sessie gebruikt de gebruiker `/start`.
