# Presenze Pro

[![iOS CI](https://github.com/mivedav/presenze-pro/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/mivedav/presenze-pro/actions/workflows/ci.yml)
[![Android CI](https://github.com/mivedav/presenze-pro/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/mivedav/presenze-pro/actions/workflows/android-ci.yml)

App nativa per la gestione di presenze, abbonamenti, ingressi e corsi di una attività con più sedi (palestre, studi, centri sportivi, coworking, sale corsi), disponibile per **iOS/iPadOS** (SwiftUI + SwiftData) e **Android** (Kotlin + Jetpack Compose + Room) con le stesse funzionalità.

- Interfaccia completamente in **italiano**, importi in **euro**.
- **Solo dati locali** sul dispositivo: nessun server, nessun account, nessun tracciamento. L'app Android non ha nemmeno il permesso `INTERNET`.
- iOS senza dipendenze esterne (SwiftUI, SwiftData, Charts, VisionKit, LocalAuthentication, UserNotifications, CoreImage, PDFKit/UIKit); Android con AndroidX/Compose/Room/CameraX/ML Kit (scansione QR offline) e ZXing.
- Target **iOS 17+** universale iPhone + iPad; **Android 8.0+ (API 26+)**, compile/target SDK 36.
- **Configurazione completa JSON versione 2 compatibile tra iOS e Android**: esporta da un telefono e importa sull'altro sedi, istruttori, staff, iscritti, abbonamenti, ingressi, pagamenti, corsi, prenotazioni e preferenze portabili; anteprima con riepilogo e conferma prima di sostituire i dati, importazione atomica, compatibilità con i file versione 1. Importabile anche dal primo passaggio dell'onboarding.
- **Excel (.xlsx)**: esportazione e importazione dell'elenco iscritti con tutti i dettagli (abbonamenti attivi, scadenze, accessi, pagamenti) ed esportazione dei corsi **per sede, per disciplina e per istruttore**.
- Tessera QR dello studente **condivisibile via WhatsApp** (immagine badge con nome attività, nome iscritto, codice tessera e QR).

> **Manuale utente (tutti gli utenti)**: **[MANUALE_UTENTE.pdf](MANUALE_UTENTE.pdf)** — guida stampabile in A4 con esempi pratici per titolare, reception, istruttori e studenti. Include l'**Appendice A** sull'aggiornamento Excel (export/import iscritti ed export corsi per sede, disciplina e istruttore) e l'**Appendice B** sulle novità della versione **1.0.3** (configurazione completa tra dispositivi e Dashboard interattiva).
>
> **Guide di compilazione**: iOS → **[MAC_BUILD.md](MAC_BUILD.md)**; Android → **[ANDROID_BUILD.md](ANDROID_BUILD.md)**.
> Per pubblicare su GitHub e compilare automaticamente in cloud (GitHub Actions o Codemagic) vedi **[CI_SETUP.md](CI_SETUP.md)**.

---

## Funzionalità

### Dashboard
- KPI in tempo reale: incasso di oggi, ingressi di oggi, abbonamenti attivi, abbonamenti in scadenza.
- **Schede KPI e grafico incassi cliccabili** (con freccia): aprono l'elenco di dettaglio con gli stessi filtri della Dashboard. Incassi: iscritto o ospite, importo, tipo, metodo, data/ora, sede, ricevuta. Ingressi: chi è entrato, orario, tipo, operatore, sede, importo e note. Abbonamenti attivi/in scadenza: iscritto, piano, ingressi residui, scadenza, stato e sede. Le righe collegate a un iscritto aprono la sua scheda.
- Grafico incassi degli ultimi 7 giorni (Swift Charts).
- Avvisi su abbonamenti in scadenza e crediti in esaurimento, con accesso diretto alla scheda iscritto.
- Lezioni di oggi e azioni rapide: nuovo iscritto, ingresso singolo, nuovo abbonamento.
- Filtro per sede (tutte le sedi / singola sede).

### Check-in
- Ricerca manuale per nome, cognome, telefono o codice tessera.
- Scansione **QR** della tessera con la fotocamera (VisionKit `DataScannerViewController`), con fallback su iPad/simulatore.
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
- Scheda iscritto con abbonamenti, ultimi ingressi, pagamenti (con esportazione ricevuta PDF), prenotazioni corsi.
- Azioni: check-in, vendita/rinnovo abbonamento, ingresso singolo, sospensione/riattivazione, annullamento, modifica, eliminazione.
- **Esporta iscritti in Excel**: foglio `Iscritti` con anagrafica, contatti, sedi abilitate, consensi, stato, abbonamento attivo (piano, tipo, crediti residui/inclusi, inizio, scadenza, giorni residui, prezzo), abbonamenti attivi/totali, accessi totali e ultimi 30 giorni, ultimo accesso e totale pagato; più i fogli `Abbonamenti`, `Accessi` e `Pagamenti`.
- **Importa iscritti da Excel**: legge il foglio `Iscritti`, aggiorna gli iscritti esistenti (stesso codice tessera, codice fiscale o email), aggiunge i nuovi, crea automaticamente i piani mancanti e gli abbonamenti attivi indicati. Tutte le righe vengono validate prima di scrivere: se una riga non è valida l'importazione non modifica nulla ed elenca gli errori. L'operazione viene registrata nel registro attività.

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
- **Esporta corsi in Excel** raggruppati **per sede**, **per disciplina** o **per istruttore**: foglio `Corsi` (sede, disciplina, istruttore e contatti, sala, giorno, orario, durata, capienza, stato, prossima lezione, lezioni future, prenotati, lista d'attesa, posti disponibili totali, occupazione media) e foglio `Riepilogo` con i totali per gruppo.
- Anagrafica istruttori con sedi di attività.

### Report e incassi
- Periodi: oggi, 7 giorni, mese, anno, intervallo personalizzato.
- Filtro per sede.
- KPI: incasso totale, ingressi, abbonamenti venduti, ingressi singoli, ticket medio, nuovi iscritti.
- Ripartizione incassi per metodo di pagamento e per sede.
- Occupazione delle lezioni con percentuale media.
- **Esportazione CSV** degli incassi (separatore `;`, compatibile con Excel italiano) e **report PDF** condivisibile.

### Impostazioni e sicurezza
- Nome attività e operatore in turno.
- Gestione sedi e sale (capienza, indirizzo, orari, prezzo ingresso singolo, colore).
- Staff e ruoli (titolare, reception, istruttore).
- Notifiche locali per scadenza abbonamenti (preavviso configurabile) e crediti bassi.
- Blocco app con **PIN a 4 cifre** salvato come hash SHA-256 nel Portachiavi e sblocco con **Face ID / Touch ID**.
- **Configurazione e dati**: esporta/importa configurazione completa JSON v2 (sedi, sale, istruttori, staff, iscritti, piani, abbonamenti, ingressi, pagamenti, corsi, prenotazioni, registro attività e preferenze portabili: nome attività, operatore, preavviso scadenza, soglia crediti bassi, blocco duplicati e sede selezionata). Prima di importare viene mostrato un riepilogo con i conteggi e una conferma; l'importazione valida tutto il file e sostituisce i dati in un'unica operazione. PIN, blocco app, biometria, permesso notifiche e dati dimostrativi restano sul dispositivo. Azzeramento dati.
- Caricamento **dati dimostrativi** (2 sedi, 4 sale, 3 istruttori, 4 piani, 12 iscritti, abbonamenti, pagamenti, ingressi, 5 corsi con lezioni e prenotazioni).
- Registro attività (audit log) di check-in, vendite, sospensioni e modifiche.

---

## Requisiti

- Mac con **macOS Sonoma 14 o successivo**.
- **Xcode 15 o successivo** (gratuito dall'App Store).
- **Homebrew** e **XcodeGen** per generare il progetto (vedi `MAC_BUILD.md`).
- Per il test su dispositivo fisico: Apple ID personale (gratuito) o account Apple Developer.
- La scansione QR con fotocamera funziona solo su iPhone/iPad reali; nel simulatore si usa la ricerca manuale.

---

## Struttura del progetto

```
Presenze/
├── project.yml                  # Configurazione XcodeGen
├── MAC_BUILD.md                 # Guida al build su Mac
├── ANDROID_BUILD.md             # Guida al build Android e installazione APK
├── CI_SETUP.md                  # GitHub + GitHub Actions / Codemagic
├── MANUALE_UTENTE.pdf           # Manuale d'uso stampabile (tutti gli utenti, esempi pratici, Appendici A e B)
├── codemagic.yaml               # Workflow Codemagic (build, test, TestFlight)
├── .github/workflows/ci.yml     # Workflow iOS (solo avvio manuale)
├── .github/workflows/android-ci.yml  # Workflow GitHub Actions Android
├── README.md
├── android/                     # App Android nativa (Kotlin + Compose + Room)
│   ├── settings.gradle.kts
│   ├── build.gradle.kts
│   ├── gradle.properties
│   ├── gradle/libs.versions.toml
│   └── app/
│       ├── build.gradle.kts
│       └── src/
│           ├── main/java/com/presenzepro/app/
│           │   ├── MainActivity.kt, PresenzeApp.kt, PresenzeApplication.kt
│           │   ├── app/         # ViewModel, preferenze, PIN/biometria, QR, condivisione
│           │   ├── core/        # Formattazione euro/date
│           │   ├── data/        # Entità Room, DAO, database, flusso dati
│           │   ├── domain/      # Enum, errori, estensioni di dominio
│           │   ├── services/    # Check-in, abbonamenti, corsi, report, PDF, backup, notifiche
│           │   └── ui/          # Tema, componenti Compose, schermate
│           ├── main/res/        # Icone, temi, FileProvider
│           └── test/java/       # Test JUnit/Robolectric (50 test)
├── Presenze/
│   ├── App/
│   │   ├── PresenzeApp.swift    # Entry point, ModelContainer SwiftData
│   │   ├── AppState.swift       # Preferenze, PIN, toast, blocco app
│   │   └── RootView.swift       # Onboarding / blocco / tab principali
│   ├── Core/
│   │   ├── AppInfo.swift        # Nome, versione e build mostrati nell'app
│   │   ├── Theme.swift          # Palette e colori di stato
│   │   ├── Extensions.swift     # Formattazione euro/date, helper
│   │   ├── Components.swift     # Componenti UI riutilizzabili
│   │   ├── KeychainStore.swift  # Portachiavi per hash PIN
│   │   └── BiometricAuth.swift  # Face ID / Touch ID
│   ├── Models/                  # @Model SwiftData
│   │   ├── Enums.swift
│   │   ├── Location.swift       # Location, Room
│   │   ├── Member.swift
│   │   ├── Membership.swift     # MembershipPlan, Membership
│   │   ├── Activity.swift       # CheckIn, Payment, AuditLog
│   │   └── Course.swift         # Instructor, Course, CourseSession, Booking, StaffUser
│   ├── Services/
│   │   ├── CheckInService.swift
│   │   ├── SubscriptionService.swift
│   │   ├── SchedulingService.swift
│   │   ├── ReportingService.swift
│   │   ├── ReceiptService.swift # Ricevute PDF, report PDF, CSV
│   │   ├── XlsxArchive.swift    # Lettura/scrittura file Excel (.xlsx) senza librerie esterne
│   │   ├── MemberExcelService.swift # Export/import Excel iscritti con abbonamenti, accessi e pagamenti
│   │   ├── CourseExcelService.swift # Export Excel corsi per sede, disciplina o istruttore
│   │   ├── QRService.swift
│   │   ├── NotificationService.swift
│   │   ├── BackupService.swift
│   │   ├── SeedData.swift
│   │   └── AppError.swift       # Errori localizzati + AuditService
│   ├── Features/
│   │   ├── Onboarding/          # OnboardingView, LockView
│   │   ├── Dashboard/           # DashboardView, DashboardDetailView (dettagli KPI cliccabili)
│   │   ├── CheckIn/             # CheckInView, CheckInSheet, SellViews, ScannerView
│   │   ├── Members/             # MembersView, MemberDetailView, MemberFormView, MemberPickerSheet
│   │   ├── Subscriptions/       # PlansView, MembershipsView
│   │   ├── Calendar/            # CalendarView, SessionDetailView, SessionFormView
│   │   ├── Courses/             # CoursesView, InstructorsView
│   │   ├── Reports/
│   │   └── Settings/            # SettingsView, LocationsView (sedi, sale, staff)
│   └── Resources/
│       ├── Info.plist
│       └── Assets.xcassets      # AppIcon, AccentColor
└── PresenzeTests/               # Test unitari (XCTest, SwiftData in memoria)
```

---

## Primo avvio

1. **Onboarding** in due passaggi: nome attività, prima sede, città, prezzo ingresso singolo; poi PIN (opzionale ma consigliato), Face ID/Touch ID, notifiche e dati dimostrativi. Nel primo passaggio puoi toccare **Importa configurazione** per ripristinare subito un file esportato da un altro dispositivo.
2. Alla fine dell'onboarding viene creata la prima sede e, se selezionato, caricato il dataset dimostrativo.
3. L'app si blocca con PIN/biometria quando torna in background e all'apertura.

Per ripartire da zero: **Altro → Impostazioni → Azzera tutti i dati**.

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

- Tutti i dati sono salvati in un database **SwiftData locale** sul dispositivo.
- Il PIN non è mai salvato in chiaro: viene memorizzato solo l'hash SHA-256 nel **Portachiavi** (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
- Non vengono effettuate richieste di rete.
- La **configurazione completa JSON (versione 2)** include l'intero database (sedi, sale, istruttori, staff, iscritti, piani, abbonamenti, ingressi, pagamenti, corsi, lezioni, prenotazioni, registro attività) e le preferenze portabili (nome attività, operatore, preavviso scadenza, soglia crediti bassi, blocco ingressi duplicati, sede selezionata). Si esporta/importa da **Impostazioni → Configurazione e dati** oppure dall'onboarding; prima dell'importazione viene mostrato un riepilogo e l'operazione è atomica. PIN, blocco app, biometria, permesso notifiche e dati dimostrativi non vengono trasferiti.
- Le ricevute, i report PDF e i file Excel sono generati localmente e condivisi tramite il foglio di condivisione del dispositivo; nessun dato viene inviato in rete.

> **Nota fiscale**: le ricevute generate sono documenti interni di cortesia ("Ricevuta interna non valida ai fini fiscali"). Per la normativa fiscale italiana (corrispettivi elettronici, fatturazione) utilizzare i canali previsti.

---

## App Android

La cartella `android/` contiene l'app nativa Android con parità funzionale rispetto all'iOS:

- **Stack**: Kotlin, Jetpack Compose (Material 3), Room, CameraX + ML Kit barcode scanning (offline), ZXing, WorkManager, BiometricPrompt, PDF `PdfDocument`.
- **Sicurezza**: nessun permesso `INTERNET`; PIN salvato come hash cifrato con Android Keystore; blocco con PIN o impronta/volto; configurazione completa JSON v2 compatibile con iOS (esportabile da Impostazioni o importabile dall'onboarding con anteprima e conferma).
- **QR e WhatsApp**: dalla scheda dell'iscritto si genera la tessera QR (badge PNG) e la si invia via WhatsApp con didascalia pronta, oppure la si salva in galleria. In reception l'operatore la scansiona da **Check-in → scanner QR**.
- **Installazione**: nessun Play Store, si installa l'APK di debug direttamente sul proprio telefono. Istruzioni complete in **[ANDROID_BUILD.md](ANDROID_BUILD.md)**.

---

## Compilazione in cloud (GitHub Actions / Codemagic)

- **GitHub Actions (iOS)**: `.github/workflows/ci.yml` genera il progetto con XcodeGen, compila per simulatore e dispositivo (senza firma) ed esegue i test su un runner macOS. Il workflow è avviabile **solo manualmente** (`workflow_dispatch`) per non compilare iOS a ogni push. Nessun segreto richiesto.
- **GitHub Actions (Android)**: `.github/workflows/android-ci.yml` esegue i test unitari, compila l'APK di debug e lo pubblica come artifact `presenze-pro-android-debug` su un runner Ubuntu. Nessun segreto richiesto.
- **Codemagic**: `codemagic.yaml` contiene il workflow `ios-ci` (build + test) e il workflow opzionale `ios-testflight` per firmare e pubblicare su TestFlight.

Istruzioni complete, comandi per il primo push e configurazione della firma: **[CI_SETUP.md](CI_SETUP.md)**.

---

## Test

### Android

I test unitari Android (JUnit 4 + Robolectric, database Room in memoria) replicano gli stessi 50 casi dell'app iOS:

```powershell
cd android
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

- `CheckInServiceTests` (8): scalatura crediti, piani a tempo, blocco duplicati, assenza abbonamento, crediti esauriti, sede errata, ingresso ospite, filtri ingressi di oggi.
- `SubscriptionServiceTests` (9): vendita, scadenze, giorni di grazia, avvisi di scadenza, sospensione/riattivazione con proroga, annullamento, scelta miglior abbonamento.
- `SchedulingServiceTests` (8): generazione lezioni, conflitti sala/istruttore, capienza e lista d'attesa con promozione, sovrapposizione iscritto, presenze/assenze, lezione annullata.
- `ReportingServiceTests` (5): filtri, totali, ticket medio, ripartizione per metodo e sede, andamento giornaliero, conteggio ingressi, occupazione.
- `BackupServiceTests` (6): round-trip esporta/importa, rifiuto di file non validi senza toccare i dati esistenti, export/preview/sostituzione atomica con preferenze v2, compatibilità file v1, rifiuto di versioni future, validazione delle preferenze importate (sede, soglie, operatore).
- `XlsxArchiveTests` (4): scrittura/lettura tabelle, valori vuoti e caratteri speciali, sharedStrings e tipi Excel, errori in italiano su file non validi.
- `MemberExcelServiceTests` (8): export completo con tutti i fogli e dettagli, import con creazione di iscritto/piano/abbonamento e audit, aggiornamento idempotente, round-trip senza duplicati, ricerca per codice fiscale/email, atomicità su righe non valide, duplicati e intestazioni mancanti.
- `CourseExcelServiceTests` (2): export per sede con statistiche e riepilogo, export per disciplina e per istruttore.

### iOS

I test unitari usano uno store SwiftData in memoria e coprono:

- `CheckInServiceTests`: scalatura crediti, piani a tempo, blocco duplicati, assenza abbonamento, crediti esauriti, sede errata, ingresso ospite, filtri ingressi di oggi.
- `SubscriptionServiceTests`: vendita, scadenze, giorni di grazia, avvisi di scadenza, sospensione/riattivazione con proroga, annullamento, scelta miglior abbonamento.
- `SchedulingServiceTests`: generazione lezioni, conflitti sala/istruttore, capienza e lista d'attesa con promozione, sovrapposizione iscritto, presenze/assenze.
- `ReportingServiceTests`: filtri, totali, ticket medio, ripartizione per metodo e sede, andamento giornaliero, conteggio ingressi, occupazione.
- `BackupServiceTests`: round-trip esporta/importa, rifiuto di file non validi, export/preview/sostituzione atomica con preferenze v2, compatibilità file v1, rifiuto di versioni future, validazione delle preferenze importate.
- `XlsxArchiveTests`: scrittura/lettura tabelle, sharedStrings e tipi Excel, errori in italiano su file non validi.
- `MemberExcelServiceTests`: export completo, import con piani/abbonamenti, aggiornamento idempotente, round-trip, atomicità e validazione.
- `CourseExcelServiceTests`: export corsi per sede, disciplina e istruttore con riepilogo.

Esecuzione da terminale (dopo `xcodegen generate`):

```bash
xcodebuild test -project Presenze.xcodeproj -scheme Presenze \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

(oppure `Cmd+U` in Xcode; scegliere un simulatore disponibile nella propria installazione).

---

## Limiti noti

- La scansione QR richiede un dispositivo con fotocamera; nel simulatore è disponibile solo la ricerca manuale.
- Le notifiche locali richiedono il permesso dell'utente e vengono pianificate all'avvio/ritorno in foreground dell'app.
- L'app non gestisce corrispettivi elettronici né sincronizzazione multi-dispositivo (per scelta: dati solo locali).
- Il progetto è stato generato e revisionato senza compilatore Swift: in `MAC_BUILD.md` è descritto il ciclo rapido di correzione in caso di errori di compilazione alla prima build.
