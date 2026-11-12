# Testovi i scenario odbrane

Ista priča na tri nivoa: „Member pomera svoj zadatak iz To Do u In Progress“.

| Nivo | Šta pripremamo | Radnja | Šta dokazujemo |
|---|---|---|---|
| Jedinični | Običan Task, TaskList i komandu, bez Spring-a | Provera Member strategije i execute komande | Pravo i prelaz; radi brzo bez baze i brokera |
| Integracioni | Spring aplikaciju, pravi PostgreSQL i Artemis preko Testcontainers | HTTP MOVE sa tokenom i verzijom, aktivna STOMP pretplata | Mapiranje, transakciju, verziju i događaj kroz pravi broker |
| E2E | Compose aplikaciju i odvojene browser sesije | Klik na dugme, posmatranje drugog ekrana | Celinu koju vidi korisnik, uloge, izolaciju i ponovnu vezu |

## Jedinični — brzo objašnjenje pravila

[TaskRulesTest](../backend/src/test/java/rs/tabllo/domain/TaskRulesTest.java) sadrži
devet kombinacija faza i posebne testove strategija nad istim zadatkom,
izvršenja komandi, pripadnosti liste i zatvaranja poziva. Ukupno 13 izvršenja.

```sh
mvn -f backend/pom.xml test
```

Primer: `executableCommandsDelegateToTask` pravi Task u To Do,
izvršava MoveTaskCommand i proverava In Progress. Ne testira HTTP, bazu ili
broker. Kada padne, proverite domensko pravilo. Izveštaj:
`backend/target/surefire-reports`.

Frontend ima još dve male provere: `cd frontend`, `npm test`.
[taskState.test.js](../frontend/src/taskState.test.js) simulira zakasneo događaj
i trku snimka sa živom porukom; očekuje očuvanje najveće verzije.

## Integracioni — delovi rade zajedno

[CollaborationIT](../backend/src/test/java/rs/tabllo/CollaborationIT.java) koristi
Spring Boot Test, stvarni PostgreSQL i Artemis kontejnere. Docker mora raditi;
nema zamene H2 bazom ni Spring simple brokerom.

```sh
mvn -f backend/pom.xml verify
```

`verify` prvo pokreće jedinične, pa integracione testove. Odsutan Docker
izaziva neuspeh; testovi se ne preskaču i lažno prijavljuju kao prolazni.
Izveštaj: `backend/target/failsafe-reports`.

Važni primeri:

- `mappingAndStaleHttpConflictReturnCurrentSnapshot`: HTTP MOVE verzije 0 uspe,
  isti stari zahtev dobije 409 sa aktuelnom karticom verzije 1.
- `simultaneousTransactionsHaveExactlyOneWinner`: barijera zaustavlja dve
  stvarne transakcije pošto su obe pročitale isti Task. Tek tada ih pušta na upis.
  Jedan commit uspeva, drugi dobija optimistic-lock konflikt.
- `differentTasksCanCommitTogether`: ista barijera, dva različita zadatka;
  obe transakcije uspevaju.
- `committedHttpMoveArrivesThroughRealArtemis`: test čeka receipt od brokera,
  šalje HTTP komandu i čeka TaskChanged poruku. Proverava fazu i verziju u poruci
  i bazi, kao i odsustvo poruke posle odbijene komande.
- Pozivi proveravaju imenik, skrivene naloge, pun mejl, odbijanje, prihvatanje,
  duple zahteve i trku dva prihvatanja. Dodatni test uključuje i isključuje vidljivost.
- HTTP i STOMP testovi pokušavaju pristup tuđoj tabli, wildcard destinacije i
  klijentski SEND. Očekuje se 403 ili STOMP ERROR, ne samo sakriven ekran.

## E2E — od klika do drugog pregledača

Prvo pokrenite Compose. Zatim:

```sh
cd frontend
npm ci
npx playwright install chromium
npm run test:e2e
```

Testovi koriste localhost:8080. Drugi port možete postaviti kroz BASE_URL.
Ako već imate Chrome i ne želite preuzimanje Playwright Chromium-a, u PowerShell-u:

```powershell
$env:PW_CHANNEL = 'chrome'
npm.cmd run test:e2e
```

[collaboration.spec.js](../frontend/e2e/collaboration.spec.js) ima četiri scenarija:

1. Četiri odvojene sesije: Ana/Marko i Iva/Luka. Dva Creator-a istovremeno pomeraju
   kartice, oba Member-a vide svoju promenu. Posle početnog učitavanja test blokira
   dodatni GET table: prolaz mora doći preko WebSocket-a. Test proverava sadržaj
   stvarnih MESSAGE frame-ova, izolaciju i različite kontrole. Zatim prekida
   Markovu vezu, menja zadatak i proverava resync nakon ponovnog povezivanja.
2. Markov HTTP zahtev se zadrži pre slanja. Ana promeni prioritet. Zakasneli
   zahtev dobije 409; Member vidi poruku i aktuelni prioritet bez prepisivanja.
3. Kroz ekran se kreira tabla, proverava da Nina nije u imeniku, šalje poziv
   punom adresom, prihvata i dodaje Ninin zadatak. Nina vidi karticu uživo.
4. Na širini 390px proveravaju se prijava, tabla i odsustvo horizontalnog
   prelivanja cele stranice. Kolone imaju svoje horizontalno pomeranje.

HTML izveštaj: `npx playwright show-report`. Snimci ekrana su u
`frontend/test-results`; neuspeh čuva i trace. E2E pravi nove table u lokalnoj
demo bazi. Ne pokretati ga protiv baze sa stvarnim podacima.

## Kratak scenario odbrane (8–10 minuta)

1. Prikažite [pregled komponenti](VODIC.md) i `docker compose ps`.
2. Otvorite četiri nezavisne sesije: Ana/Marko i Iva/Luka. U prvoj grupi
   otvorite Lansiranje proizvoda, u drugoj Studentsku konferenciju.
3. Pokažite Creator kontrole i Member oznake. Marko nema dugme za dodavanje
   zadatka niti komande na Aninom zadatku.
4. Marko pomera svoju karticu To Do → In Progress; Ana vidi rezultat.
   Iva i Luka istovremeno pomeraju drugi zadatak. Prva grupa nema njegove događaje.
5. Pokažite tri breakpoint-a: TaskService.execute → MemberPermission.check →
   MoveTaskCommand.execute / Task.moveTo / ToDoState. Promenom prioriteta
   pokažite drugu komandu kroz isti poziv execute.
6. Otvorite test konflikta i njegov barijerom kontrolisan upis. Pokažite 409
   i current u E2E trace-u. Objasnite zašto tabela nema jednu zajedničku verziju.
7. Pokažite Nina poziv i podešavanje privatnosti. Skrivena osoba ne postoji
   u imeniku, ali se može pozvati punom adresom.
8. Pokažite negativni STOMP test i njegov ERROR. Odsustvo kartice na ekranu
   samo po sebi nije dokaz zaštite.
9. Prikažite test izveštaje i [UML obrasce](OBRASCI.md). Objasnite:
   „State odlučuje kuda, Strategy ko, Command šta izvršavamo.“
10. Po potrebi pokrenite `./scripts/verify-persistence.ps1`: restartuje bazu i
    aplikaciju i poredi sve domenske redove. `./scripts/verify-restore.ps1`
    zasebno proverava obnovu SQL-a bez diranja radne baze.
