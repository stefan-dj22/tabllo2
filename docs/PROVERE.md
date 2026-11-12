# Izvršene provere

Lokalna provera: **12. novembar 2026.** Windows, JDK 21, Docker Desktop sa Linux
kontejnerima. Ovo su stvarno izvršene provere, ne samo plan testiranja.

| Provera | Rezultat |
|---|---|
| Maven kompajliranje i JUnit 5 domenski testovi | 13 izvršenja, 0 neuspeha, 0 grešaka, 0 preskočenih |
| Spring Boot Test + Testcontainers | 10 scenarija, 0 neuspeha, 0 grešaka, 0 preskočenih; pravi PostgreSQL 17.6 i Artemis 2.40.0 |
| Frontend testovi spajanja po verziji | 2 testa, oba prošla |
| Vite produkcioni build | Prošao |
| Maven Wrapper 3.9.9 sa SHA-256 proverom distribucije | Domenski testovi prošli |
| Docker Compose build i start | Prošao; DB, broker i backend zdravi, nginx služi aplikaciju |
| HTTP početni ekran | 200 na http://localhost:8080 |
| Playwright sa instaliranim Chrome-om | 4 scenarija prošla, oko 37 s |
| SQL obnova u zasebnu bazu | Prošla: 6 korisnika, 2 table, 6 lista, 7 zadataka, 4 članstva, 1 poziv |
| Restart PostgreSQL-a i backend-a | Prošao; hash svih domenskih redova isti pre i posle restarta |
| Vizuelni pregled desktop i mobilnog snimka | Pregledani Creator ekran na 1440px i Member ekran na 390px |
| Dokumentacija | Proverena 74 lokalna linka i parsirano svih 5 Mermaid dijagrama |
| Git diff provera | Bez whitespace grešaka u završnom stanju |

Integracioni testovi dokazali su: stale 409 sa aktuelnom karticom, tačno jednog
pobednika trke nad istim zadatkom, dva uspeha nad različitim zadacima, privatnost
imenika, oba puta poziva, pristup pre/posle prihvatanja, odbijanje, trke duplog
poziva i prihvatanja, HTTP zabrane, STOMP zabrane i poruku kroz stvarni Artemis.

E2E je dokazao: dve disjunktne grupe sa četiri sesije i istovremenim izmenama,
razlike Creator/Member, push bez dodatnog GET-a, izolaciju MESSAGE frame-ova,
resync nakon prekida veze, poruku konflikta, UI poziv skrivene Nine i
prikaz novog zadatka u njenom pregledaču. Mobilni ekran nema prelivanje stranice.

## Šta nije izvršeno / ograničenja okruženja

- Preuzimanje Playwright Chromium-a zaglavilo se pri raspakivanju na ovom
  Windows okruženju. Proces preuzimanja je zaustavljen; sva četiri E2E testa
  izvršena su preko `PW_CHANNEL=chrome` sa već instaliranim Chrome-om.
  Za standardni Playwright Chromium na drugom računaru:
  `cd frontend`, `npx playwright install chromium`, `npm run test:e2e`.
- GitHub Actions workflow je dodat, ali nije pokrenut na GitHub-u. Lokalni
  ekvivalenti komandi su izvršeni. Nije rađen push niti javno objavljivanje.
- Nema tvrdnje o radu u produkciji, višestrukim backend instancama ili
  garantovanoj isporuci tokom pada procesa. Granice prve verzije su u ODLUKE.md.

## Gde su rezultati

Lokalni izveštaji (ignorisani u Git-u):
`backend/target/surefire-reports`, `backend/target/failsafe-reports`,
`frontend/playwright-report` i `frontend/test-results`.
Playwright HTML: `cd frontend`, `npx playwright show-report`.

Skripte za ponavljanje: [SQL obnova](../scripts/verify-restore.ps1) i
[trajnost posle restarta](../scripts/verify-persistence.ps1).
Detaljne komande i tumačenje: [TESTIRANJE.md](TESTIRANJE.md).
