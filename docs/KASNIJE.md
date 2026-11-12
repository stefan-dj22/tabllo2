# Evidencija za kasniju procenu

Ovo nije deo prve verzije: korisničko uređivanje lista, bodovi zahtevnosti,
grupisanje zadataka i korisnički nivoi prioriteta.

Odloženo je i ručno razrešavanje konflikta sa žutim uzvičnikom, potvrdom faze i
mogućnošću direktnog Done ↔ To Do prelaza. Prva verzija vraća 409, prikazuje
aktuelan zadatak i dozvoljava novu odluku samo kroz susedni prelaz.

Tehničko proširenje za pouzdaniju isporuku: trajni transactional outbox sa
ponavljanjem slanja. Trenutni AFTER_COMMIT listener i resync su jednostavniji,
ali ne garantuju isporuku obaveštenja pri padu procesa između commit-a i slanja.
