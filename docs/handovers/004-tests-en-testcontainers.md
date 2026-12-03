# Handover 004 — tests en Testcontainers

## Doel van deze sessie
Stap 3 uit `docs/opdracht.md` afronden: unit tests op de service-laag (Mockito) en integratietests per service, zonder dat testruns nog in de dev-databanken schrijven.

## Wat is gedaan

Testafhankelijkheden en build:
- `festival-service/pom.xml`, `review-service/pom.xml` — test-scope `spring-boot-testcontainers` + `testcontainers-mysql` / `testcontainers-mongodb`; `testcontainers-junit-jupiter` werd toegevoegd en daarna weer verwijderd (niet nodig bij het `@Bean`-patroon). Surefire kreeg een `argLine` met Mockito als Java-agent.
- `festival-service/src/main/java/be/dries/festivalservice/config/DataSeeder.java`, `review-service/src/main/java/be/dries/reviewservice/config/DataSeeder.java` — `@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)`.

Testinfrastructuur:
- `festival-service/src/test/java/be/dries/festivalservice/TestcontainersConfiguration.java` — `@TestConfiguration(proxyBeanMethods = false)` met `MySQLContainer(mysql:8.4)` als `@Bean` + `@ServiceConnection`.
- `review-service/src/test/java/be/dries/reviewservice/TestcontainersConfiguration.java` — idem met `MongoDBContainer(mongo:8)`.
- `festival-service/src/test/resources/application-test.properties`, `review-service/src/test/resources/application-test.properties` — `app.seed.enabled=false`.
- `festival-service/src/test/java/be/dries/festivalservice/FestivalServiceApplicationTests.java`, `review-service/src/test/java/be/dries/reviewservice/ReviewServiceApplicationTests.java` — `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` + `@Import(TestcontainersConfiguration.class)`.

Tests:
- `festival-service/src/test/java/be/dries/festivalservice/service/FestivalServiceImplTest.java` — 5 unit tests.
- `review-service/src/test/java/be/dries/reviewservice/service/ReviewServiceImplTest.java` — 3 unit tests.
- `festival-service/src/test/java/be/dries/festivalservice/controller/FestivalControllerIntegrationTest.java` — 5 integratietests.
- `review-service/src/test/java/be/dries/reviewservice/controller/ReviewControllerIntegrationTest.java` — 5 integratietests.

Documentatie:
- `AGENTS.md` — nieuwe sectie `### Tests` (Testcontainers-conventies, seed-schakelaar, `deleteAll()`-regel, Docker-vereiste).

Commits: `5cf7dcc` (dependencies), `ca21a54` (alle tests tegen Testcontainers), `1528b82` (unit- en integratietests).

## Beslissingen en waarom
- **Echte databases via Testcontainers**, geen H2 of embedded Mongo: dezelfde images als `docker-compose.dev.yml` (`mysql:8.4`, `mongo:8`), dus tests draaien tegen dezelfde versie als dev.
- **Container als `@Bean` in één gedeelde `@TestConfiguration`**, geïmporteerd met `@Import`: Spring beheert de levenscyclus (start vóór alle andere beans, stop erna) en de container start één keer per testrun doordat alle testklassen dezelfde gecachte context delen. Daarom is `testcontainers-junit-jupiter` overbodig.
- **Seeder schakelbaar met `app.seed.enabled`** (`matchIfMissing = true`): dev en Docker veranderen niet, tests bouwen hun eigen data.
- **`application-test.properties` en niet `src/test/resources/application.properties`**: dat laatste zou de hoofd-properties overschaduwen (poort, datasource, locale).
- **Ook `@AutoConfigureMockMvc` op de smoke tests**: zonder identieke configuratie maakt Spring een tweede context aan en start de container opnieuw.
- **Integratietests via `MockMvc`** (controller → validatie → service → mapper → echte database): dekt de hele keten in één test, inclusief foutbody.
- **Unit tests mocken alleen de repository**, de echte mapper wordt gebruikt: de mapper is triviaal en mocken zou alleen de mock testen.
- **`repository.deleteAll()` in elke `@BeforeEach`**: de database wordt gedeeld tussen testklassen, dus geen test mag van een andere afhangen.
- **Mockito als Java-agent in Surefire**: self-attach is verouderd en werkt niet meer op toekomstige JDK's.
- **Request-bodies als tekst in de tests** in plaats van een geïnjecteerde `ObjectMapper`: vermijdt de Jackson 2/3-onzekerheid in Boot 4.

