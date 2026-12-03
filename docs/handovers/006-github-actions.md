# Handover 006 — GitHub Actions

## Doel van deze sessie
Stap 6 uit `docs/opdracht.md`: per component een pipeline die test, het image bouwt en het naar Docker Hub pusht.
Het model (DeepSeek) schreef de workflows; door de dagelijkse limiet van het gratis model werd de afronding (nakijken, commit, push) buiten OpenCode gedaan.

## Wat is gedaan
- `.github/workflows/festival-service.yml`, `.github/workflows/review-service.yml`, `.github/workflows/api-gateway.yml` — drie identieke workflows op componentnaam na.
- `festival-service/mvnw`, `review-service/mvnw`, `api-gateway/mvnw` — in Git uitvoerbaar gemaakt (mode 100644 → 100755).
- GitHub-repo aangemaakt en gekoppeld: `origin` = `https://github.com/bastiaensdries/oefenproject.git`, branch `master`.
- Secrets in de repo: `DOCKERHUB_USERNAME` en `DOCKERHUB_TOKEN` (Docker Hub-token met Repo Read & Write, verloopt na 90 dagen).

Commits: `c37b744` (mvnw uitvoerbaar), `e4224b8` (workflows).

## Beslissingen en waarom
- **Eén workflow per component met een paths-filter** (`<component>/**` + het eigen workflowbestand): een wijziging in één component start alleen die pipeline. Bereidt ook voor op het eindproject, waar elke service waarschijnlijk een eigen repo heeft.
- **Twee jobs: `test` → `build`** (`needs: test`): een image wordt nooit gebouwd als de tests falen.
- **Pull request: testen + image bouwen, niet pushen.** Een kapotte Dockerfile faalt dan al in de PR. Bouwen zonder pushen heeft geen secrets nodig.
- **Pushen alleen bij een push of handmatige run op `master`.**
- **`workflow_dispatch`**: handmatig starten via de knop "Run workflow" (handig voor demo's en om secrets te testen zonder codewijziging).
- **Buildx met GitHub Actions-cache** (`type=gha`, `scope` per component): de runner start elke keer leeg; zonder cache zou elke run alle Maven-dependencies opnieuw downloaden.
- **Tags `latest` + `sha-<7 tekens>`**: `latest` verschuift, de SHA-tag maakt elk image terug te vinden.
- **`setup-java` met `cache-dependency-path: <component>/pom.xml`**: anders delen de drie services één Maven-cache.
- **`concurrency` met `cancel-in-progress`**: een nieuwere run op dezelfde branch stopt de oudere.
- **Images**: `r1008683/festival-service`, `r1008683/review-service`, `r1008683/api-gateway`.

## Problemen en valkuilen
- **`mvnw` zonder executable-bit** faalt op de Linux-runner ("Permission denied"). Windows bewaart dat bit niet; oplossing: `git update-index --chmod=+x <component>/mvnw`. Geldt voor elke nieuwe service.
- **Eerste `git push` gaf "Recv failure: Connection was reset"**: tijdelijke netwerkfout, tweede poging lukte. Blijft het gebeuren: `git config --global http.version HTTP/1.1`.
- **CRLF-waarschuwingen bij `git add`** van de YAML-bestanden zijn onschuldig: in de repo blijven ze LF.
- **Versies van de actions altijd controleren** (een onbestaande major faalt meteen). Gecontroleerd op 3 december 2026: `actions/checkout@v7`, `actions/setup-java@v6`, `docker/setup-buildx-action@v4`, `docker/login-action@v4`, `docker/build-push-action@v7`.
- **Het gratis model heeft een daglimiet** in OpenCode (reset om 01:57). Daarna wachten of een ander/betaald model kiezen.

## Huidige toestand
- Eerste run van alle drie de pipelines: **groen** (festival-service 2m56s, review-service 2m52s, api-gateway 2m39s). Testcontainers werkt op `ubuntu-latest`; de Docker Hub-login met de secrets werkt.
- Eerste run had `Cached: 0%` (normaal); volgende runs moeten de Buildx-cache gebruiken.
- Lokaal: `festival-mysql` en `review-mongo` draaien via `docker-compose.dev.yml`; de apps draaien niet.

Controleren:
- GitHub: tabblad **Actions** in de repo.
- Docker Hub: repositories onder `r1008683`, tags `latest` en `sha-e4224b8`.

## Volgende stap
Stap 7 uit `docs/opdracht.md`: **`docker-compose.yml`** in de projectroot met alle 5 containers (mysql, mongo, festival-service, review-service, api-gateway).
1. Eén eigen netwerk; containers vinden elkaar via de servicenaam.
2. **Alleen de gateway publiceert een poort** (8080). Services en databanken zijn alleen intern bereikbaar.
3. Omgevingsvariabelen in plaats van de lokale standaardwaarden:
   - festival-service: `DB_HOST=mysql`, `DB_PORT=3306` (intern, niet 3307!)
   - review-service: `MONGO_HOST=mongo`, `MONGO_PORT=27017`
   - api-gateway: `FESTIVAL_SERVICE_URL=http://festival-service:8081`, `REVIEW_SERVICE_URL=http://review-service:8082`
4. **Healthchecks** op alle vijf (databanken zoals in `docker-compose.dev.yml`; de drie apps met `curl -fsS http://localhost:<poort>/actuator/health`) en `depends_on: condition: service_healthy`: databanken → services → gateway. Dat lost ook de 500 op bij een request voor de gateway klaar is (zie handover 005).
5. Named volumes voor beide databanken (andere namen dan in de dev-compose, zodat beide naast elkaar kunnen bestaan).
6. Bewijs: `docker compose up -d`, alle containers healthy, de 5 endpoints via `localhost:8080`, en controleren dat 8081/8082/3306/27017 van buitenaf **niet** bereikbaar zijn.

## Open vragen
- **`image:` (van Docker Hub) of `build:` (lokaal bouwen) in de compose?** `image: r1008683/...:latest` toont dat de pipeline het geheel levert; `build:` werkt zonder internet. Eventueel beide.
- **Dev-compose tegelijk laten draaien?** Containernamen en volumes mogen niet botsen; eenvoudigst is `docker compose -f docker-compose.dev.yml down` (zonder `-v`) voor je de volledige stack start.
- **Stap 9 (rate limiting)**: beslissen na stap 8.
