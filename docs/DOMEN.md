# Domensko jezgro

Prvi korak implementacije uvodi Table, TaskList, Task, AppUser, Membership i Invitation.
Task dobija fazu iz svoje liste. State proverava susedne prelaze, Strategy bira pravo
Creator-a ili Member-a na konkretnoj tabli, a Command izvršava pomeranje, prioritet ili zaduženje.

[TaskRulesTest](../backend/src/test/java/rs/tabllo/domain/TaskRulesTest.java) ima 13 provera:
devet kombinacija prelaza, oba pravila prava nad istim zadatkom, izvršavanje komandi,
početnu/pripadajuću listu i ponovljen odgovor na poziv.

Pokretanje: `mvn -f backend/pom.xml test` (JDK 21, Maven 3.9.9).
Detaljan UML i putanja kroz aplikaciju slede u [obrascima](OBRASCI.md) i [vodiču](VODIC.md).
