# Evidencija za kasniju procenu

Ovo nije deo prve verzije: korisničko uređivanje lista, bodovi zahtevnosti,
grupisanje zadataka i korisnički nivoi prioriteta.

Odloženo je i ručno razrešavanje konflikta sa žutim uzvičnikom, potvrdom faze i
mogućnošću direktnog Done ↔ To Do prelaza. Prva verzija vraća 409, prikazuje
aktuelan zadatak i dozvoljava novu odluku samo kroz susedni prelaz.

Tehničko proširenje za pouzdaniju isporuku: trajni transactional outbox sa
ponavljanjem slanja. Trenutni AFTER_COMMIT listener i resync su jednostavniji,
ali ne garantuju isporuku obaveštenja pri padu procesa između commit-a i slanja.

## Izlazak Member-a i uklanjanje sa table

Zabeleženo 11. decembra 2026. na zahtev korisnika. Status: za kasniju
implementaciju; funkcionalnost još nije dodata.

- Member može da napusti tablu na kojoj je učesnik.
- Creator može da ukloni Member-a sa svoje table.
- Creator ne može ovim radnjama da napusti tablu ili ukloni sebe. Prenos
  vlasništva i brisanje table ostaju van ovog zahteva.

**Predlog ponašanja, za potvrdu pre implementacije:** svi zadaci osobe koja
odlazi, uključujući Done zadatke, prelaze na Creator-a. Potvrda izlaska ili
uklanjanja treba jasno da navede ovaj prenos. Time svaki zadatak zadržava
jednu odgovornu osobu koja pripada tabli. Alternativa je zabrana izlaska dok
Creator ručno ne preraspodeli sva zaduženja, ali to otežava samostalan izlazak.

Ovo je promena srednjeg obima, ne samo dodavanje dva dugmeta:

- Baza vezuje odgovornu osobu za članstvo preko stranog ključa
  `(table_id, assignee_id)`. Zaduženja se moraju preneti pre brisanja članstva,
  u istoj transakciji. Izmene zadataka moraju poštovati `@Version`; ne koristiti
  masovni SQL upis koji zaobilazi optimističko zaključavanje.
- Trenutno se WebSocket pravo proverava pri SUBSCRIBE-u. Potrebno je ukinuti
  i već aktivne pretplate uklonjene osobe, tako da posle potvrđenog uklanjanja
  više ne dobija događaje te table. Samo skrivanje table u React-u nije dovoljno.
- Izlazak/uklanjanje treba uskladiti sa istovremenim komandama i novim
  zaduženjima, da ranije provereno članstvo ne dopusti izmenu nakon uklanjanja.
- Preostali učesnici dobijaju osvežena zaduženja i spisak članova. Osoba koja
  je izašla vraća se na pregled bez te table; drugim tablama i dalje pristupa.
  Ponovni pristup zahteva novi poziv i prihvatanje.

Mesta za promenu: `TableService`, `TaskService`, upravljanje STOMP sesijama u
infrastrukturi, API i React ekran table. Potrebni su integracioni i E2E testovi
za dobrovoljan izlazak, uklanjanje od strane Creator-a, odbijanje tuđeg ili
Member zahteva za uklanjanje druge osobe, prenos zadataka, trku sa izmenom,
zabranu HTTP pristupa i prestanak poruka na već otvorenoj pretplati.
