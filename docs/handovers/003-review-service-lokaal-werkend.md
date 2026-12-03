# Handover 003 — review-service lokaal werkend

## Doel van deze sessie
De openstaande locale-kwestie uit handover 002 structureel oplossen en daarna stap 2 van `docs/opdracht.md` afronden: de review-service (MongoDB, poort 8082) lokaal werkend krijgen met alle lagen en foutafhandeling.

## Wat is gedaan

Locale-fix (festival-service):
- `festival-service/src/main/resources/application.properties` — `spring.web.locale=en` en `spring.web.locale-resolver=fixed` toegevoegd, met commentaar over de keerzijde (`Accept-Language` wordt genegeerd).
- `festival-service/src/main/resources/ValidationMessages.properties` — **verwijderd**; de vaste Engelse locale laat Hibernate Validator zijn eigen Engelse bundel gebruiken.
- Bewezen met `Accept-Language: nl-BE`: lege `name` → "must not be blank", 300 tekens → "size must be between 0 and 255", lege `location` → "must not be blank". Allemaal Engels.

Dev-infrastructuur:
- `docker-compose.dev.yml` — service `mongo` toegevoegd: `mongo:8`, `container_name: review-mongo`, `27017:27017`, volume `review-mongo-data`, root-user `review`/`review`, healthcheck via `mongosh` met authenticatie. `restart: unless-stopped` op **beide** databankcontainers.
- `AGENTS.md` — rij voor de MongoDB dev-container; alinea over poort/auth/`authSource`; conventie dat MongoDB-services **geen** `@Transactional` gebruiken; `@Transactional`-regel bij de service-laag afgezwakt naar "alleen bij JPA-services".

Scaffold review-service:
- `review-service/` — volledige Initializr-scaffold: `pom.xml` (parent `4.2.0`, Java 21, `data-mongodb`, `validation`, `webmvc`, Lombok, teststarters per module), `mvnw`, `mvnw.cmd`, `.mvn/`, `.gitignore`, `.gitattributes`, `ReviewServiceApplication.java`, `ReviewServiceApplicationTests.java`.
- `review-service/src/main/resources/application.properties` — poort 8082, `spring.mongodb.uri` met `${MONGO_USER}/${MONGO_PASSWORD}/${MONGO_HOST}/${MONGO_PORT}/${MONGO_DB}` en `?authSource=admin`, plus dezelfde vaste Engelse locale.
- `AGENTS.md` — vaste scaffold-procedure (altijd `baseDir=<artifactId>`, nooit `bootVersion`, met voorbeeldcommando).

Code review-service (onder `review-service/src/main/java/be/dries/reviewservice/`):
- `model/Review.java` — `@Document(collection = "reviews")`, `id` als `String`, Lombok.
- `repository/ReviewRepository.java` — `MongoRepository<Review, String>` + `findByFestivalId`.
- `dto/ReviewRequest.java` — `festivalId @NotNull @Positive`, `author @NotBlank @Size(max=100)`, `rating @NotNull @Min(1) @Max(5)`, `comment @Size(max=1000)`.
- `dto/ReviewResponse.java`, `dto/ErrorResponse.java` — zelfde foutvorm als de festival-service.
- `mapper/ReviewMapper.java` — handmatige mapper.
- `service/ReviewService.java`, `service/ReviewServiceImpl.java` — interface + impl, zonder `@Transactional`.
- `controller/ReviewController.java` — `GET /reviews/festival/{festivalId}`, `POST /reviews` (201).
- `exception/GlobalExceptionHandler.java` — validatie → 400 met `fieldErrors`, onleesbare body → 400, catch-all die Spring's eigen status respecteert.
- `config/DataSeeder.java` — 3 reviews (2× festival 1, 1× festival 2) alleen als de collectie leeg is.

Commits: `651cca1` (locale-fix), `0e3981e` (Mongo-dev-container + conventies), `8582b2a` (scaffold), `19aca08` (scaffold-procedure in AGENTS.md), `c7a4018` (property-rename fix), `77d7c26` (alle lagen).

