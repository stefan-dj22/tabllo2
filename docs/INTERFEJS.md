# React ekran

[App](../frontend/src/App.jsx) vodi prijavu, radni prostor i izbor table.
[Home](../frontend/src/Home.jsx) odvaja table Creator-a od pridruženih tabli i prikazuje pozive.
[Board](../frontend/src/Board.jsx) učitava tablu, povezuje STOMP i šalje komande.
TaskCard u istom fajlu prikazuje naziv, prioritet i osobu, a kontrole bira prema ulozi.
[Forme](../frontend/src/forms.jsx) kreiraju zadatak i poziv.

Posle potvrđene pretplate Board učitava aktuelan snimak. Za svaku karticu
[mergeTask](../frontend/src/taskState.js) prihvata samo višu verziju. Ovo važi i za
HTTP odgovor, konflikt i STOMP događaj. Zastareo snimak koji se završi posle novog
događaja spaja se preko mergeSnapshot, pa ne poništava novije stanje.
Dva [testa](../frontend/src/taskState.test.js) proveravaju upravo te trke.

Pokretanje provera: `cd frontend`, zatim `npm ci`, `npm test`, `npm run build`.
Playwright scenariji u posebnom commitu dopunjuju ove provere stvarnim pregledačima.
