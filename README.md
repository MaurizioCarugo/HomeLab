# HomeHub

**HomeHub** is a self-hosted, modular, and customizable platform designed as a **Family Hub** for a single family or household. It brings together native everyday tools, a composable personal dashboard, household management, homelab monitoring, and integrations with specialized external services—without trying to replace mature software built for those specific roles[cite: 1].

> **Project status:** Active early development — Spring Boot modular monolith with account management, a shared Family Board (notes and tasks), and a shared shopping list; MySQL 8.x, Flyway migrations, and Docker Compose.

---

## Local setup

1. Copy `.env.example` to `.env` and replace every placeholder password for the runtime database account, Flyway account, and initial administrator.
2. Start the application and MySQL:
   ```powershell
   docker compose up --build
   ```
3. Open `http://localhost:8080/login` and sign in with the initial administrator username and password from `.env`. The administrator is created only on first startup; later starts do not require the bootstrap credentials.
4. Run the test suite:
   ```powershell
   .\mvnw.cmd test
   ```

The web/security tests use an isolated in-memory H2 database. A Testcontainers test runs the Flyway migration against MySQL 8.4 and checks database account privileges; it requires Docker.

### MySQL account privileges

The application connects as `MYSQL_USER` / `MYSQL_PASSWORD`, which has only `SELECT`, `INSERT`, `UPDATE`, and `DELETE`. Flyway uses the separate `HOMEHUB_MIGRATION_USER` / `HOMEHUB_MIGRATION_PASSWORD` account with the DDL privileges required for schema migrations.

For a **new, empty** MySQL volume, Compose runs `docker/mysql/01-provision-users.sh` during MySQL initialization to restrict the runtime account and provision the migration account. MySQL initialization scripts run only once, when the data directory is empty.

For an **existing** volume, preserve its data: do not run `docker compose down -v`. Add the migration account values to `.env`, stop the app, then apply the statements in [init-mysql.sql](./init-mysql.sql) as a MySQL administrator after replacing its password placeholders with the matching `.env` values. If you customized account names, adjust those identifiers too; escape quotes and backslashes as noted in the SQL file. The SQL grants Flyway its migration permissions and removes excess privileges from the runtime account without changing application data. Restart with `docker compose up -d` after the SQL succeeds.

---

## Core Principles

* **Standalone capability without isolation:** HomeHub works without external integrations; optional services enrich the experience but are never required to run the Core.
* **Don't reinvent mature tools:** simple, cross-cutting household features are built natively, while cloud storage, media streaming, photo libraries, smart home automation, and video surveillance remain delegated to dedicated tools.
* **Configurable per installation and per user:** each household can enable only what it needs, while each user has personal preferences, visibility rules (`SHARED` / `PRIVATE`), and their own personal dashboard.
* **Modular monolith & vertical slices:** a single Spring Boot application organized around clear module boundaries and delivered in working vertical increments.
* **Security by default:** least privilege, secrets outside source control, controlled API access, and versioned database migrations.

---

## Architecture & Tech Stack

The agreed first-release scope is documented in [docs/MVP_SCOPE.md](./docs/MVP_SCOPE.md).
The initial Family Board behavior and routes are specified in [docs/FAMILY_BOARD_FLOW.md](./docs/FAMILY_BOARD_FLOW.md).
The shared shopping-list behavior and routes are specified in [docs/SHOPPING_LIST_FLOW.md](./docs/SHOPPING_LIST_FLOW.md).
The responsive static layout draft is available in [docs/wireframes/family-board.html](./docs/wireframes/family-board.html).

* **Backend:** Java, Spring Boot, Spring Security, Spring Data JPA / Hibernate
* **Database & Migrations:** MySQL 8.x, Flyway (`src/main/resources/db/migration`)
* **Frontend:** Thymeleaf, JavaScript, CSS (responsive UI for desktop, tablet, and mobile)
* **Infrastructure & Deployment:** Docker and Docker Compose

### Logical Code Structure

```text
src/main/java/it/homehub/
├── HomeHubApplication.java
├── core/
│   ├── security/    # autenticazione web e configurazione Spring Security
│   └── users/       # utenti, ruoli e gestione account
├── modules/
│   └── family/
│       ├── board/   # note condivise, archivio e pagina Family Board
│       ├── shopping/ # lista della spesa condivisa
│       └── tasks/   # attività condivise, persistenza e flussi del modulo
└── web/             # pagine e controller trasversali

```

Questa è la struttura concreta delle slice implementate. Le aree `integrations/` e `shared/` verranno introdotte insieme alle rispettive feature, evitando package e classi vuoti. Per i futuri domini nativi, mantenere i confini per feature e aggiungere solo i componenti necessari a una feature verticale.

### Gestione utenti

Un amministratore con il permesso `USER_MANAGE` può aprire `/admin/users` per creare account `MEMBER` o `GUEST`, aggiornare profilo e ruolo, disattivare account e reimpostare password. Per creazione e reset l’applicazione genera una password temporanea, la mostra una sola volta nell’area admin e ne salva solo l’hash BCrypt. L’utente deve cambiarla al primo accesso; può poi cambiarla autonomamente verificando la password corrente. Una disattivazione o un reset fa scadere le sessioni già aperte.

Non sono previste registrazione pubblica, cancellazione definitiva degli account o assegnazione del ruolo `ADMIN` da questa schermata. Un amministratore non può disattivare sé stesso né l’ultimo amministratore attivo. I permessi vengono caricati dalle associazioni `role_permissions`: `ADMIN` gestisce gli account; `MEMBER` e `ADMIN` possono leggere e scrivere nella bacheca, mentre `GUEST` può solo leggere.

### Attività di famiglia

La bacheca condivisa è disponibile in `/family/tasks`. Gli account `MEMBER` e `ADMIN` possono creare, modificare e completare attività; `GUEST` può consultare tutte le attività senza modificarle. Titolo obbligatorio, descrizione e scadenza facoltative per le attività singole; l'assegnazione è opzionale e consentita solo a account attivi `MEMBER` o `ADMIN`.

Sono supportate ricorrenze giornaliere, settimanali e mensili. Le attività ricorrenti richiedono una scadenza e, al completamento, conservano l'occorrenza nello storico e creano la successiva. Le ricorrenze mensili mantengono il giorno originario anche dopo un mese più corto. Le attività completate non si riaprono e non si eliminano; per interrompere una serie si modifica la ricorrenza dell'attività aperta.

La Home mostra il conteggio globale delle attività aperte e fino a cinque scadenze nei prossimi sette giorni, incluse quelle già scadute. Le attività aperte senza scadenza sono incluse nel conteggio ma non nell'elenco delle scadenze.

### Lista della spesa condivisa

La lista unica per l'installazione è disponibile in `/family/shopping-list`. `ADMIN` e `MEMBER` possono aggiungere, rinominare, contrassegnare come acquistati/non acquistati e rimuovere i prodotti; `GUEST` ha accesso in sola lettura. Le voci acquistate restano visibili fino alla rimozione manuale. I nomi sono obbligatori e limitati a 160 caratteri; i duplicati sono ammessi.