## Beslissingen en waarom
- **Vaste locale i.p.v. `ValidationMessages.properties`**: één instelling dekt alle annotaties; de oude aanpak moest per annotatie een regel hebben en was daardoor fragiel. Nadeel bewust geaccepteerd: clients kunnen de taal niet meer kiezen.
- **`spring.web.locale-resolver=fixed`** en niet de standaard `accept-header`: anders bepaalt een browser of Postman de taal en is de output omgevingsafhankelijk.
- **Mongo-root-user `review`/`review`** met `?authSource=admin`: de root-user staat in `admin`; zonder die parameter faalt de login. Dev-only, net als `festival`/`festival` bij MySQL.
- **Healthcheck met `$$`** in de compose: Compose laat de variabelen dan pas in de container invullen, zodat het wachtwoord niet twee keer in het bestand staat. De check slaagt pas als de root-user echt bestaat.
- **`mongo:8`** i.p.v. een gepinde versie: sluit aan bij `mysql:8.4`; op deze machine werd dat **8.3.17**.
- **Geen `@Transactional` in de review-service**: transacties vereisen een replica set en elke write raakt één document (atomair). Vastgelegd in `AGENTS.md`.
- **Geen controle of `festivalId` bestaat**: dat vraagt een call naar de festival-service en valt buiten de scope. Staat als bewuste beperking in `ReviewRequest` en `ReviewServiceImpl`.
- **Lege lijst = 200**: "nog geen reviews" is een normale toestand, geen 404.
- **`HELP.md` niet gecommit**: Initializr zet dat in zijn eigen `.gitignore`; net als bij de festival-service.

## Problemen en valkuilen
- **Initializr-zip zonder `baseDir` pakte plat uit** in de projectroot en overschreef de root-`.gitignore` (en `HELP.md`/`src`/`pom.xml` kwamen in de root). Opgelost met `git checkout -- .gitignore`, daarna de bestanden naar `review-service/` verplaatst. De gegenereerde `review-service/.gitignore` was daarbij verdwenen → opnieuw aangemaakt; `HELP.md` met `git rm --cached` uit de commit gehaald en de commit geamendeerd. **Daarom staat `baseDir` nu verplicht in `AGENTS.md`.**
- **`bootVersion`**: weggelaten, zoals de valkuil uit handover 001 voorschrijft. Initializr koos `4.2.0`, de build werkte meteen.
- **Spring Boot 4 hernoemde de Mongo-eigenschappen**: `spring.data.mongodb.uri` wordt **stil genegeerd**; de app verbond zonder credentials en faalde met `Unauthorized: 'Command aggregate requires authentication'`. Diagnose: in de driverlog stond `credential=null`. Fix: `spring.mongodb.uri`. Na de fix staat in de log `credential=MongoCredential{... userName='review', source='admin' ...}`. Ook in `AGENTS.md` genoteerd.
- **`mvnw test` schrijft in de dev-database**: de contexttest start de seeder tegen `localhost:27017`; de 3 seed-reviews zijn zo ontstaan. Zelfde bekend probleem als bij de festival-service; stap 3 (Testcontainers) lost dat op.
- **PowerShell 5.1 en JSON-arrays**: `Invoke-RestMethod` toont een array als `{ value = [...]; Count = n }`; dat is PowerShell, niet de API. Gebruik `ConvertTo-Json` of `Invoke-WebRequest` om de echte body te zien.
- **PowerShell 5.1 heeft geen `-SkipHttpErrorCheck`**: om een 400-body te lezen moet je `Invoke-WebRequest` in `try/catch [System.Net.WebException]` zetten en de response-stream lezen (zie testscript hieronder).
- **`docker exec review-mongo mongosh ... -p review`** print een waarschuwing over het wachtwoord op de command line; de query zelf werkt.

## Huidige toestand
- Stap 2 is klaar: de review-service start op 8082, verbindt geauthenticeerd met MongoDB en beide endpoints werken inclusief validatie.
- `festival-mysql` (3307→3306) en `review-mongo` (27017→27017) draaien en zijn healthy. De apps draaien **niet**.
- Data: `festivaldb` bevat 4 festivals (3 seed + Graspop uit een eerdere POST-test); `reviewdb` bevat 4 reviews (3 seed + 1 POST-test voor festival 3).
- Git: laatste commit `77d7c26`; dit handover-bestand is nog niet gecommit.

