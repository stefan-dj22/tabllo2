# Tabllo — projektni obrasci i dokument za predaju

Predmet: Arhitektura i projektovanje softvera. Obim prve verzije je definisan u
[SPEC.md](../SPEC.md). U domenu su primenjeni State, Strategy i Command;
slojevita arhitektura i publish/subscribe objašnjeni su zasebno.

## State: pravilo prelaza zavisi od trenutnog stanja

**Problem.** Dozvoljeni sledeći korak zavisi od faze kartice. To Do → Done mora
biti odbijen i za Creator-a. Jedan veliki uslov u kontroleru bi pomešao HTTP i domen.

**Početnički.** Task pita objekat trenutnog stanja „smem li tamo?“.
ToDoState zna samo svoje pravilo, InProgressState svoje, DoneState svoje.
Stanje se svaki put izvodi iz TaskList.phase. Ne čuvamo duplu fazu na Task-u.

**Izbor i cena.** Pravila su eksplicitna, mala i zasebno testabilna. Cena je
interfejs i tri klase tamo gde bi za tri faze bio dovoljan i kratak switch.
Ovde dodatna struktura čini domen i obrazac jasnim; fabriku treba dopuniti pri
dodavanju nove faze.

```mermaid
classDiagram
  class Task {
    -TaskList list
    +moveTo(TaskList target)
    +getPhase() Phase
  }
  class TaskList {
    -Long tableId
    -Phase phase
    +getPhase() Phase
  }
  class TaskState {
    <<interface>>
    +allows(Phase target) boolean
    +checkTransition(Phase target)
    +forPhase(Phase phase)$ TaskState
  }
  class ToDoState {
    +allows(Phase target) boolean
  }
  class InProgressState {
    +allows(Phase target) boolean
  }
  class DoneState {
    +allows(Phase target) boolean
  }
  Task --> TaskList : trenutna lista
  Task ..> TaskState : delegira proveru
  TaskState <|.. ToDoState
  TaskState <|.. InProgressState
  TaskState <|.. DoneState
```

Kod: [Task.moveTo](../backend/src/main/java/rs/tabllo/domain/Task.java),
[TaskState i fabrika](../backend/src/main/java/rs/tabllo/domain/state/TaskState.java),
[ToDoState](../backend/src/main/java/rs/tabllo/domain/state/ToDoState.java),
[InProgressState](../backend/src/main/java/rs/tabllo/domain/state/InProgressState.java),
[DoneState](../backend/src/main/java/rs/tabllo/domain/state/DoneState.java).
Test: [TaskRulesTest.everyTransition](../backend/src/test/java/rs/tabllo/domain/TaskRulesTest.java).

**Za usmenu odbranu:** „Markova kartica pripada To Do listi. Task kreira ToDoState
i delegira proveru. IN_PROGRESS prolazi, DONE baca DomainException. I Creator
prolazi kroz isto pravilo stanja.“

## Strategy: ista provera prava, različito pravilo po ulozi

**Problem.** Creator sme da menja svaki zadatak, Member samo fazu svog.
Korisnik može biti Creator jedne, a Member druge table.

**Početnički.** Strategija je zamenljivo pravilo. Aplikacija pronađe članstvo,
iz njega izabere CreatorPermission ili MemberPermission, pa uvek poziva
`check(actorId, task, command)`. MemberPermission dodatno poredi assigneeId.

**Izbor i cena.** Uloga i zaduženje proveravaju se jednim istim ulazom pre promene
domena. Nova uloga dobila bi zasebno pravilo. Cena je više klasa i obaveza da
svaka nova komanda bude razmotrena u pravilu. Member je zatvoren po podrazumevanoj
vrednosti: propušta isključivo MoveTaskCommand nad svojim zadatkom.
CreatorPermission nema dodatnu zabranu jer članstvo već utvrđuje Creator ulogu.

```mermaid
classDiagram
  class Membership {
    -Long tableId
    -Long userId
    -Role role
    +getRole() Role
  }
  class TaskService {
    +execute(tableId, taskId, actor, expectedVersion, TaskCommand)
  }
  class TaskPermissionStrategy {
    <<interface>>
    +check(Long actorId, Task task, TaskCommand command)
    +forRole(Role role)$ TaskPermissionStrategy
  }
  class CreatorPermission {
    +check(Long actorId, Task task, TaskCommand command)
  }
  class MemberPermission {
    +check(Long actorId, Task task, TaskCommand command)
  }
  TaskService ..> Membership : čita ulogu po tabli
  TaskService ..> TaskPermissionStrategy : bira i poziva check
  TaskPermissionStrategy <|.. CreatorPermission
  TaskPermissionStrategy <|.. MemberPermission
  MemberPermission ..> Task : proverava assigneeId
  MemberPermission ..> MoveTaskCommand : jedina Member radnja
```

