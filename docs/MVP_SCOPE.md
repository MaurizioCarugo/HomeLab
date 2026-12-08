# Perimetro del primo MVP

## Obiettivo

Consegnare un HomeHub utilizzabile da una famiglia per autenticarsi, consultare una pagina iniziale e collaborare su una bacheca condivisa con note e attività e su una lista della spesa. Il MVP deve funzionare senza integrazioni esterne.

## Funzionalita richieste

### Accesso e account

- Login e logout.
- Ruoli richiesti per il flusso MVP: `ADMIN` e `MEMBER`.
- L'amministratore iniziale e gli account devono essere gestiti in modo sicuro, senza registrazione pubblica.
- L'amministratore puo gestire gli account; i membri possono usare i contenuti condivisi secondo i permessi applicativi.

### Home e dashboard iniziale

- Una pagina iniziale autenticata per l'utente.
- Riepilogo essenziale delle attivita aperte e delle prossime scadenze.
- Nessun editor di layout, dashboard multiple o catalogo di widget configurabile nel primo MVP.

### Family Board condivisa

- Note visibili agli utenti autorizzati dell'installazione e possibilita di evidenziare quelle importanti.
- Attivita condivise con titolo, descrizione facoltativa, stato, assegnatario facoltativo e scadenza facoltativa.
- Creazione, modifica e completamento delle attivita secondo il ruolo.
- Nessuna separazione tra contenuti personali e condivisi nel primo MVP: i contenuti del Family Board sono condivisi.

### Lista della spesa condivisa

- Una sola lista per installazione, condivisa tra gli utenti autorizzati.
- Ogni voce contiene il nome del prodotto e lo stato acquistato/non acquistato.
- `ADMIN` e `MEMBER` possono aggiungere, rinominare, contrassegnare e rimuovere voci.
- `GUEST` può consultare la lista senza modificarla.
- Le voci acquistate restano visibili fino alla rimozione manuale; i nomi duplicati sono consentiti.

## Fuori dal perimetro MVP

- Veicoli, manutenzione domestica, HomeLab e integrazioni esterne.
- Contenuti privati, dashboard multiple, layout configurabile, plugin e notifiche multi-canale.
- Il ruolo `GUEST` non e un requisito di accettazione del MVP. E gia presente nell'implementazione attuale come accesso in sola lettura; non va rimosso, ma non deve ampliare il perimetro richiesto.

## Criteri di accettazione

1. L'installazione si avvia con la procedura documentata e non richiede servizi esterni.
2. Un amministratore iniziale puo accedere e gestire gli account senza registrazione pubblica.
3. Un utente autenticato raggiunge la pagina iniziale e vede un riepilogo coerente con le attivita persistite.
4. Admin e Member autorizzati possono lavorare sulle attivita condivise; le richieste non autorizzate vengono rifiutate.
5. Le note condivise possono essere consultate e quelle importanti sono distinguibili.
6. Attivita, note e permessi persistono dopo il riavvio dell'applicazione.
7. Test automatici coprono autenticazione, autorizzazioni e i flussi principali di lettura/scrittura.
8. La lista della spesa condivisa mantiene lo stato delle voci; Guest legge ma non modifica.

## Stato rilevato nel repository

Gia implementati: bootstrap dell'amministratore, login, gestione account e ruoli, home con riepilogo delle attivita, pagina Family Board, note condivise con evidenziazione e archiviazione reversibile, flussi di creazione/modifica/completamento delle attivita, e lista della spesa condivisa. Sono presenti anche funzioni aggiuntive, tra cui accesso Guest in sola lettura e ricorrenze.

La suite automatizzata verifica migrazioni MySQL, autenticazione, autorizzazioni e ciclo di vita delle note. Restano da validare con gli utenti la resa visuale definitiva e l'esperienza su un'installazione Docker Compose con i propri dati.

## Contratti di dettaglio

- Il flusso, i ruoli, le rotte e il ciclo di vita delle note sono definiti in [FAMILY_BOARD_FLOW.md](./FAMILY_BOARD_FLOW.md).
- Il flusso e le regole della lista della spesa sono definiti in [SHOPPING_LIST_FLOW.md](./SHOPPING_LIST_FLOW.md).
- Le attivita mantengono gli stati attuali `OPEN` e `COMPLETED`; la priorita e rinviata.
- Gli aspetti visuali e responsive restano da definire nei wireframe.
- Errori di validazione e stati senza contenuti devono essere mostrati in modo esplicito, preservando i valori inseriti nei form.

Le ricorrenze sono gia implementate: mantenerle funzionanti, ma non ampliare ulteriormente questa capacita finche non sono consolidati i flussi base.
