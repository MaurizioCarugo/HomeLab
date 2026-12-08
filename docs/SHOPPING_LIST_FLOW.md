# Flusso lista della spesa condivisa

## Scopo

Una singola lista persistente per installazione, consultabile da tutti gli utenti autorizzati.

## Rotte

| Metodo | Rotta | Comportamento |
| --- | --- | --- |
| `GET` | `/family/shopping-list` | Mostra le voci da acquistare e quelle acquistate |
| `POST` | `/family/shopping-list/items` | Aggiunge un prodotto |
| `GET` | `/family/shopping-list/items/{id}/edit` | Apre il form di modifica |
| `POST` | `/family/shopping-list/items/{id}` | Rinomina il prodotto |
| `POST` | `/family/shopping-list/items/{id}/toggle` | Alterna lo stato acquistato |
| `POST` | `/family/shopping-list/items/{id}/remove` | Rimuove il prodotto |

## Permessi e regole

- `ADMIN` e `MEMBER` possono leggere e modificare la lista.
- `GUEST` può leggere, ma non può accedere ai form o inviare modifiche.
- La lista è unica per installazione; non ci sono liste separate o assegnazioni.
- Ogni prodotto ha un nome obbligatorio di massimo 160 caratteri. I duplicati sono ammessi.
- Le voci da acquistare sono mostrate prima di quelle acquistate.
- L'acquisto non rimuove la voce: resta nella sezione “Acquistati” fino alla rimozione manuale.
- L'aggiunta, la rinomina, il cambio di stato e la rimozione sono persistenti.

## Criteri di accettazione

1. Un membro può aggiungere, rinominare, contrassegnare/ripristinare e rimuovere una voce.
2. Una voce acquistata resta visibile e può essere riportata tra quelle da acquistare.
3. Guest può consultare le voci, ma i controlli di modifica non sono mostrati e le richieste di scrittura sono rifiutate.
4. Una lista senza voci mostra uno stato vuoto comprensibile.
5. I valori non validi sono rifiutati con un errore visibile, senza creare o aggiornare una voce.