Kod: [TaskPermissionStrategy](../backend/src/main/java/rs/tabllo/domain/strategy/TaskPermissionStrategy.java),
[CreatorPermission](../backend/src/main/java/rs/tabllo/domain/strategy/CreatorPermission.java),
[MemberPermission](../backend/src/main/java/rs/tabllo/domain/strategy/MemberPermission.java),
[TaskService.execute](../backend/src/main/java/rs/tabllo/application/TaskService.java).
Test: [TaskRulesTest.strategiesCheckTheSameTask](../backend/src/test/java/rs/tabllo/domain/TaskRulesTest.java).

**Za usmenu odbranu:** „Nad istom karticom Creator strategija dopušta promenu
prioriteta, Member je odbija. Member dopušta MOVE samo kada se ID prijavljenog
korisnika poklopi sa odgovornom osobom. React sakriva nedostupne kontrole,
ali bez serverske provere to ne bi bila zaštita.“

## Command: namera kao izvršiv objekat

**Problem.** Pomeranje, prioritet i zaduženje imaju različitu domensku radnju,
ali isto vođenje transakcije, prava, verzije, čuvanja i objavljivanja.

**Početnički.** Komanda je objekat sa metodom execute(Task). Ona ume da izvrši
jednu radnju na zadatku. API mapira JSON u MoveTaskCommand, ChangePriorityCommand
ili ReassignTaskCommand, a TaskService ih izvršava istim pozivom.

**Izbor i cena.** Zajednički tok je na jednom mestu, ponašanje ostaje u Task-u.
Cena su zasebne klase i mapiranje DTO-a u komandu. Nema reda poslova, undo-a
ili trajnog dnevnika komandi u ovoj verziji. DTO i Spring bean sami po sebi
nisu Command — ovde konkretna komanda stvarno izvršava domensko ponašanje.

```mermaid
classDiagram
  class ApiController {
    +command(Principal, tableId, taskId, CommandInput)
  }
  class TaskService {
    +execute(tableId, taskId, actor, expectedVersion, TaskCommand)
  }
  class TaskCommand {
    <<interface>>
    +execute(Task task)
  }
  class MoveTaskCommand {
    -TaskList target
    +execute(Task task)
  }
  class ChangePriorityCommand {
    -Priority priority
    +execute(Task task)
  }
  class ReassignTaskCommand {
    -Long assigneeId
    +execute(Task task)
  }
  class Task {
    +moveTo(TaskList target)
    +changePriority(Priority priority)
    +reassign(Long userId)
  }
  ApiController ..> TaskCommand : konstruiše
  ApiController --> TaskService
  TaskService ..> TaskCommand : execute
  TaskCommand <|.. MoveTaskCommand
  TaskCommand <|.. ChangePriorityCommand
  TaskCommand <|.. ReassignTaskCommand
  MoveTaskCommand --> TaskList : cilj
  MoveTaskCommand ..> Task : moveTo
  ChangePriorityCommand ..> Task : changePriority
  ReassignTaskCommand ..> Task : reassign
```

Kod: [TaskCommand](../backend/src/main/java/rs/tabllo/domain/command/TaskCommand.java),
[MoveTaskCommand](../backend/src/main/java/rs/tabllo/domain/command/MoveTaskCommand.java),
[ChangePriorityCommand](../backend/src/main/java/rs/tabllo/domain/command/ChangePriorityCommand.java),
[ReassignTaskCommand](../backend/src/main/java/rs/tabllo/domain/command/ReassignTaskCommand.java).
Test: [TaskRulesTest.executableCommandsDelegateToTask](../backend/src/test/java/rs/tabllo/domain/TaskRulesTest.java).

**Za usmenu odbranu:** „Klik na In Progress stvara MoveTaskCommand.
Promena select-a prioriteta stvara ChangePriorityCommand. Obe prolaze kroz
TaskService.execute, ali prva poziva moveTo, a druga changePriority.“

## UML sekvenca: jedan klik i dva ekrana

