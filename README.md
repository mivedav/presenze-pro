# Presenze Pro

[![iOS CI](https://github.com/mivedav/presenze-pro/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/mivedav/presenze-pro/actions/workflows/ci.yml)
[![Android CI](https://github.com/mivedav/presenze-pro/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/mivedav/presenze-pro/actions/workflows/android-ci.yml)

App per la gestione di presenze, abbonamenti, ingressi e corsi di una attività con più sedi (palestre, studi, centri sportivi, coworking, sale corsi), disponibile per **iOS/iPadOS** (SwiftUI + SwiftData), **Android** (Kotlin + Jetpack Compose + Room) e **Windows PC** (Kotlin + Compose Desktop), con interfaccia in italiano e importi in euro.

- Interfaccia completamente in **italiano**, importi in **euro**.
- **Solo dati locali** sul dispositivo: nessun server, nessun account, nessun tracciamento. L'app Android non ha nemmeno il permesso `INTERNET`; l'app PC non effettua richieste di rete.
- **Configurazione JSON versione 3 (selettiva) compatibile tra iOS, Android e PC**: scegli quali sezioni esportare (impostazioni attività, sedi, sale, istruttori, staff, piani, iscritti, abbonamenti, ingressi, pagamenti, corsi, lezioni, prenotazioni, registro attività); l'importazione sostituisce **solo le sezioni incluse** e lascia invariate tutte le altre. I riferimenti incrociati vengono validati sull'unione di dati importati e dati già presenti (se manca una sezione collegata l'importazione è bloccata e atomica). I file **v1/v2** restano importabili come configurazione completa. PIN, blocco app, biometria e permesso notifiche non vengono mai trasferiti.
- **Sincronizzazione offline telefono ↔ PC** tramite lo stesso file JSON: esporta dal telefono e importa sul PC (o viceversa) con anteprima, differenze per sezione, backup automatico e ripristino.
- **Excel (.xlsx)**: esportazione e importazione dell'elenco iscritti con tutti i dettagli (abbonamenti attivi, scadenze, accessi, pagamenti) ed esportazione dei corsi **per sede, per disciplina e per istruttore** (su PC: esportazione Excel iscritti/abbonamenti e corsi).
- Tessera QR dello studente **condivisibile via WhatsApp** (immagine badge con nome attività, nome iscritto, codice tessera e QR) su iPhone/iPad e Android.

> **Manuale utente (tutti gli utenti)**: **[MANUALE_UTENTE.pdf](MANUALE_UTENTE.pdf)** — guida stampabile in A4 con esempi pratici per titolare, reception, istruttori e studenti. Include l'**Appendice A** sull'aggiornamento Excel, l'**Appendice B** sulle novità 1.0.3 e l'**Appendice C** sulle novità **1.0.4** (configurazione selettiva JSON v3 e app PC Windows).
>
> **Guide di compilazione**: iOS → **[iOS/MAC_BUILD.md](iOS/MAC_BUILD.md)**; Android → **[Android/ANDROID_BUILD.md](Android/ANDROID_BUILD.md)**; PC Windows → **[PC/PC_BUILD.md](PC/PC_BUILD.md)**.
> Per pubblicare su GitHub e compilare automaticamente in cloud (GitHub Actions o Codemagic) vedi **[CI_SETUP.md](CI_SETUP.md)**.

---

## Funzionalità

Le funzioni principali sono comuni alle tre app; dove il PC si differenzia è indicato esplicitamente.

### Dashboard
- KPI in tempo reale: incasso di oggi, ingressi di oggi, abbonamenti attivi, abbonamenti in scadenza.
- **Schede KPI e grafico incassi cliccabili** (su mobile): aprono l'elenco di dettaglio con gli stessi filtri della Dashboard. Incassi: iscritto o ospite, importo, tipo, metodo, data/ora, sede, ricevuta. Ingressi: chi è entrato, orario, tipo, operatore, sede, importo e note. Abbonamenti attivi/in scadenza: iscritto, piano, ingressi residui, scadenza, stato e sede. Le righe collegate a un iscritto aprono la sua scheda.
- Grafico incassi degli ultimi 7 giorni.
- Avvisi su abbonamenti in scadenza e crediti in esaurimento, con accesso diretto alla scheda iscritto.
- Lezioni di oggi e azioni rapide: nuovo iscritto, ingresso singolo, nuovo abbonamento.
- Filtro per sede (tutte le sedi / singola sede).

### Check-in
- Ricerca manuale per nome, cognome, telefono o codice tessera (disponibile anche su PC, dove non è richiesto lo scanner fotocamera).
- Scansione **QR** della tessera con la fotocamera su iOS (VisionKit) e Android (CameraX + ML Kit offline), con fallback su iPad/simulatore.
- Verifica automatica dell'abbonamento valido per la sede selezionata.
- Registrazione ingresso con scalatura crediti (piani a ingressi) o ingressi illimitati (piani a tempo).
- Blocco ingressi duplicati nello stesso giorno e nella stessa sede (configurabile).
- Vendita al banco di ingresso singolo (iscritto o ospite) e nuovo abbonamento.
- Elenco degli ingressi di oggi per sede.

### Iscritti
- Anagrafica completa: nome, contatti, data di nascita, codice fiscale, note.
- Tessera con codice univoco, generazione automatica e **QR code** visualizzabile a schermo.
- Sedi abilitate per singolo iscritto, consensi GDPR e marketing.
- Filtri: tutti, attivi, in scadenza, senza abbonamento.
- Scheda iscritto con abbonamenti, ultimi ingressi, pagamenti (con esportazione ricevuta PDF su mobile), prenotazioni corsi.
- Azioni: check-in, vendita/rinnovo abbonamento, ingresso singolo, sospensione/riattivazione, annullamento, modifica, eliminazione.
- **Esporta iscritti in Excel** (iOS/Android): foglio `Iscritti` con anagrafica, contatti, sedi abilitate, consensi, stato, abbonamento attivo (piano, tipo, crediti residui/inclusi, inizio, scadenza, giorni residui, prezzo), abbonamenti attivi/totali, accessi totali e ultimi 30 giorni, ultimo accesso e totale pagato; più i fogli `Abbonamenti`, `Accessi` e `Pagamenti`. Su PC l'export Excel iscritti/abbonamenti è disponibile da **Report** (senza import Excel).
- **Importa iscritti da Excel** (iOS/Android): legge il foglio `Iscritti`, aggiorna gli iscritti esistenti (stesso codice tessera, codice fiscale o email), aggiunge i nuovi, crea automaticamente i piani mancanti e gli abbonamenti attivi indicati. Tutte le righe vengono validate prima di scrivere: se una riga non è valida l'importazione non modifica nulla ed elenca gli errori. L'operazione viene registrata nel registro attività.

### Abbonamenti e listino
- Piani **a ingressi** (crediti + validità opzionale) e **a tempo** (durata in giorni).
- Prezzo, tolleranza di scadenza (giorni di grazia), numero di sospensioni incluse, sedi valide, colore, note.
- Stato abbonamento calcolato in tempo reale: attivo, in scadenza, scaduto, esaurito, sospeso, annullato.
- Sospensione con congelamento dei giorni e riattivazione con proroga automatica della scadenza.
- Annullamento con conservazione dello storico.
- Elenco abbonamenti con filtri e azioni rapide.

### Calendario e corsi
- Calendario settimanale per sede con lezioni del giorno.
- Corsi ricorrenti: giorno della settimana, orario, durata, sala, istruttore, capienza, colore.
- Generazione automatica delle lezioni per le prossime settimane.
- Controllo conflitti in tempo reale: sovrapposizione sala, sovrapposizione istruttore, sovrapposizione iscritto.
- Prenotazioni con **lista d'attesa** automatica quando la lezione è completa e promozione del primo in attesa in caso di annullamento.
- Segna presente / assente, annulla lezione.
- **Esporta corsi in Excel** (iOS/Android) raggruppati **per sede**, **per disciplina** o **per istruttore**: foglio `Corsi` (sede, disciplina, istruttore e contatti, sala, giorno, orario, durata, capienza, stato, prossima lezione, lezioni future, prenotati, lista d'attesa, posti disponibili totali, occupazione media) e foglio `Riepilogo` con i totali per gruppo. Su PC l'export Excel corsi è disponibile da **Report** con raggruppamento per sede, disciplina o istruttore.
- Anagrafica istruttori con sedi di attività.

### Report e incassi
- Periodi: oggi, 7 giorni, mese, anno, intervallo personalizzato.
- Filtro per sede.
- KPI: incasso totale, ingressi, abbonamenti venduti, ingressi singoli, ticket medio, nuovi iscritti.
- Ripartizione incassi per metodo di pagamento e per sede.
- Occupazione delle lezioni con percentuale media.
- **Esportazione CSV** degli incassi (separatore `;`, compatibile con Excel italiano), **report PDF** e **Excel** iscritti/corsi.

### Impostazioni e sicurezza
- Nome attività e operatore in turno.
- Gestione sedi e sale (capienza, indirizzo, orari, prezzo ingresso singolo, colore).
- Staff e ruoli (titolare, reception, istruttore).
- Notifiche locali per scadenza abbonamenti (preavviso configurabile) e crediti bassi (su mobile).
- Blocco app con **PIN a 4 cifre** e sblocco biometrico (Face ID/Touch ID su iOS, impronta/volto su Android). Su PC non è previsto blocco con PIN: l'archivio è protetto dall'account Windows.
- **Configurazione e dati**: esporta/importa configurazione **JSON v3 selettiva** con scelta delle sezioni; vedi la sezione dedicata più sotto. Azzeramento dati e caricamento dati dimostrativi.
- Caricamento **dati dimostrativi** (2 sedi, 4 sale, 3 istruttori, 4 piani, 12 iscritti, abbonamenti, pagamenti, ingressi, 5 corsi con lezioni e prenotazioni).
- Registro attività (audit log) di check-in, vendite, sospensioni e modifiche.

---

## Configurazione JSON v3: export/import selettivo e sincronizzazione telefono ↔ PC

La versione **1.0.4** introduce il formato **JSON v3** con esportazione e importazione selettiva delle sezioni.

**Sezioni disponibili**: `settings` (impostazioni attività), `locations` (sedi), `rooms` (sale), `instructors` (istruttori), `staff`, `plans` (piani di abbonamento), `members` (iscritti), `memberships` (abbonamenti), `checkIns` (ingressi), `payments` (pagamenti), `courses` (corsi), `sessions` (lezioni), `bookings` (prenotazioni), `audits` (registro attività).

**Esportazione**
- Su iOS/Android: **Impostazioni → Configurazione e dati → Esporta configurazione** apre la scelta delle sezioni con pulsanti rapidi **Tutto**, **Base** (impostazioni, sedi, sale, istruttori, staff, piani) e **Iscritti e abbonamenti** (piani, iscritti, abbonamenti). Non si può esportare un file vuoto.
- Su PC: **Impostazioni → Sincronizza e backup → Esporta configurazione…** offre anche il preset **Operatività** (piani, iscritti, abbonamenti, ingressi, pagamenti, corsi, lezioni, prenotazioni), segnala le **sezioni collegate mancanti** e permette di includerle automaticamente.
- Il file contiene `version: 3`, `exportedAt`, `includedSections` e solo le sezioni selezionate.

**Importazione**
- Prima di importare viene mostrato un riepilogo con conteggi, sezioni incluse e conferma. Su PC l'anteprima mostra anche le **differenze per sezione** (aggiunti/rimossi/modificati) e gli eventuali problemi di riferimenti.
- Le sezioni incluse nel file vengono **sostituite integralmente** (comprese le rimozioni al loro interno); tutte le **sezioni non incluse restano invariate**.
- I riferimenti incrociati (es. abbonamenti → iscritti/piani/sede, prenotazioni → lezioni/iscritti, corsi → sedi/sale/istruttori) vengono validati sull'unione di dati importati + dati già presenti sul dispositivo. Se manca un riferimento l'importazione è **bloccata** senza modificare nulla; l'importazione resta **atomica** (rollback in caso di errore).
- Le impostazioni (`settings`) vengono sostituite solo se la sezione è inclusa; la sede selezionata viene validata contro le sedi effettive.
- I file **v1/v2** restano importabili come configurazione completa; un file v3 senza `includedSections` o con sezioni sconosciute viene rifiutato.
- **Cosa non viene mai trasferito**: PIN, blocco app, biometria, permesso notifiche e stato dei dati dimostrativi.

**Sincronizzazione con il PC**
1. **Telefono → PC**: esporta dal telefono le sezioni desiderate, trasferisci il file JSON sul PC e importalo da **Impostazioni → Sincronizza e backup → Importa configurazione…** (o dal primo avvio del PC). Controlla anteprima/differenze e conferma: prima dell'importazione il PC crea automaticamente un backup.
2. **PC → Telefono**: esporta dal PC le sezioni desiderate, trasferisci il file sul telefono e importalo da **Altro → Impostazioni → Configurazione e dati → Importa configurazione** (o dall'onboarding). Le sezioni non incluse restano invariate.
3. Sul PC i backup automatici (ultimi 20) sono ripristinabili da **Sincronizza e backup**; in modalità portabile l'archivio locale è in `dati\configurazione.json` accanto al JAR (con il JAR del progetto: `PC\app\build\compose\jars\dati\configurazione.json`).

> I file selettivi v3 richiedono Presenze Pro **1.0.4 o successivo** sui telefoni; i file v1/v2 restano compatibili. L'app PC supporta il formato v3 fin dalla prima versione.

---

## App PC Windows (cartella `PC/`)

- **Stack**: Kotlin + Compose Desktop (Material 3), kotlinx.serialization, JDK 21.
- **Archivio locale portabile (JAR)**: `dati\configurazione.json` accanto al JAR (dentro il progetto: `PC\app\build\compose\jars\dati\configurazione.json`), scritto in modo atomico, con backup automatici in `dati\backups\` (ultimi 20). L'app installata con **MSI/EXE** usa `%APPDATA%\PresenzePro\configurazione.json` e `%APPDATA%\PresenzePro\backups\`. La cartella dati può essere forzata con `PRESENZE_DATA_DIR` o `-Dpresenze.dataDir=...`.
- **Schermate**: Dashboard, Iscritti, Abbonamenti, Check-in, Corsi e calendario, Istruttori, Report, Impostazioni (Attività, Sedi, Sale, Piani, Staff, Sincronizza e backup).
- **Funzioni**: anagrafica e gestione iscritti, vendita/sospensione/riattivazione/annullamento abbonamenti, check-in con ricerca manuale o codice tessera, ingressi singoli, corsi/lezioni/prenotazioni con lista d'attesa, report con PDF/CSV/Excel, registro attività.
- **Non incluso**: scansione QR con fotocamera (non richiesta su desktop) e import Excel iscritti; il check-in avviene tramite ricerca manuale o codice tessera.
- **Compilazione e distribuzione**: vedi **[PC/PC_BUILD.md](PC/PC_BUILD.md)** (avvio con Gradle, test, JAR eseguibile, installer MSI/EXE con `jpackage`/WiX).

---

## Requisiti

- **iOS/iPadOS**: Mac con macOS Sonoma 14 o successivo, Xcode 15 o successivo, Homebrew e XcodeGen; target iOS 17+ universale iPhone + iPad.
- **Android**: Android 8.0+ (API 26+), compile/target SDK 36, JDK 17+ (JBR di Android Studio); nessun Play Store necessario (APK sideload).
- **PC**: Windows 10/11 a 64 bit, JDK 21; connessione solo al primo build per scaricare le dipendenze.

---

## Struttura del progetto

```
Presenze/
├── README.md
├── MANUALE_UTENTE.pdf           # Manuale d'uso stampabile (Appendici A, B, C)
├── CI_SETUP.md                  # GitHub + GitHub Actions / Codemagic
├── codemagic.yaml               # Workflow Codemagic (iOS)
├── .github/workflows/
│   ├── ci.yml                   # Workflow iOS (solo avvio manuale)
│   └── android-ci.yml           # Workflow GitHub Actions Android
├── iOS/                         # App iOS/iPadOS (SwiftUI + SwiftData)
│   ├── project.yml              # Configurazione XcodeGen
│   ├── MAC_BUILD.md             # Guida al build su Mac
│   ├── Presenze/
│   │   ├── App/                 # PresenzeApp, AppState, RootView
│   │   ├── Core/                # AppInfo, Theme, Extensions, Components, Keychain, BiometricAuth
│   │   ├── Models/              # @Model SwiftData (Location, Member, Membership, Activity, Course...)
│   │   ├── Services/            # Check-in, abbonamenti, corsi, report, Excel, PDF, backup, notifiche, seed
│   │   ├── Features/            # Onboarding, Dashboard, CheckIn, Members, Subscriptions, Calendar, Courses, Reports, Settings
│   │   └── Resources/           # Info.plist, Assets.xcassets
│   └── PresenzeTests/           # Test XCTest (SwiftData in memoria)
├── Android/                     # App Android nativa (Kotlin + Compose + Room)
│   ├── ANDROID_BUILD.md
│   ├── settings.gradle.kts, build.gradle.kts, gradle.properties
│   ├── gradle/libs.versions.toml
│   └── app/
│       ├── build.gradle.kts
│       └── src/
│           ├── main/java/com/presenzepro/app/
│           │   ├── app/         # ViewModel, preferenze, PIN/biometria, QR, condivisione
│           │   ├── core/        # Formattazione euro/date
│           │   ├── data/        # Entità Room, DAO, database, flusso dati
│           │   ├── domain/      # Enum, errori, estensioni di dominio
│           │   ├── services/    # Check-in, abbonamenti, corsi, report, PDF, backup, notifiche
│           │   └── ui/          # Tema, componenti Compose, schermate
│           ├── main/res/        # Icone, temi, FileProvider
│           └── test/java/       # Test JUnit/Robolectric (53 test)
└── PC/                          # App desktop Windows (Kotlin + Compose Desktop)
    ├── PC_BUILD.md
    ├── settings.gradle.kts, build.gradle.kts, gradle.properties
    └── app/
        ├── build.gradle.kts
        └── src/
            ├── main/kotlin/com/presenzepro/pc/
            │   ├── Main.kt     # Finestra, primo avvio, navigazione
            │   ├── core/       # Models, Backup JSON v3, ConfigStore, Services, Exporters
            │   └── ui/         # Dashboard, Iscritti, Abbonamenti, Check-in, Corsi, Istruttori, Report, Impostazioni, ConfigSync
            └── test/kotlin/com/presenzepro/pc/CoreTests.kt  # 21 test JUnit 5
```

---

## Primo avvio

1. **Onboarding** in due passaggi (mobile): nome attività, prima sede, città, prezzo ingresso singolo; poi PIN (opzionale ma consigliato), Face ID/Touch ID, notifiche e dati dimostrativi. Nel primo passaggio puoi toccare **Importa configurazione** per ripristinare subito un file esportato da un altro dispositivo o dal PC (anche parziale: sostituisce solo le sezioni incluse).
2. Alla fine dell'onboarding viene creata la prima sede e, se selezionato, caricato il dataset dimostrativo.
3. L'app si blocca con PIN/biometria quando torna in background e all'apertura (su mobile).
4. **Su PC**: al primo avvio scegli **Importa configurazione dal telefono**, **Carica dati dimostrativi** oppure **Inizia da zero**.

Per ripartire da zero: **Altro → Impostazioni → Azzera tutti i dati** su mobile; **Impostazioni → Sincronizza e backup → Azzera tutti i dati** su PC.

---

## Regole di business principali

| Area | Regola |
|---|---|
| Check-in con abbonamento a ingressi | Scala 1 credito; se i crediti sono 0 l'abbonamento risulta esaurito. |
| Check-in con abbonamento a tempo | Nessun consumo di crediti; valido fino alla scadenza (+ giorni di grazia). |
| Doppio ingresso | Bloccato se l'iscritto ha già un ingresso oggi nella stessa sede (opzione attiva di default). |
| Sede | Un abbonamento è valido solo nelle sedi previste dal piano (nessuna selezione = tutte le sedi). |
| Ingresso singolo | Crea un pagamento con ricevuta e un check-in; può essere venduto anche a un ospite senza anagrafica. |
| Sospensione | Consente di congelare l'abbonamento; alla riattivazione i giorni di sospensione vengono aggiunti alla scadenza. Numero massimo di sospensioni definito dal piano. |
| Scadenza | Un abbonamento è "in scadenza" quando mancano 7 giorni o meno; "scaduto" dopo la fine dei giorni di grazia. |
| Prenotazioni corsi | Controllo sovrapposizione oraria dell'iscritto; se la lezione è piena l'iscritto va in lista d'attesa; l'annullamento di un confermato promuove il primo in attesa. |
| Conflitti lezione | Sala e istruttore non possono essere impegnati in due lezioni sovrapposte. |

---

## Dati, privacy e backup

- Su iOS i dati sono salvati in un database **SwiftData locale**; su Android in **Room**; su PC in un file JSON locale portabile `dati\configurazione.json` accanto al JAR (con fallback in `%APPDATA%\PresenzePro` se la cartella non è scrivibile) con scrittura atomica.
- Il PIN non è mai salvato in chiaro: su iOS è memorizzato solo l'hash SHA-256 nel **Portachiavi**; su Android l'hash cifrato con chiave nel **Keystore**.
- Non vengono effettuate richieste di rete.
- La **configurazione JSON v3** include solo le sezioni scelte (intero database e/o preferenze portabili: nome attività, operatore, preavviso scadenza, soglia crediti bassi, blocco ingressi duplicati, sede selezionata). Si esporta/importa da **Impostazioni → Configurazione e dati** oppure dall'onboarding su mobile, e da **Impostazioni → Sincronizza e backup** su PC. Prima dell'importazione viene mostrato un riepilogo (e su PC le differenze per sezione); l'operazione è atomica e su PC viene creato sempre un backup automatico. PIN, blocco app, biometria, permesso notifiche e dati dimostrativi non vengono trasferiti.
- Le ricevute, i report PDF e i file Excel/CSV sono generati localmente e condivisi/salvati sul dispositivo; nessun dato viene inviato in rete.

> **Nota fiscale**: le ricevute generate sono documenti interni di cortesia ("Ricevuta interna non valida ai fini fiscali"). Per la normativa fiscale italiana (corrispettivi elettronici, fatturazione) utilizzare i canali previsti.

---

## App Android

La cartella `Android/` contiene l'app nativa Android con parità funzionale rispetto all'iOS:

- **Stack**: Kotlin, Jetpack Compose (Material 3), Room, CameraX + ML Kit barcode scanning (offline), ZXing, WorkManager, BiometricPrompt, PDF `PdfDocument`.
- **Sicurezza**: nessun permesso `INTERNET`; PIN salvato come hash cifrato con Android Keystore; blocco con PIN o impronta/volto; configurazione JSON v3 selettiva compatibile con iOS e PC (esportabile da Impostazioni con scelta sezioni o importabile dall'onboarding con anteprima e conferma).
- **QR e WhatsApp**: dalla scheda dell'iscritto si genera la tessera QR (badge PNG) e la si invia via WhatsApp con didascalia pronta, oppure la si salva in galleria. In reception l'operatore la scansiona da **Check-in → scanner QR**.
- **Installazione**: nessun Play Store, si installa l'APK di debug direttamente sul proprio telefono. Istruzioni complete in **[Android/ANDROID_BUILD.md](Android/ANDROID_BUILD.md)**.

---

## App PC Windows

La cartella `PC/` contiene l'app desktop nativa per Windows con parità funzionale rispetto ai telefoni (dashboard, iscritti, abbonamenti, check-in, corsi e calendario, istruttori, report, impostazioni, sincronizzazione configurazione), con le differenze indicate sopra (nessuno scanner QR fotocamera, nessun PIN app, export Excel/PDF/CSV senza import Excel).

- **Stack**: Kotlin + Compose Desktop (Material 3), kotlinx.serialization, JUnit 5.
- **Dati**: `dati\configurazione.json` accanto al JAR + backup in `dati\backups\` (JAR portabile); `%APPDATA%\PresenzePro\configurazione.json` + `backups\` se installato con MSI/EXE.
- **Installer Windows**: `PC\dist\Presenze Pro 1.0.4 Setup.msi` (generato localmente, escluso da Git) installabile su qualsiasi PC Windows 10/11 a 64 bit senza installare Java.
- **Compilazione e distribuzione**: **[PC/PC_BUILD.md](PC/PC_BUILD.md)**.

---

## Compilazione in cloud (GitHub Actions / Codemagic)

- **GitHub Actions (iOS)**: `.github/workflows/ci.yml` genera il progetto con XcodeGen, compila per simulatore e dispositivo (senza firma) ed esegue i test su un runner macOS. Il workflow è avviabile **solo manualmente** (`workflow_dispatch`) per non compilare iOS a ogni push. Nessun segreto richiesto.
- **GitHub Actions (Android)**: `.github/workflows/android-ci.yml` parte automaticamente su push/PR che modificano `Android/`: esegue i test unitari, compila l'APK di debug e lo pubblica come artifact `presenze-pro-android-debug` su un runner Ubuntu. Nessun segreto richiesto.
- **Codemagic**: `codemagic.yaml` contiene il workflow `ios-ci` (build + test) e il workflow opzionale `ios-testflight` per firmare e pubblicare su TestFlight.
- **PC**: build e test si eseguono in locale con Gradle (vedi `PC/PC_BUILD.md`).

Istruzioni complete, comandi per il primo push e configurazione della firma: **[CI_SETUP.md](CI_SETUP.md)**.

---

## Test

### Android

I test unitari Android (JUnit 4 + Robolectric, database Room in memoria) sono **53**:

```powershell
cd Android
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

- `CheckInServiceTests` (8): scalatura crediti, piani a tempo, blocco duplicati, assenza abbonamento, crediti esauriti, sede errata, ingresso ospite, filtri ingressi di oggi.
- `SubscriptionServiceTests` (9): vendita, scadenze, giorni di grazia, avvisi di scadenza, sospensione/riattivazione con proroga, annullamento, scelta miglior abbonamento.
- `SchedulingServiceTests` (8): generazione lezioni, conflitti sala/istruttore, capienza e lista d'attesa con promozione, sovrapposizione iscritto, presenze/assenze, lezione annullata.
- `ReportingServiceTests` (5): filtri, totali, ticket medio, ripartizione per metodo e sede, andamento giornaliero, conteggio ingressi, occupazione.
- `BackupServiceTests` (9): round-trip esporta/importa, rifiuto di file non validi senza toccare i dati esistenti, export/preview/sostituzione atomica, compatibilità v1/v2, rifiuto versioni future, validazione preferenze, export selettivo v3 con sezioni non incluse invariate, rifiuto import parziale con riferimenti mancanti, validazione `includedSections`.
- `XlsxArchiveTests` (4): scrittura/lettura tabelle, valori vuoti e caratteri speciali, sharedStrings e tipi Excel, errori in italiano su file non validi.
- `MemberExcelServiceTests` (8): export completo con tutti i fogli e dettagli, import con creazione di iscritto/piano/abbonamento e audit, aggiornamento idempotente, round-trip senza duplicati, ricerca per codice fiscale/email, atomicità su righe non valide, duplicati e intestazioni mancanti.
- `CourseExcelServiceTests` (2): export per sede con statistiche e riepilogo, export per disciplina e per istruttore.

### iOS

I test unitari XCTest (**54**) usano uno store SwiftData in memoria e coprono le stesse aree (inclusi 10 casi `BackupServiceTests` per v3, v2/v1, export/import selettivo, riferimenti combinati e validazione preferenze).

Esecuzione da terminale (dopo `xcodegen generate`, dalla cartella `iOS/`):

```bash
xcodebuild test -project Presenze.xcodeproj -scheme Presenze \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

(oppure `Cmd+U` in Xcode; scegliere un simulatore disponibile nella propria installazione).

### PC

I test del core PC sono **21** (JUnit 5 + kotlin-test), con database/archivio temporaneo:

```powershell
cd PC
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:test --console=plain --no-daemon
```

Coprono: codec JSON v3/v2/v1, `includedSections`, export/import selettivo, riferimenti combinati, dipendenze tra sezioni, diff per sezione, servizi check-in/abbonamenti/corsi, esportatori PDF/CSV/XLSX, `ConfigStore` atomico con backup e ripristino, cartella portabile `dati\` accanto al JAR e override della cartella dati.

---

## Limiti noti

- La scansione QR richiede un dispositivo con fotocamera; nel simulatore iOS e sull'app PC è disponibile solo la ricerca manuale/codice tessera. L'app PC non include lo scanner fotocamera.
- Le notifiche locali sono disponibili su iOS/Android e richiedono il permesso dell'utente; non sono previste su PC.
- L'app PC non include il blocco con PIN né l'import Excel iscritti; l'export Excel/PDF/CSV è disponibile da **Report**.
- L'app non gestisce corrispettivi elettronici né sincronizzazione multi-dispositivo in tempo reale: la sincronizzazione avviene offline tramite file JSON v3 (selettivo) con anteprima, validazione e backup.
- Il progetto iOS è stato aggiornato e revisionato nei sorgenti senza compilatore Swift locale: in `iOS/MAC_BUILD.md` è descritto il ciclo rapido di correzione in caso di errori di compilazione alla prima build su Mac.
- L'installer MSI/EXE del PC viene generato con `packageMsi`/`packageExe` usando un JDK 21 con `jpackage` (e WiX per l'MSI); in alternativa è disponibile il JAR eseguibile (`PC/PC_BUILD.md`). L'MSI non è firmato digitalmente: al primo avvio su un altro PC Windows può mostrare l'avviso SmartScreen.
