# Obnova baze i trajnost

Izvor istine su SQL datoteke:
[V1 šema](../backend/src/main/resources/db/migration/V1__schema.sql) i
[V2 demo podaci](../backend/src/main/resources/db/migration/V2__demo.sql).
Flyway ih automatski primenjuje pri prvom startu na praznoj bazi.
Hibernate koristi `ddl-auto: validate`: proverava mapiranje i ne prepravlja šemu.

## Provera SQL obnove bez brisanja radne baze

Uz pokrenut Compose, iz PowerShell-a:

```powershell
./scripts/verify-restore.ps1
```

Skripta kreira zasebnu privremenu bazu, izvršava obe SQL datoteke, proverava
6 korisnika / 2 table / 6 lista / 7 zadataka / 4 članstva / 1 poziv i uklanja
samo svoju privremenu bazu. Obična produkciona obnova koristi Flyway ili kompletan
dump; nemojte ručno uneti šemu u radnu bazu bez Flyway istorije.

## Rezervna kopija postojećeg stanja

Komande rade i u PowerShell-u; izlaz se ne preusmerava kroz njegov encoding:

```sh
docker compose exec -T db pg_dump -U tabllo -d tabllo --no-owner --no-acl -f /tmp/tabllo-backup.sql
docker compose cp db:/tmp/tabllo-backup.sql ./tabllo-backup.sql
```

Dump sadrži i Flyway istoriju i korisničke podatke. Čuvati privatno, van Git-a.
Za obnovu u zasebnu bazu:

```sh
docker compose exec -T db createdb -U tabllo tabllo_restored
docker compose cp ./tabllo-backup.sql db:/tmp/tabllo-backup.sql
docker compose exec -T db psql -U tabllo -d tabllo_restored -v ON_ERROR_STOP=1 -f /tmp/tabllo-backup.sql
```

Aplikacija može koristiti tu bazu postavljanjem DB_URL na
`jdbc:postgresql://db:5432/tabllo_restored` u Compose override fajlu.

## Čist demo početak

`docker compose down` čuva podatke. **`docker compose down -v` briše lokalnu
bazu i sve izmene.** Samo ako želite namerni reset, izvršite tu komandu pa
`docker compose up --build -d --wait`. Flyway ponovo kreira početni demo.

Artemis prenosi obaveštenja; trajno stanje je u PostgreSQL-u.
Ako menjate broker.xml na već napravljenom kontejneru, obnovite samo njegove
automatske volumene: `docker compose up -d --force-recreate --renew-anon-volumes broker`.
Ovo ne briše PostgreSQL volumen.

Model čuva sve podatke zahteva: korisnike i vidljivost, table, liste, zadatke sa
verzijama, članstva, pozive i sesijske tokene. FK na (list_id,table_id) sprečava
tuđu listu, FK na (table_id,assignee_id) sprečava tuđu odgovornu osobu.
Jedinstveni indeksi sprečavaju dupli pending poziv, duplo članstvo i više Creator-a.