```mermaid
sequenceDiagram
  actor M as Marko (Member)
  participant R as React Board
  participant A as ApiController
  participant S as TaskService
  participant P as MemberPermission
  participant C as MoveTaskCommand
  participant T as Task
  participant ST as ToDoState
  participant DB as PostgreSQL / Hibernate
  participant E as TaskEventPublisher
  participant REL as Spring STOMP relay
  participant B as Apache Artemis
  participant R2 as Anin React Board
  Note over R2,B: CONNECT token, SUBSCRIBE članstvo, broker receipt, GET snimak
  M->>R: In Progress
  R->>A: POST MOVE, version=0
  A->>S: execute(..., MoveTaskCommand)
  S->>DB: učitaj članstvo i Task
  S->>P: check(Marko, task, command)
  P-->>S: dozvoljeno
  S->>S: expectedVersion == task.version
  S->>C: execute(task)
  C->>T: moveTo(targetList)
  T->>ST: checkTransition(IN_PROGRESS)
  ST-->>T: dozvoljeno
  S->>DB: flush: UPDATE ... WHERE version=0
  alt drugi pisac već promenio verziju
    DB-->>S: optimistic lock exception
    S->>DB: ROLLBACK
    A->>S: current() u novoj transakciji
    S->>DB: SELECT aktuelno stanje
    A-->>R: 409 + current
    R->>R: merge po verziji + poruka
  else uspeh
    DB-->>S: version=1
    S->>S: registruj TaskChanged
    S->>DB: COMMIT
    S-->>E: AFTER_COMMIT listener
    E->>REL: convertAndSend /topic/tables/1
    REL->>B: STOMP SEND
    B-->>REL: MESSAGE za pretplatnike
    REL-->>R2: WebSocket MESSAGE, version=1
    R2->>R2: mergeTask + render
    A-->>R: 200 + TaskView, version=1
  end
```

Redosled dolaska HTTP odgovora i WebSocket događaja nije garantovan. Oba ulaza
koriste verziju. Test stvarnog brokera:
[committedHttpMoveArrivesThroughRealArtemis](../backend/src/test/java/rs/tabllo/CollaborationIT.java);
dva pregledača i izolacija:
[Playwright](../frontend/e2e/collaboration.spec.js).

## Zahtevi predmeta i dokazi

| Zahtev | Implementacija i dokaz |
|---|---|
| 1. ORM i trajna baza | JPA entiteti u domain, Hibernate, PostgreSQL; SQL V1/V2, verify-restore.ps1 i restart provera u PROVERE.md |
| 2. Konkurentan isti dokument | @Version po Task-u; mappingAndStaleHttpConflictReturnCurrentSnapshot, simultaneousTransactionsHaveExactlyOneWinner, differentTasksCanCommitTogether |
| 3. Broker i perzistencija | TaskEventPublisher AFTER_COMMIT, relay i pravi Artemis; committedHttpMoveArrivesThroughRealArtemis + E2E |
| 4. Odvojene grupe | Članstva i destinacije po tabli; HTTP/STOMP zabrane i E2E sa četiri sesije, dve disjunktne grupe |
| 5. Prikaz prema ulozi | TaskCard, Creator select kontrole, Member „Moj zadatak“ i dostupni prelazi; E2E proverava razlike |
| 6. Ograničenja modela | Početni To Do, assignee članstvo, FK parovi, State i Strategy; TaskRulesTest i HTTP negativni scenariji |
| 7. Tri obrasca | Stvarne domenske klase, gore navedeni UML, jedinični testovi i pozivi sa ekrana |

## Atributi kvaliteta

- **Konzistentnost:** @Version i uslovi u bazi čuvaju prvi commit; test trke ima
  tačno jednog pobednika. Verzija po zadatku dopušta nezavisne izmene.
- **Privatnost:** imenik je opt-in, članstvo se proverava na HTTP-u i svakoj
  pretplati; testovi skrivene osobe i neovlašćenog SUBSCRIBE-a.
- **Razumljivost i održavanje:** četiri sloja, mala domenska pravila i isti tok
  komandi; cena je dodatna struktura i ručno DTO mapiranje.
- **Odzivnost:** push događaji bez periodičnog polling-a; E2E blokira dodatni GET
  i ipak vidi promenu. **Oporavak:** resync nakon reconnect-a, proveren u E2E.
- **Prenosivost:** Compose i fiksirane direktne verzije; prvi build i lokalne
  provere zavise od dostupnosti Docker-a i interneta za preuzimanja.

Za tačne rezultate pogledati [PROVERE.md](PROVERE.md), a za demonstraciju
[TESTIRANJE.md](TESTIRANJE.md). Granice pouzdanosti opisane su u [ODLUKE.md](ODLUKE.md).
