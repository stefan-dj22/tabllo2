# Tehničke odluke i verzije

| Deo | Verzija |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.7 |
| Spring Framework / Hibernate / Flyway | 6.2.12 / 6.6.33.Final / 11.7.2, upravlja Boot BOM |
| Maven / Wrapper | 3.9.9 / 3.3.4 |
| PostgreSQL | 17.6-alpine |
| Apache Artemis | 2.40.0-alpine |
| React / React DOM | 19.1.1 |
| Vite / React plugin | 7.1.12 / 5.0.4 |
| STOMP.js | 7.2.1 |
| Playwright | 1.56.1 |
| Testcontainers | 1.21.3 |
| Node u Docker build-u / nginx | 22.20.0-alpine / 1.28.0-alpine |

Direktne verzije su fiksirane u pom.xml, package.json, package-lock.json i
Dockerfile-ovima. Java 21 je u
[podržanom opsegu Boot 3.5](https://docs.spring.io/spring-boot/3.5/system-requirements.html).
Kompatibilnost je praktično proverena build-om, integracionim i E2E testovima.
Testcontainers koristi Docker API 1.44 zbog novijih Docker Desktop verzija.
Lokalni frontend build rađen je i na dostupnom Node 26; kontejner koristi Node 22.

## Izbori koji utiču na kod

- Jedan backend, HTTP za komande, [Spring STOMP relay](https://docs.spring.io/spring-framework/reference/web/websocket/stomp/handle-broker-relay.html)
  za pravi Artemis. Nema Spring simple broker-a. Broker portovi nisu objavljeni
  u osnovnom Compose-u; `compose.dev.yaml` ih otvara samo na loopback radi IDE-a.
- Opaque bearer token: 32 slučajna bajta, SHA-256 sažetak u bazi, rok 12 sati.
  Browser koristi sessionStorage, a ne auth kolačić. Lozinke su BCrypt.
  CSRF je isključen jer browser ne šalje bearer token automatski u tuđem zahtevu.
  WebSocket ima ograničenje Origin-a i dodatnu CONNECT/SUBSCRIBE proveru.
- Uloge su članstva po tabli. Svaka nova tabla dobija samo jednog Creator-a;
  prihvatanje poziva daje Member. Imenik je opt-in. Demo eksplicitno uključuje
  tri naloga radi prikaza izbora iz imenika.
- Lista je jedini izvor faze. `@Version` štiti Task, ne celu tablu. Komande koje
  ne menjaju vrednost odbijaju se sa 422; nema ručnog uvećavanja @Version polja.
- SQL migracije su obnovljiva šema i demo podaci. Flyway ih primenjuje na praznu
  bazu; Hibernate samo validira. V1 ima i FK parove za pripadnost liste i osobe.
- Slanje je AFTER_COMMIT. PostgreSQL je trajni izvor; Artemis prenosi potvrđene
  promene aktivnim pretplatnicima. Broker nije istorija svih izmena.
- Klijent čeka receipt pretplate pa učitava aktuelno stanje, uključujući reconnect.
  Snapshot, događaj, HTTP uspeh i 409 current spajaju se po najvećoj verziji.
  Nema periodičnog polling-a table. Pozivi se osvežavaju pri ulasku/fokusu.

## Cena jednostavnije prve verzije

Nema trajnog outbox-a: pad između commit-a i slanja može izgubiti obaveštenje.
Ponovno povezivanje ili ručno osvežavanje tada učitava trajno stanje. Listener
beleži grešku slanja i ne vraća lažni neuspeh HTTP komande koja je već commit-ovana.

REST tokovi su namenjeni malim studentskim timovima. Nema paginacije imenika,
uklanjanja članova, registracije, resetovanja lozinki ili izmena listi.
Na tabli se lista učesnika ponovo učitava dugmetom za osvežavanje; zadaci se
menjaju uživo. Token se proverava na HTTP zahtevima i CONNECT/SUBSCRIBE-u;
odjava kroz aplikaciju zatvara njen WebSocket, ali nema centralnog registra
za trenutno zatvaranje svih već otvorenih socket-a istog tokena.

Lokalni Compose koristi javne demo lozinke i loopback port. Za javni server
potrebni su HTTPS, zasebne tajne, ograničenje pokušaja prijave i potpun životni
ciklus sesija. To nije urađeno niti predstavljeno kao produkciona zaštita.

Za ideje iz originalne specifikacije pogledajte [KASNIJE.md](KASNIJE.md).
