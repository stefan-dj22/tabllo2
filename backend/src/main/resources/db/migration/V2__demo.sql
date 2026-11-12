CREATE EXTENSION IF NOT EXISTS pgcrypto;
INSERT INTO app_users(id,email,name,password_hash,directory_visible) VALUES
 (1,'ana@tabllo.test','Ana Petrović',crypt('Tabllo123!',gen_salt('bf',10)),false),
 (2,'marko@tabllo.test','Marko Jovanović',crypt('Tabllo123!',gen_salt('bf',10)),true),
 (3,'iva@tabllo.test','Iva Nikolić',crypt('Tabllo123!',gen_salt('bf',10)),false),
 (4,'luka@tabllo.test','Luka Ilić',crypt('Tabllo123!',gen_salt('bf',10)),true),
 (5,'nina@tabllo.test','Nina Savić',crypt('Tabllo123!',gen_salt('bf',10)),false),
 (6,'petar@tabllo.test','Petar Marić',crypt('Tabllo123!',gen_salt('bf',10)),true);
INSERT INTO tables(id,name,creator_id) VALUES (1,'Lansiranje proizvoda',1),(2,'Studentska konferencija',3);
INSERT INTO memberships(table_id,user_id,role) VALUES (1,1,'CREATOR'),(1,2,'MEMBER'),(2,3,'CREATOR'),(2,4,'MEMBER');
INSERT INTO task_lists(id,table_id,phase,position) VALUES
 (1,1,'TODO',0),(2,1,'IN_PROGRESS',1),(3,1,'DONE',2),
 (4,2,'TODO',0),(5,2,'IN_PROGRESS',1),(6,2,'DONE',2);
INSERT INTO tasks(id,table_id,list_id,title,assignee_id,priority) VALUES
 (1,1,1,'Pripremiti početnu stranicu',2,'HIGH'),
 (2,1,1,'Napisati plan lansiranja',1,'MEDIUM'),
 (3,1,2,'Istražiti potrebe korisnika',2,'MEDIUM'),
 (4,1,3,'Dogovoriti cilj projekta',1,'LOW'),
 (5,2,4,'Pripremiti program konferencije',4,'HIGH'),
 (6,2,4,'Kontaktirati predavače',3,'MEDIUM'),
 (7,2,5,'Pronaći prostor',4,'LOW');
INSERT INTO invitations(table_id,sender_id,recipient_id,status) VALUES (1,1,5,'PENDING');
SELECT setval(pg_get_serial_sequence('app_users','id'),6);
SELECT setval(pg_get_serial_sequence('tables','id'),2);
SELECT setval(pg_get_serial_sequence('task_lists','id'),6);
SELECT setval(pg_get_serial_sequence('tasks','id'),7);
