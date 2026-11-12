# Vodič kroz Tabllo

## Ceo sistem na jednom ekranu

```mermaid
flowchart LR
  A["React: Board / TaskCard"] -->|"HTTP komanda + viđena verzija"| B["API: ApiController"]
  B --> C["Aplikacija: TaskService"]
  C --> D["Domen: Strategy → Command → State"]
  C --> E["Infrastruktura: JPA / Hibernate"]
  E --> F[("PostgreSQL")]
  C -->|"TaskChanged posle COMMIT"| G["TaskEventPublisher"]
  G --> H["Spring STOMP relay"]
  H <--> I["Apache Artemis"]
  I --> H
  H -->|"WebSocket: samo članovi table"| J["Drugi React klijent"]
```

React prikazuje stanje i šalje nameru. API pretvara JSON u domensku komandu.
Aplikacioni sloj vodi transakciju i bira pravilo prava. Domen određuje dozvoljeno
ponašanje. Infrastruktura mapira objekte u bazu i prenosi potvrđene promene.
Broker ne odlučuje o fazi zadatka i ne čuva primarno stanje table.

## Priča: Member pomera svoj zadatak iz To Do u In Progress

Pokrenite aplikaciju prema [README-u](../README.md). U jednom pregledaču prijavite
Marka, u drugom Anu. Oboje otvaraju „Lansiranje proizvoda“ i čekaju oznaku
**Promene uživo**. Markov zadatak „Pripremiti početnu stranicu“ kreće u To Do.
Ako ste ga ranije pomerali, vratite ga susednim prelazima.

