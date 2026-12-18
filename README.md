# Tabllo

Aplikacija za timske zadatke: React, Spring Boot, Hibernate, PostgreSQL i stvarni
Apache Artemis broker. Projekat za Arhitekturu i projektovanje softvera.

## Pokretanje

Potreban je Docker Desktop sa Linux kontejnerima (ili Docker Engine i Compose v2).
Iz korena repozitorijuma:

```sh
docker compose up --build -d --wait
```

Otvorite **http://localhost:8080**. Prvi build preuzima zavisnosti i može potrajati.
`docker compose ps` prikazuje stanje, a `docker compose logs -f backend` backend log.
Zaustavljanje bez gubitka podataka: `docker compose down`.
PostgreSQL čuva stanje u volumenu `tabllo_postgres-data`.

### Pokretanje i zaustavljanje pomoću skripti

Za lakše pokretanje i zaustavljanje aplikacije dostupne su `start` i `stop` skripte u folderu `scripts/docker`.

Skripte postoje u dve varijante:
- `.bat` – za Windows.
- `.sh` – za Linux.

Za lakši pristup i dalju kastomizaciju, skripte se mogu kopirati direktno u root folder projekta.

## Demo nalozi

Lozinka za sve naloge: **Tabllo123!**

| Nalog | Uloga i početna tabla |
|---|---|
| ana@tabllo.test | Creator — Lansiranje proizvoda |
| marko@tabllo.test | Member — Lansiranje proizvoda |
| iva@tabllo.test | Creator — Studentska konferencija |
| luka@tabllo.test | Member — Studentska konferencija |
| nina@tabllo.test | Skriven nalog, čeka Anin poziv |
| petar@tabllo.test | Vidljiv u imeniku, bez početne table |

Uloga je po tabli: svaki nalog može da kreira novu tablu i bude njen Creator.
Ana/Iva/Nina su skrivene u imeniku; Marko/Luka/Petar su demo primeri uključenog
podešavanja. Podrazumevana vrednost u modelu i bazi je isključena.

Otvorite dva pregledača ili odvojene privatne sesije, prijavite Anu i Marka i
otvorite istu tablu. Ana može da uređuje svaki zadatak; Marko pomera samo svoje.
Kliknite **In Progress** na kartici. Druga sesija prikazuje promenu bez osvežavanja.
Iva i Luka mogu istovremeno raditi na drugoj tabli.

## Dokumentacija

- [Vodič za učenje: od klika do drugog pregledača](docs/VODIC.md)
- [Dokument za predaju: obrasci, UML i zahtevi predmeta](docs/OBRASCI.md)
- [Testovi i scenario odbrane](docs/TESTIRANJE.md)
- [SQL, obnova baze i trajnost](docs/BAZA.md)
- [Verzije, tehničke odluke i ograničenja](docs/ODLUKE.md)
- [API](docs/API.md) · [React ekran](docs/INTERFEJS.md)
- [Izvršene provere](docs/PROVERE.md) · [Ideje za kasnije](docs/KASNIJE.md)

## Testovi

Potreban je JDK 21; Maven Wrapper automatski preuzima Maven 3.9.9 i proverava checksum. Za integracione testove mora biti dostupan Docker.

```sh
./backend/mvnw -f backend/pom.xml test
./backend/mvnw -f backend/pom.xml verify
cd frontend
npm ci
npm test
npm run build
npx playwright install chromium
npm run test:e2e
```

Na Windows-u umesto `./backend/mvnw` koristite `./backend/mvnw.cmd`.
Za frontend je preporučen Node 22.20+. E2E koristi aplikaciju na localhost:8080;
integracioni testovi pokreću sopstvene PostgreSQL/Artemis kontejnere.
Testovi kreiraju nove table i ne zavise od redosleda prethodnih pokretanja.
E2E ostavlja svoje demonstracione table u lokalnoj bazi.

Istorija razvoja: `git log --oneline --reverse`. Pojedinačna celina:
`git show <commit>`. Trenutna razvojna grana je `main`.
