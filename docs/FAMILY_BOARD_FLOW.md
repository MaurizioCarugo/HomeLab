# Contratto del flusso Family Board

## Scopo e perimetro

Il Family Board e il punto di accesso condiviso alle note familiari e alle attivita. Non introduce contenuti privati, permessi per singolo elemento o dipendenze da servizi esterni.

Ruoli:

- `ADMIN` e `MEMBER`: possono leggere e scrivere contenuti condivisi.
- `GUEST`: puo leggere, ma non creare, modificare, evidenziare, archiviare o ripristinare.
- Utente anonimo: viene reindirizzato al login secondo la configurazione di sicurezza esistente.

`GUEST` e mantenuto per compatibilita con l'implementazione attuale, ma non e un requisito necessario per considerare completo il primo MVP.

## Navigazione e pagine

| Metodo e percorso | Comportamento |
| --- | --- |
| `GET /family/board` | Pagina unificata con note attive e una sezione Attivita che riusa i dati e i comportamenti correnti. |
| `GET /family/board/notes/new` | Form per una nuova nota; disponibile solo ad Admin e Member. |
| `POST /family/board/notes` | Crea una nota condivisa. |
| `GET /family/board/notes/archived` | Elenco delle note archiviate e azioni di ripristino. |
| `GET /family/board/notes/{id}/edit` | Form di modifica della nota. |
| `POST /family/board/notes/{id}` | Aggiorna titolo, contenuto e indicatore evidenziata. |
| `POST /family/board/notes/{id}/archive` | Archivia la nota senza eliminarla definitivamente. |
| `POST /family/board/notes/{id}/restore` | Ripristina la nota nell'elenco attivo. |

Le rotte esistenti per le attivita rimangono valide:

- `GET /family/tasks` elenca le attivita.
- `GET /family/tasks/new` e `POST /family/tasks` creano un'attivita.
- `GET /family/tasks/{id}/edit` e `POST /family/tasks/{id}` modificano un'attivita aperta.
- `POST /family/tasks/{id}/complete` completa un'attivita aperta.

La pagina unificata deve collegarsi alla lista e ai form task esistenti, evitando di duplicare la logica di gestione delle attivita. Le operazioni che modificano dati usano POST e la protezione CSRF gia adottata dall'applicazione.

## Note condivise

### Dati

- Titolo obbligatorio, massimo 160 caratteri.
- Contenuto facoltativo, massimo 5000 caratteri.
- Indicatore `highlighted` per evidenziare una nota.
- Stato attiva/archiviata; le note archiviate non vengono cancellate dal database.
- Autore e timestamp di creazione/ultimo aggiornamento.

I limiti di titolo e contenuto seguono quelli gia usati nel form delle attivita; possono essere rivisti con una decisione esplicita, senza cambiare il perimetro funzionale.

### Regole

- Le note attive sono visibili a tutti gli utenti autenticati autorizzati.
- Admin e Member possono creare e modificare tutte le note condivise, non solo quelle create personalmente.
- Admin e Member possono evidenziare, archiviare e ripristinare le note.
- L'archiviazione e reversibile; non e prevista eliminazione definitiva nel primo MVP.
- Le note archiviate sono escluse dalla vista standard e raggiungibili dalla vista dedicata.
- La vista principale mostra prima le note evidenziate; a parita di evidenza, ordina dalla piu recente modifica alla meno recente.
- Dopo un salvataggio riuscito si torna alla pagina Family Board con un messaggio di conferma. Gli errori di validazione mantengono i valori inseriti.

## Attivita condivise

Il contratto conserva il comportamento gia implementato; non si aggiungono priorita o nuove transizioni di stato in questa fase.

- Campi: titolo obbligatorio (massimo 160 caratteri), descrizione facoltativa (massimo 5000), scadenza facoltativa per attivita singole, assegnatario facoltativo e ricorrenza opzionale.
- Stati: `OPEN` e `COMPLETED`.
- Admin e Member possono creare, modificare e completare attivita.
- Guest puo consultare le attivita senza modificarle.
- Le attivita completate non sono modificabili. Il completamento conserva l'occorrenza nello storico; per le ricorrenze viene creata la successiva.
- Le assegnazioni sono consentite solo a utenti attivi con ruolo Admin o Member.
- Le ricorrenze giornaliere, settimanali e mensili sono gia supportate e vanno preservate, senza ampliarne le opzioni.

## Home

La Home rimane distinta dalla pagina Family Board e mantiene il riepilogo esistente:

- conteggio globale delle attivita aperte;
- fino a cinque attivita in scadenza entro sette giorni, comprese quelle gia scadute;
- link per aprire il Family Board.

## Criteri di accettazione

1. Un utente autenticato raggiunge `/family/board` e vede note attive e attivita condivise.
2. Admin e Member possono creare e modificare note; Guest puo leggerle ma ogni tentativo di scrittura viene rifiutato.
3. Le note evidenziate si distinguono e compaiono prima delle altre nella vista attiva.
4. Archiviare una nota la nasconde dalla vista standard senza eliminarla; dalla vista archivio Admin e Member possono ripristinarla.
5. Campi non validi mostrano errori comprensibili e preservano i valori del form.
6. Le attivita esistenti continuano a creare, modificare e completare secondo le stesse regole e autorizzazioni.
7. Un utente anonimo non puo leggere o modificare dati del Family Board.
8. Test automatici coprono permessi, ciclo di vita delle note e regressione dei flussi task.

## Wireframe e comportamento responsive

La bozza statica e disponibile in [wireframes/family-board.html](./wireframes/family-board.html), con gli stili condivisi in [family-board.css](../src/main/resources/static/css/family-board.css). Mostra la composizione desktop e mobile, oltre alle varianti vuota, sola lettura e archivio. La pagina applicativa e [board.html](../src/main/resources/templates/family/board.html), con form e archivio note nelle viste adiacenti.

Da confermare durante la revisione visuale: forma definitiva dell'evidenza, densita delle liste, icone e presentazione del riepilogo task.