Starten en testen (PowerShell):
```powershell
cd C:\Users\32498\Desktop\oefenproject
docker compose -f docker-compose.dev.yml up -d
docker compose -f docker-compose.dev.yml ps        # verwacht: beide Up (healthy)

cd review-service
.\mvnw.cmd -B test *> $env:TEMP\mvn.log; $LASTEXITCODE   # verwacht: 0 (BUILD SUCCESS, 1 test)
.\mvnw.cmd -B spring-boot:run                            # laat dit venster open; Tomcat op 8082
```

In een tweede venster:
```powershell
Invoke-RestMethod http://localhost:8082/reviews/festival/1     # 2 seed-reviews
Invoke-RestMethod http://localhost:8082/reviews/festival/999   # lege lijst, status 200
Invoke-RestMethod http://localhost:8082/reviews/festival/3     # 1 review uit de POST-test

# 201 Created
Invoke-WebRequest -Method Post -ContentType 'application/json' `
  -Body '{"festivalId":3,"author":"Dries","rating":4,"comment":"Nice line-up."}' `
  http://localhost:8082/reviews

# 400 met Engelse fieldErrors (ook met Accept-Language: nl-BE)
function Post-Review($body) {
  try {
    $r = Invoke-WebRequest -Method Post -ContentType 'application/json' `
      -Headers @{ 'Accept-Language' = 'nl-BE' } -Body $body `
      -Uri http://localhost:8082/reviews -UseBasicParsing
    "HTTP " + $r.StatusCode + " " + $r.Content
  } catch [System.Net.WebException] {
    $resp = $_.Exception.Response
    "HTTP " + $resp.StatusCode.value__ + " " + (New-Object IO.StreamReader($resp.GetResponseStream())).ReadToEnd()
  }
}
Post-Review '{"festivalId":1,"author":"Dries","rating":6,"comment":"Too high"}'   # rating: must be less than or equal to 5
Post-Review '{"festivalId":1,"author":"","rating":3,"comment":"No author"}'      # author: must not be blank
Post-Review '{"festivalId":0,"author":"Dries","rating":3,"comment":"Zero id"}'    # festivalId: must be greater than 0
```

Stoppen:
```powershell
Get-NetTCPConnection -LocalPort 8082 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

## Volgende stap
Stap 3 uit `docs/opdracht.md`: **tests** — unit tests op de service-laag (Mockito, `ReviewServiceImpl` en `FestivalServiceImpl`) en integratietests per service.
1. Eerst de strategie kiezen: voorkeur is **Testcontainers** met echte MySQL 8.4 en MongoDB 8, geen H2 en geen embedded Mongo. Zoek via Context7 op hoe Testcontainers in Spring Boot 4.2 geïntegreerd is (de oude `spring-boot-testcontainers`-starters zijn per module herverdeeld) en welke annotaties (`@ServiceConnection`) nog gelden.
2. Daarna: `contextLoads` vervangen door tests die **niet** meer tegen de dev-database schrijven (nu draait de `DataSeeder` mee tegen localhost).
3. Unit tests: service-laag met gemockte repository en mapper — happy path, `FestivalNotFoundException`, en voor de review-service het gedrag bij een lege lijst.
4. Integratietests: repository + controller per service (HTTP-status en foutbody), met Testcontainers.
5. `.\mvnw.cmd -B test` in beide services groen, daarna committen en de dev-database controleren op ongewenste testdata.

## Open vragen
- **Testcontainers in Boot 4**: welke starter/annotaties precies, en is Docker op GitHub Actions beschikbaar in de workflow van stap 6? (Nu draait alleen Docker Desktop lokaal.)
- **Testdata-isolatie**: dev-database blijft nu vervuild door testruns (4 festivals, 4 reviews). Wensen we een aparte testdatabase of alleen Testcontainers?
- **Spring Cloud release train voor stap 4**: welke versie hoort bij Spring Boot 4.2? Opzoeken via Context7 wanneer de gateway gebouwd wordt.
- **Stap 7 (compose)**: de review-service verwacht `MONGO_USER`, `MONGO_PASSWORD`, `MONGO_HOST=review-mongo` (of de gekozen servicenaam), `MONGO_PORT=27017`, `MONGO_DB=reviewdb`; de healthcheck van Mongo moet daar hergebruikt worden voor `depends_on: condition: service_healthy`.
