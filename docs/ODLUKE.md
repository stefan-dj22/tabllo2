# Tehničke odluke

- Java 21, Spring Boot 3.5.7 (Hibernate i Flyway kroz njegov BOM), Maven 3.9.9, PostgreSQL 17.6, Artemis 2.40.0. Java 21 je u [podržanom opsegu za Boot 3.5](https://docs.spring.io/spring-boot/3.5/system-requirements.html).
- Jedan backend; HTTP za komande, [Spring STOMP relay](https://docs.spring.io/spring-framework/reference/web/websocket/stomp/handle-broker-relay.html) za pravi Artemis. Broker nema javno izložene portove.
- Opaque bearer token, SHA-256 sažetak u bazi, rok 12 sati. Browser čuva token u sessionStorage; nema auth kolačića. Lozinke su BCrypt. CSRF je isključen jer se autentikacija ne šalje automatski kolačićem.
- Uloge su članstva po tabli. Zaseban Creator nije globalna korisnička uloga.
- Lista je jedini izvor faze. @Version štiti svaki Task, a ne celu tablu.
- SQL migracije su obnovljiva šema i demo podaci. Flyway ih primenjuje na praznu bazu.
- Događaj se šalje tek posle commit-a. Baza je trajni izvor; broker prenosi obaveštenja aktivnim pretplatnicima. Nema trajnog outbox-a u prvoj verziji: prekid između commit-a i slanja zahteva ponovnu sinhronizaciju. Klijent učitava stanje posle povezivanja.
- Lokalni Compose koristi javne demo lozinke i loopback port. Za javni server potrebni su HTTPS, zasebne tajne i ograničenje pokušaja prijave.
