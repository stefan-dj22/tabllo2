# Tabllo · Specifikacija prve verzije

Tabllo je aplikacija za dogovor tima o tome ko radi na kom zadatku i dokle je stigao. Namenjena je projektu iz predmeta Arhitektura i projektovanje softvera. Prioriteti su brzo dobijanje upotrebljivog rešenja i mogućnost da student sam prati i objasni njegov kod.

## Šta korisnik radi

1. Prijavljuje se mejlom i lozinkom. Pripremiti test naloge. Početni ekran sadrži pozive na čekanju, dugme za kreiranje table i odvojene grupe tabli koje je korisnik kreirao i kojima se pridružio.
2. Svaki korisnik može da kreira tablu i time postaje njen jedini Creator. Uloga važi po tabli. Nova tabla dobija tri uređene liste: To Do, In Progress i Done. U kodu i dokumentaciji koristiti imena Table, TaskList i Task.
3. Creator poziva korisnika izborom iz imenika ili unosom njegove cele mejl adrese. Vidljivost u imeniku je korisničko podešavanje, početno isključeno. Skriveni nalog se ne pojavljuje u listi ni u predlozima. Obe putanje kreiraju isti poziv unutar aplikacije.
4. Pozvani vidi ime pošiljaoca i naziv table. Prihvatanjem dobija ulogu Member i pristup tabli. Odbijanjem zatvara poziv. Sprečiti duple aktivne pozive i duplo članstvo, uključujući ponovljeno prihvatanje istog poziva.
5. Creator dodaje zadatak u To Do, unosi naziv i bira jednu odgovornu osobu među učesnicima table. Prioritet je Low, Medium ili High, početno Medium. Creator može da promeni zaduženje, prioritet i fazu svakog zadatka. Member vidi sve zadatke svoje table i menja fazu samo svog zadatka.
6. Kartica prikazuje naziv, prioritet i odgovornu osobu. Creator ima komande za uređivanje. Member na svojim karticama vidi oznaku „Moj zadatak“ i komande za dostupne prelaze. Za promenu faze dovoljna su dugmad. Liste pripadaju konkretnoj tabli. Zadatak u svakom trenutku pripada jednoj od njih.
7. Dozvoljeni su samo susedni prelazi u oba smera. Server proverava prava, pripadnost tabli i prelaz za svaku izmenu. Član druge table ne može da učita sadržaj niti da se pretplati na događaje te table.

## Kada dva korisnika rade istovremeno

Svaki Task ima verziju. Svaki zahtev za njegovu izmenu nosi verziju koju je korisnik video. Backend proverava tu verziju i koristi optimističko zaključavanje u bazi. Dve izmene iste verzije daju jedan uspeh i jedan konflikt. Drugi korisnik dobija aktuelno stanje i kratku poruku. Izmene različitih zadataka na istoj tabli mogu obe da uspeju.

Nakon potvrđene transakcije emitovati događaj za odgovarajuću tablu preko stvarnog Artemis brokera. Svi povezani ovlašćeni korisnici vide rezultat bez ručnog osvežavanja. Posle ponovnog povezivanja klijent učitava aktuelno stanje. Zastareo događaj ne sme da vrati karticu na stariju verziju.

## Arhitektura i tri projektna obrasca

Jedan Spring Boot backend, organizovan u slojeve za ulazne zahteve, slučajeve upotrebe, domen i infrastrukturu. React šalje komande preko HTTP-a. Spring Data JPA i Hibernate čuvaju podatke u PostgreSQL-u. Spring prosleđuje događaje između Artemis brokera i prijavljenih klijenata preko STOMP-a i WebSocket-a. Za svaku pretplatu proveriti članstvo. Klijent šalje nameru za izmenu serveru, a obaveštenja o uspešnim izmenama objavljuje backend.

| Obrazac | Posao u domenu | Šta pokazati u kodu i na odbrani |
|---|---|---|
| State | Trenutna faza određuje dozvoljene sledeće faze zadatka. | Task delegira proveru objektu trenutnog stanja. Iz To Do moguć je odlazak u In Progress. Iz In Progress moguće je otići u To Do ili Done. Stanje izvesti iz faze liste kojoj zadatak pripada, da postojeći podaci imaju jedan izvor istine. |
| Strategy | Uloga na konkretnoj tabli bira pravilo za rad sa zadatkom. | Isti poziv za proveru prava koristi pravilo za Creator ili Member. Pravilo za Member proverava i odgovornu osobu. Testirati oba pravila nad istim zadatkom. |
| Command | Radnje nad zadatkom predstavljene su izvršivim domenskim komandama. | Pomeranje zadatka i promena prioriteta prolaze kroz isti poziv za izvršenje. Svaka konkretna komanda poziva odgovarajuće ponašanje zadatka. HTTP zahtev mapira se na komandu, a aplikacioni sloj vodi transakciju, proveru verzije i čuvanje. |

