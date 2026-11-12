# API i komunikacija

Sve putanje počinju sa `/api`. Osim prijave, potreban je header
`Authorization: Bearer <token>`. Prijava vraća token i javne podatke korisnika.

| Metod i putanja | Radnja |
|---|---|
| POST /auth/login | `{email,password}` |
| GET /auth/me; POST /auth/logout | Trenutni korisnik; poništavanje tokena |
| PUT /me/visibility | `{visible:true}` |
| GET /directory | Samo vidljivi nalozi, bez trenutnog korisnika |
| GET /tables; POST /tables | Moje table; kreiranje sa `{name}` |
| GET /tables/{id} | Liste, zadaci, učesnici, moja uloga |
| POST /tables/{id}/invitations | `{userId}` iz imenika ili `{email}`, isključivo jedno |
| GET /invitations | Moji pozivi na čekanju |
| POST /invitations/{id}/response | `{accept:true}` ili `false` |
| POST /tables/{id}/tasks | `{title,assigneeId,priority}`; priority je opciono MEDIUM |
| POST /tables/{id}/tasks/{taskId}/commands | MOVE, PRIORITY ili ASSIGN sa verzijom |

Primer komande: `{"type":"MOVE","version":0,"phase":"IN_PROGRESS"}`.
PRIORITY koristi `priority`, ASSIGN koristi `assigneeId`. Izmena bez stvarne promene
vrednosti odbija se sa 422. HTTP 403 znači nedovoljno prava; 409 uz `current`
znači konflikt zadatka, a 422 nedozvoljeno domensko pravilo.

WebSocket endpoint je `/ws`. STOMP CONNECT nosi isti Authorization header.
Jedina dozvoljena pretplata je `/topic/tables/{id}` za tablu čiji ste učesnik.
Wildcards, druge destinacije i svaki klijentski SEND su odbijeni.
Backend posle commit-a šalje `{tableId,task}`; Task sadrži novu verziju.
Artemis potvrda SUBSCRIBE-a prethodi učitavanju svežeg HTTP snimka.

[CollaborationIT](../backend/src/test/java/rs/tabllo/CollaborationIT.java) proverava
10 integracionih scenarija sa pravim PostgreSQL i Artemis kontejnerima.
Pokretanje: `mvn -f backend/pom.xml verify`. Docker mora raditi.
Testovi ne koriste Compose demo bazu, već svoje izolovane kontejnere.
