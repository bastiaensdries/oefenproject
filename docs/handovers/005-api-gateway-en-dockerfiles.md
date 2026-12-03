# Handover 005 — api-gateway en Dockerfiles

## Doel van deze sessie
Stap 4 (api-gateway met routes naar beide services) en stap 5 (een multi-stage Dockerfile per component, met actuator-health) uit `docs/opdracht.md` afronden. Handover 004 stopte na stap 3.

## Wat is gedaan

### Stap 4 — api-gateway
- `api-gateway/` — gegenereerd met start.spring.io (`baseDir=api-gateway`, **geen** `bootVersion`, dependency `cloud-gateway`). Resultaat: parent Boot **4.2.0**, `spring-cloud.version=2026.0.0`, `spring-cloud-starter-gateway-server-webmvc`. Bevat `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `.gitignore`, `.gitattributes`, `src/main/java/be/dries/apigateway/ApiGatewayApplication.java`, `src/test/java/be/dries/apigateway/ApiGatewayApplicationTests.java`. `HELP.md` bestaat op schijf maar wordt door de root-`.gitignore` genegeerd.
- `api-gateway/pom.xml` — Surefire-`argLine` met Mockito als Java-agent (zelfde als de andere services) en `org.wiremock:wiremock-standalone:3.13.2` in test-scope.
- `api-gateway/src/main/resources/application.properties` — `server.port=8080`, twee routes onder `spring.cloud.gateway.server.webmvc.routes[i]`:
  - `festival-service` → `${FESTIVAL_SERVICE_URL:http://localhost:8081}`, `Path=/festivals,/festivals/**`
  - `review-service` → `${REVIEW_SERVICE_URL:http://localhost:8082}`, `Path=/reviews,/reviews/**`
- `api-gateway/src/test/java/be/dries/apigateway/routing/GatewayRoutingIntegrationTest.java` — 6 tests met WireMock: GET `/festivals`, GET `/festivals/1`, POST `/festivals`, GET `/reviews/festival/1`, POST `/reviews`, en `/unknown` → 404 zonder doorgestuurd request. Elke test controleert ook dat de andere stub 0 requests kreeg.
- `AGENTS.md` — sectie `## api-gateway (uitzondering op de laagconventies)` en een regel over de WireMock-routetest in `### Tests`.

### Stap 5 — Dockerfiles + actuator
- `festival-service/pom.xml`, `review-service/pom.xml`, `api-gateway/pom.xml` — `spring-boot-starter-actuator` toegevoegd.
- `festival-service/src/main/resources/application.properties`, `review-service/.../application.properties`, `api-gateway/.../application.properties` — `management.endpoints.web.exposure.include=health` en `management.endpoint.health.show-details=never` (expliciet, ook al is dat de default).
- `festival-service/Dockerfile`, `review-service/Dockerfile`, `api-gateway/Dockerfile` — build-stage `eclipse-temurin:21-jdk` met de wrapper, runtime-stage `eclipse-temurin:21-jre`, eigen gebruiker `app`, `EXPOSE` 8081 / 8082 / 8080.
- `festival-service/.dockerignore`, `review-service/.dockerignore`, `api-gateway/.dockerignore` — `target/`, `.idea/`, `*.iml`, `.git/`, `.gitignore`, `mvnw.cmd`, `HELP.md`.
- `AGENTS.md` — sectie `## Containers (Dockerfiles)`.

Commits: `ae5aca4` (AGENTS.md gateway), `81b3605` (scaffold + routes), `47172e8` (routetest), `abae1ef` (actuator), `b84d453` (Dockerfiles), `b0a2509` (AGENTS.md containers).

## Beslissingen en waarom
- **WebMVC-gateway, niet WebFlux**: de andere services zijn ook Spring MVC en voor vijf routes levert non-blocking niets op. Initializr-id `cloud-gateway` levert `spring-cloud-starter-gateway-server-webmvc`.
- **Spring Cloud 2026.0.0 (Paddington)**: dat is de release train die bij Boot 4.2.0 hoort; Initializr zet die zelf in `spring-cloud.version`.
- **Property-prefix `spring.cloud.gateway.server.webmvc.routes`**: het 4.x-prefix `spring.cloud.gateway.routes` bestaat in 5.x niet meer en wordt **stil genegeerd** (je ziet alleen 404's).
- **Geen service discovery**: de `uri` is een gewone `http://`-URI uit een omgevingsvariabele met lokale default, zodat stap 7 alleen de hostnaam hoeft te wisselen naar de servicenaam.
- **Geen `StripPrefix`/`RewritePath`**: de services serveren `/festivals` en `/reviews` zelf al.
- **Routetest tegen de echte gateway op een random poort met WireMock-stubs**: de stubs worden via `@DynamicPropertySource` op `FESTIVAL_SERVICE_URL`/`REVIEW_SERVICE_URL` gezet, zodat de routeconfiguratie zelf getest wordt. De stubs starten in een **statische initializer**, want `@DynamicPropertySource` draait al tijdens het aanmaken van de context; in `@BeforeAll` zouden de poorten nog onbekend zijn.
- **WireMock-versie gepind**: Spring Boot 4.2 beheert WireMock **niet** in zijn BOM (gecontroleerd in `spring-boot-dependencies-4.2.0.pom`). `wiremock-standalone` is shaded, dus geen conflict met de Jetty/Jackson-versies van de gateway.
- **`-DskipTests` in de image-build**: tests draaien in de pipeline (stap 6) en Testcontainers kan binnen een `docker build` geen Docker starten. `-DskipTests` slaat alleen het runnen over, niet het compileren — daarom staat `src/test` **niet** in `.dockerignore`.
- **`chmod +x mvnw` in de Dockerfile**: Windows bewaart de executable-bit niet.
- **`target/*.jar`**: matcht alleen de fat jar; het `.jar.original`-bestand eindigt niet op `.jar`.
- **Basis-image `eclipse-temurin:21-jre` en niet alpine**: de Ubuntu-variant (456.7 MB) bevat `curl`, `wget`, `useradd` en `groupadd`, dus geen extra `apt-get`-laag nodig voor de healthcheck. Alpine is 296 MB maar heeft alleen `wget`.
- **Lokale tags `:local`**: de Docker Hub-namen komen pas in stap 6.

## Problemen en valkuilen
- **Eerste request naar de gateway gaf 500** (`UnsupportedOperationException` → `ReadOnlyHttpHeaders.remove` in `ProxyExchangeHandlerFunction.handle`, regel 112). Oorzaak: de request kwam binnen terwijl Tomcat al luisterde maar de context nog niet klaar was (0,6 s vóór `Started ApiGatewayApplication`). Geen configuratiefout: daarna 20 requests op rij 200. Wacht bij handmatig testen op de regel `Started ApiGatewayApplication`; in stap 7 lost een healthcheck dit op.
- **PowerShell-quoting breekt JSON in `curl.exe -d`**: `-d '{\"name\":...}'` stuurt letterlijke backslashes en de service antwoordt 400 "Malformed JSON request". Oplossing: body naar een bestand schrijven en `--data-binary "@$env:TEMP\x.json"` gebruiken.
- **`Invoke-WebRequest` faalt** in deze niet-interactieve PowerShell ("Read and Prompt functionality is not available"). Gebruik `curl.exe`.
- **PowerShell 5.1 kent geen `||`** op de commandoregel: `The token '||' is not a valid statement separator`. Zet zulke logica in een `sh -c`-string of vermijd het.
- **PowerShell strips dubbele quotes** bij het doorgeven aan een native commando, dus `sh -c 'printf "%s" "$(command -v javac)"'` werd verminkt. Oplossing: geen quotes in het `sh`-script, of een scriptbestand gebruiken.
- **`docker run <image> sh -c '...'` start de app**: de `ENTRYPOINT ["java","-jar",...]` neemt de argumenten over. Gebruik `docker run --entrypoint sh <image> -c '...'`.
- **Inline text blocks in een testmethode-aanroep**: haakjes tellen ging twee keer fout (`';' expected`, daarna `')' or ',' expected`). Opgelost door de JSON-bodies als constanten boven in de testklasse te zetten.
- **Mockito self-attach-waarschuwing** verscheen ook in de gateway (Spring Boots `MockitoTestExecutionListener` initialiseert Mockito). Opgelost met dezelfde Surefire-`argLine` als de andere services.

## Huidige toestand
- Stap 1 t/m 5 zijn klaar. Tests: **festival-service 11, review-service 9, api-gateway 7** — allemaal groen.
- Images gebouwd en gecontroleerd:

  | Image | Totaal | gedeelde basis | jar-laag |
  |---|---|---|---|
  | `festival-service:local` | 564 MB | 456.8 MB | 56.7 MB |
  | `review-service:local` | 517 MB | 456.8 MB | 31.8 MB |
  | `api-gateway:local` | 518 MB | 456.8 MB | 32.5 MB |

- Bewijs dat de runtime-stage `21-jre` is: de eerste 6 `RootFS.Layers` van elk image zijn identiek aan die van `eclipse-temurin:21-jre`, en `/opt/java/openjdk/bin` bevat geen `javac`. De container draait als gebruiker `app` (uid 999).
- De 456.7 MB basis = 117 MB Ubuntu 26.04 + 58.1 MB `apt-get`-laag + 166 MB Temurin JRE (±341 MB gecomprimeerd; `docker history` toont gecomprimeerd, `docker images`/`inspect .Size` uitgepakt).
- `/actuator/health` gaf in alle drie de containers `200` met `{"groups":["liveness","readiness"],"status":"UP"}`; review-service serveerde via de container ook `GET /reviews/festival/1` → 200.
- Dev-databanken staan op **4 festivals / 4 reviews**; `festival-mysql` (3307→3306) en `review-mongo` (27017) draaien en zijn healthy. De apps draaien niet. De testcontainers zijn opgeruimd.
- Git: branch `master`, laatste commit `b0a2509`, **geen remote**.

Dev-databanken starten:
```powershell
cd C:\Users\32498\Desktop\oefenproject
docker compose -f docker-compose.dev.yml up -d
```

Services lokaal starten (elk in een eigen PowerShell-venster, wacht op `Started ...Application`):
```powershell
cd C:\Users\32498\Desktop\oefenproject\festival-service; .\mvnw.cmd -B spring-boot:run
cd C:\Users\32498\Desktop\oefenproject\review-service; .\mvnw.cmd -B spring-boot:run
cd C:\Users\32498\Desktop\oefenproject\api-gateway; .\mvnw.cmd -B spring-boot:run
```

Alles via de gateway testen:
```powershell
curl.exe -s http://localhost:8080/festivals
curl.exe -s http://localhost:8080/festivals/1
curl.exe -s http://localhost:8080/reviews/festival/1
curl.exe -s -o NUL -w "%{http_code}`n" http://localhost:8080/unknown        # 404

$body = '{"name":"Testfestival","location":"Mechelen","startDate":"2027-05-01"}'
[System.IO.File]::WriteAllText("$env:TEMP\festival.json", $body)
curl.exe -s -X POST http://localhost:8080/festivals -H "Content-Type: application/json" --data-binary "@$env:TEMP\festival.json"
```

Tests draaien (festival en review vereisen een draaiende Docker voor Testcontainers; de gateway niet):
```powershell
cd C:\Users\32498\Desktop\oefenproject\festival-service; .\mvnw.cmd -B test   # 11
cd ..\review-service; .\mvnw.cmd -B test                                      # 9
cd ..\api-gateway; .\mvnw.cmd -B test                                         # 7
```

Images bouwen en los testen:
```powershell
cd C:\Users\32498\Desktop\oefenproject
docker build -t festival-service:local festival-service
docker build -t review-service:local review-service
docker build -t api-gateway:local api-gateway

docker run --rm -d --name gw-test -p 18080:8080 api-gateway:local
curl.exe -s http://localhost:18080/actuator/health
docker rm -f gw-test

docker run --rm -d --name fest-test -p 18081:8081 -e DB_HOST=host.docker.internal -e DB_PORT=3307 festival-service:local
curl.exe -s http://localhost:18081/actuator/health
docker rm -f fest-test
```

Dev-databanken tellen (moet 4 en 4 blijven):
```powershell
docker exec festival-mysql mysql -ufestival -pfestival -N -e "SELECT COUNT(*) FROM festivaldb.festivals;"
docker exec review-mongo mongosh -u review -p review --authenticationDatabase admin --quiet --eval "db.getSiblingDB('reviewdb').reviews.countDocuments()"
```

## Volgende stap
Stap 6 uit `docs/opdracht.md`: **GitHub Actions — build → test → image pushen naar Docker Hub.** Nog niets van dit alles is gebouwd; dit is het ontwerp om mee te starten.

1. **Drie workflows**, één per component: `.github/workflows/festival-service.yml`, `.github/workflows/review-service.yml`, `.github/workflows/api-gateway.yml`.
   - Trigger: `push` naar `master` en `pull_request`, met een **paths-filter** per workflow (`festival-service/**` + het eigen workflowbestand), zodat een wijziging in review-service alleen die pipeline start.
2. **Per workflow twee jobs:**
   - `test` op `ubuntu-latest`: `actions/checkout`, `actions/setup-java` (Temurin 21, `cache: maven`), daarna `./mvnw -B test`. De runner heeft Docker, dus Testcontainers zou moeten werken — **nog verifiëren** in de eerste echte run.
   - `build-and-push` met `needs: test`, alleen bij `github.event_name == 'push' && github.ref == 'refs/heads/master'`: `docker/login-action` met `secrets.DOCKERHUB_USERNAME` en `secrets.DOCKERHUB_TOKEN`, dan `docker/build-push-action` met tags **`latest` + `sha-<korte commit>`**. Bij een pull request dus testen zonder pushen.
3. **Secrets en repo**: de gebruiker maakt zelf een lege GitHub-repo, een Docker Hub-token en de secrets `DOCKERHUB_USERNAME`/`DOCKERHUB_TOKEN` aan. Het token komt nooit in een bestand of in de chat.
4. **Remote toevoegen en pushen alleen na expliciet akkoord** van de gebruiker in dat bericht.

## Open vragen
- **Docker Hub-namespace en repositorynamen** voor de drie images (bv. `<user>/festival-service`)? Nodig voor de tags in de workflows.
- **Moet een pull request ook de image bouwen** (zonder pushen) om Dockerfile-fouten te vangen, of alleen `mvnw test`?
- **Buildx met GitHub Actions-cache** (`cache-from/cache-to: type=gha`) of een gewone `docker build`? Buildx is sneller bij herhaalde runs.
- **Ook `workflow_dispatch`** toevoegen zodat je handmatig kunt starten?
- **Remote**: welke URL/naam, en pas pushen na akkoord (nu is er geen remote).
- **Stap 9 (rate limiting)**: nog steeds open sinds handover 003; beslissen na stap 8.