Ovo su tri različite odgovornosti. Na primeru pomeranja kartice prikazati koja komanda stiže, čije se pravo proverava i koja promena faze je dozvoljena. Za svaki obrazac dokumentovati konkretne učesnike, razlog izbora i cenu dodatne strukture. Arhitekturni pregled posebno objašnjava slojeve i publish/subscribe komunikaciju.

## Veza sa zahtevima predmeta i provera

| Zahtev | Dokaz u gotovom rešenju |
|---|---|
| 1. Objekti domena u bazi preko mapera | Hibernate mapiranja i PostgreSQL. Posle ponovnog pokretanja ostaju table, liste, zadaci, korisnici, članstva, pozivi i podešavanje vidljivosti. |
| 2. Konkurentan rad na istom dokumentu | Dva korisnika iste table menjaju različite zadatke. Test dve izmene iste verzije dokazuje da se prva prihvaćena izmena čuva. |
| 3. Komunikacija preko brokera i perzistencija | Modul za upis i objavljivanje potvrđene promene. Praćenje jednog događaja kroz pravi Artemis do drugog pregledača. |
| 4. Više odvojenih grupa | Dve table, dve disjunktne grupe u isto vreme. Svaka vidi izmene samo na svojoj tabli. |
| 5. Prikaz elemenata prema ulozi | Ista tabla sa listama, zadacima, osobama i prioritetima u sesijama Creator i Member. Uporediti komande i isticanje sopstvenih zadataka. |
| 6. Ograničenja modela | Kreiranje u početnoj fazi, odgovorna osoba pripada tabli, prelazi zavise od trenutne faze i prava osobe koja menja zadatak. |
| 7. Tri domenska projektna obrasca | State, Strategy i Command u radnim putanjama aplikacije. Dokument sa UML dijagramom za svaki obrazac i linkovima do implementacije. |

## Testovi

- **Jedinični, JUnit 5.** Stvarna domenska pravila bez baze i brokera. Pokriti sve susedne prelaze i preskakanje faze, uloge i zaduženje, kao i izvršenje komandi.
- **Integracioni, Spring Boot Test i Testcontainers.** Proveriti mapiranje sa stvarnim PostgreSQL-om, konflikt zastarelog klijenta i trku dve transakcije, kao i uspeh izmena različitih zadataka. Proveriti obe vrste poziva, privatnost imenika i pristup pre i posle prihvatanja. Proveriti da nedozvoljen HTTP pristup i STOMP pretplata bivaju odbijeni. Za stvarnu putanju poruke koristiti Artemis.
- **E2E, Playwright.** U odvojenim sesijama Creator pomera karticu, Member odmah vidi novu fazu, a druga grupa istovremeno radi na svojoj tabli. Proveriti izolaciju i razlike u prikazu uloga. Za proveru privatnosti koristiti i pokušaj nedozvoljene pretplate iz integracionog testa.

## Predaja i vodič za učenje

Repozitorijum za GitHub sadrži izvorni kod, obnovljivu bazu (SQL šema i demo podaci ili provereni SQL dump), dokument o tri obrasca sa UML dijagramima i vodič na srpskom, latinicom. Pripremiti test podatke za dve odvojene grupe i dovoljno zadataka za demonstraciju konkurentnosti.

README je početna tačka za pokretanje aplikacije, test naloge i kratak demo. Vodič prvo daje pregled na jednom ekranu, zatim putanju jedne izmene od klika do drugog pregledača. Za dublje čitanje koristiti kratke povezane stranice ili sklopive odeljke, sa linkovima do konkretnih fajlova. Navesti šta svaki sloj radi, šta broker prenosi, kada se stanje trajno čuva i kako se ponaša sistem posle konflikta. Uz svaku vrstu testa dati jednostavno objašnjenje, kada je korisna, link do jednog testa, komandu i tumačenje rezultata. Povezati ključne izbore sa atributima kvaliteta i dokazom iz testa ili demonstracije.

## Evidencija ideja za kasniju procenu

Korisničko uređivanje lista, bodovi za zahtevnost, grupisanje zadataka i korisnički definisani nivoi prioriteta. Ručno razrešavanje konflikta označavalo bi karticu žutim uzvičnikom. Pri razrešenju korisnik bi mogao da potvrdi fazu ili izabere drugu, uključujući direktan prelaz između Done i To Do u oba smera. O ovim idejama odlučiti posle prve verzije, na osnovu koristi i složenosti.