1. **Klik.** [TaskCard u Board.jsx](../frontend/src/Board.jsx#L317) prikazuje Marku
   „Moj zadatak“ i dugme „In Progress“. Marko nema kontrolu prioriteta.
   Breakpoint u browser Sources: funkcija `command` u
   [Board.jsx](../frontend/src/Board.jsx#L94). Posmatrajte `task.version`.
2. **HTTP namera.** [api.js](../frontend/src/api.js) šalje POST na
   `/api/tables/1/tasks/1/commands` sa
   `{"type":"MOVE","version":0,"phase":"IN_PROGRESS"}` i bearer tokenom.
   Network panel pokazuje samo nameru, ne kompletnu zamenu table.
3. **Ulaz i identitet.** [SecurityConfig](../backend/src/main/java/rs/tabllo/infrastructure/SecurityConfig.java)
   proverava token; Principal je ID prijavljenog naloga.
   Breakpoint u [ApiController.command](../backend/src/main/java/rs/tabllo/api/ApiController.java#L120).
   DTO postaje `MoveTaskCommand` sa stvarnom TaskList ciljne table.
4. **Transakcija i prava.** Breakpoint u
   [TaskService.execute](../backend/src/main/java/rs/tabllo/application/TaskService.java#L71).
   Članstvo daje ulogu na toj tabli. `TaskPermissionStrategy.forRole` bira
   `MemberPermission`; [check](../backend/src/main/java/rs/tabllo/domain/strategy/MemberPermission.java#L7)
   poredi Markov ID sa assigneeId i dopušta samo MoveTaskCommand.
   Tek onda se poredi očekivana verzija.
5. **Command.** [MoveTaskCommand.execute](../backend/src/main/java/rs/tabllo/domain/command/MoveTaskCommand.java)
   poziva `task.moveTo(target)`. Isti aplikacioni `execute` poziv koristi
   i ChangePriorityCommand kada Ana promeni prioritet u select-u.
6. **State.** Breakpoint u [Task.moveTo](../backend/src/main/java/rs/tabllo/domain/Task.java#L39),
   zatim [TaskState.checkTransition](../backend/src/main/java/rs/tabllo/domain/state/TaskState.java#L8).
   Task izvodi trenutno stanje iz faze svoje liste. ToDoState dopušta samo
   IN_PROGRESS. Posle provere Task dobija ciljnu listu; nema zasebne kolone task.phase.
7. **ORM i trajni upis.** `tasks.flush()` pokreće Hibernate SQL, u suštini
   `UPDATE tasks SET list_id=?, version=1 ... WHERE id=1 AND version=0`.
   Ako broj izmenjenih redova nije jedan, Hibernate prijavljuje konflikt.
   Flush još nije commit. Transakcija se potvrđuje kada servis normalno završi.
8. **Tek posle potvrde.** Servis registruje TaskChanged događaj, a
   [TaskEventPublisher.publish](../backend/src/main/java/rs/tabllo/infrastructure/TaskEventPublisher.java#L20)
   ga obrađuje sa AFTER_COMMIT. Ovde stavite breakpoint: stanje je već trajno u bazi.
   SimpMessagingTemplate šalje novu karticu na `/topic/tables/1`.
9. **Pravi broker.** [WebSocketConfig](../backend/src/main/java/rs/tabllo/infrastructure/WebSocketConfig.java)
   koristi `enableStompBrokerRelay`, koji TCP vezom šalje poruku Artemisu.
   [broker.xml](../infra/broker.xml) mapira /topic/ na multicast.
   Artemis vraća poruku svakoj aktivnoj ovlašćenoj pretplati.
10. **Drugi ekran.** U Aninom browser-u breakpoint u
    [client.subscribe callback-u](../frontend/src/Board.jsx#L63), zatim
    [mergeTask](../frontend/src/taskState.js#L2). Nova verzija zamenjuje staru;
    React ponovo prikazuje karticu u In Progress. Nema ručnog refresh-a.

Ne držite breakpoint dugo dok merite „uživo“: zaustavljen JVM blokira i
heartbeat. Za učenje koristite kratke pauze, a brzinu demonstrirajte bez debugger-a.

## Ista priča sa konfliktom

Dva klijenta su pročitala verziju 0. Ana promeni prioritet i commit-uje verziju 1.
Markov već pripremljeni MOVE sa verzijom 0 stiže kasnije.

- Breakpoint u TaskService.execute pokazuje `expectedVersion=0` i
  `task.getVersion()=1`. Baca se TaskConflict; nema izvršenja komande.
- HTTP odgovor je 409 sa porukom i `current` karticom.
- Board prihvata aktuelno stanje po verziji i prikazuje poruku. Marko može ponovo
  izabrati dozvoljen prelaz. Aplikacija ne prepisuje tuđu potvrđenu izmenu.

Ako oba zahteva prođu početnu proveru pre commit-a, uslov `@Version` u SQL-u
zaustavlja drugog pisca. ApiController hvata optimistic-lock izuzetak **nakon**
rollback-a i poziva TaskService.current u novoj transakciji za aktuelni snimak.
Drugačiji zadaci nemaju zajedničku verziju i mogu oba da uspeju.

<details>
<summary>Povezivanje, redosled poruka i prekid mreže</summary>

Board prvo šalje SUBSCRIBE i čeka Artemis receipt, a zatim učitava sveže HTTP
stanje. Tako promena između početnog HTTP učitavanja i pretplate ne ostaje
neprimećena. Pri ponovnom povezivanju ponavlja isti postupak.
HTTP snimak i živi događaji spajaju se po verziji, jer stari odgovor može
stići posle novijeg događaja. Izmena se ne prikazuje optimistički pre uspeha servera.

Ako proces padne između commit-a i slanja, obaveštenje može izostati.
Ponovno povezivanje ili dugme „Osveži tablu“ vraća stanje iz baze.
Za garantovano ponovno slanje potreban je outbox, odložen za sledeću verziju.

</details>

<details>
<summary>Prijava, pozivi i izolacija</summary>

[AuthService](../backend/src/main/java/rs/tabllo/application/AuthService.java)
proverava BCrypt lozinku, izdaje slučajni token i čuva samo njegov SHA-256 sažetak.
Token traje 12 sati. [TableService](../backend/src/main/java/rs/tabllo/application/TableService.java)
obrađuje oba ulaza poziva; izbor ID-a proverava vidljivost, a puna mejl adresa
dopušta i skriven nalog. SQL jedinstveni indeks rešava trku kreiranja poziva.
Pri prihvatanju se red poziva zaključava da dva odgovora ne stvore dva članstva.

Sadržaj table zahteva članstvo. Svaki STOMP SUBSCRIBE ponovo proverava token i
članstvo. Destinacija mora biti tačno /topic/tables/broj; wildcards i SEND su
odbijeni. Sakriveno dugme u React-u je samo prilagođavanje prikaza; prava odlučuje server.

</details>

## Kako pratiti kod u IDE-u

Za breakpoint u Javi, pokrenite samo servise, pa backend lokalno:

```sh
docker compose -f compose.yaml -f compose.dev.yaml up -d db broker
```

U IDE-u otvorite backend kao Maven projekat (JDK 21), postavite
`SERVER_PORT=8081` i `APP_ORIGIN=http://localhost:5173`, pa pokrenite
TablloApplication u Debug režimu. Frontend: `cd frontend`, `npm ci`, `npm run dev`.
Vite prosleđuje API i WebSocket na 8081. Testcontainers testove pokrenite iz IDE-a
ili sa `mvn -f backend/pom.xml verify`.

Sledeće čitanje: [tri obrasca i UML](OBRASCI.md), [tri nivoa testova](TESTIRANJE.md),
[tehnički izbori](ODLUKE.md). Pratite Git istoriju sa
`git log --oneline --reverse`; `git show <commit>` prikazuje jednu razvojnu celinu.