## Problemen en valkuilen
- **Testcontainers 2.x heeft andere packages**: `org.testcontainers.mysql.MySQLContainer` en `org.testcontainers.mongodb.MongoDBContainer`; `org.testcontainers.containers.*` zijn verouderde shims. Boot 4.2 beheert Testcontainers **2.0.5**, JUnit Jupiter **6.1.3** en Mockito **5.24.0** — geen versies in de POM zetten.
- **`@AutoConfigureMockMvc` is verhuisd** naar `org.springframework.boot.webmvc.test.autoconfigure` (module `spring-boot-webmvc-test`). De oude package `org.springframework.boot.test.autoconfigure.web.servlet` bestaat in 4.2 niet meer. `MockMvc` en de builders/matchers blijven in `org.springframework.test.web.servlet` (Framework 7.1).
- **Mockito-waarschuwing over self-attaching** verscheen al zonder één mock, omdat Spring Boots `MockitoTestExecutionListener` Mockito initialiseert. Opgelost met de Surefire-`argLine` (`-javaagent:${settings.localRepository}/org/mockito/mockito-core/${mockito.version}/mockito-core-${mockito.version}.jar -Xshare:off`).
- **`dependency:tree` downloadt alleen POM's**, geen JAR's: `javap` faalde tot na `mvnw test-compile`.
- **`@ServiceConnection` overschrijft `spring.mongodb.uri`** zonder foutmelding. Bewijs uit de driverlog: `hosts=[localhost:64714]` (willekeurige containerpoort, niet 27017) en `credential=null` (geen dev-user).
- **`git push` kon niet**: er is geen remote geconfigureerd (`git remote -v` is leeg).

## Huidige toestand
- Stap 3 is klaar: festival-service 11 tests groen, review-service 9 tests groen.
- Container start 1× en Spring-context 1× per testrun; daarna draait de smoke test in ±0,03 s op de gecachte context.
- Dev-databanken ongewijzigd na alle testruns: **4 festivals, 4 reviews** (3 seed + 1 uit een eerdere POST-test, per databank).
- `festival-mysql` (3307→3306) en `review-mongo` (27017→27017) draaien en zijn healthy. De apps draaien niet.
- Git: branch `master`, laatste commit `1528b82`, **geen remote**.

Testen:
```powershell
cd C:\Users\32498\Desktop\oefenproject
docker compose -f docker-compose.dev.yml up -d      # Testcontainers heeft Docker nodig; de dev-containers hoeven niet, maar moeten wel gezond blijven voor handmatige tests

cd festival-service
.\mvnw.cmd -B test *> $env:TEMP\mvn-festival.log; $LASTEXITCODE   # 0, 11 tests
cd ..\review-service
.\mvnw.cmd -B test *> $env:TEMP\mvn-review.log; $LASTEXITCODE     # 0, 9 tests
```

Dev-databanken tellen (moet 4 en 4 blijven):
```powershell
docker exec festival-mysql mysql -ufestival -pfestival -N -e "SELECT COUNT(*) FROM festivaldb.festivals;"
docker exec review-mongo mongosh -u review -p review --authenticationDatabase admin --quiet --eval "db.getSiblingDB('reviewdb').reviews.countDocuments()"
```

Dev-databanken leegmaken (let op: `down` verwijdert **geen** volumes; alleen `-v` verwijdert de named volumes uit de compose-file én de anonieme volumes):
```powershell
docker compose -f docker-compose.dev.yml down -v
docker compose -f docker-compose.dev.yml up -d
```

## Volgende stap
Stap 4 uit `docs/opdracht.md`: **api-gateway** op poort 8080, met routes `/festivals/**` → festival-service (8081) en `/reviews/**` → review-service (8082).

1. **Eerst onderzoeken via Context7** (niets gokken):
   - Welke **Spring Cloud release train** hoort bij Spring Boot 4.2? (staat nog open sinds handover 003)
   - Is de **WebFlux-** of de **WebMVC-variant** van Spring Cloud Gateway de aanbevolen keuze, en waarom? (Let op: Boot 4 gebruikt `spring-boot-starter-webmvc` in plaats van `spring-boot-starter-web`.)
2. **`AGENTS.md` aanvullen**: de gateway valt buiten de laagconventies (geen controller/service/repository/model) — alleen routingconfiguratie. Vastleggen zodat een volgende sessie geen lagen toevoegt.
3. Daarna scaffolden volgens de vaste Initializr-procedure (`baseDir=api-gateway`, geen `bootVersion`, package `be.dries.apigateway`), routes configureren en lokaal testen met beide services aan.

## Open vragen
- Welke Spring Cloud-versie/train hoort exact bij Boot 4.2, en welke gateway-variant kiezen we? (uitzoeken vóór de scaffold)
- Nemen we optionele stap 9 (rate limiting) mee, of laten we die vervallen?
- Is Docker beschikbaar op de GitHub Actions-runner voor Testcontainers in stap 6? (nog niet geverifieerd; lokaal werkt het)
- Moet er alsnog een remote komen om te pushen? De commits staan alleen lokaal.
