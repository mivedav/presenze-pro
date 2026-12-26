# MAC_BUILD — Trasferimento e compilazione su Mac

Guida operativa per portare il progetto **Presenze Pro** da Windows al Mac, generare il progetto Xcode con XcodeGen e compilarlo su simulatore o dispositivo reale.

Tempo stimato: 10–15 minuti per la prima build (inclusi download di Xcode e XcodeGen).

---

## 0. Cosa serve

| Strumento | Note |
|---|---|
| Mac con macOS Sonoma 14+ | Consigliato macOS recente |
| Xcode 15 o successivo | Gratis dall'App Store; include Swift, SDK iOS e simulatori |
| Homebrew | Per installare XcodeGen |
| XcodeGen | Genera `Presenze.xcodeproj` da `project.yml` |
| Apple ID | Per firmare l'app su un dispositivo fisico (anche account gratuito) |

Non servono CocoaPods, Swift Package Manager o librerie esterne.

---

## 1. Trasferire il progetto sul Mac

Copiare l'intera cartella **`iOS/`** (quella che contiene `project.yml`, `MAC_BUILD.md`, `Presenze/` e `PresenzeTests/`).

Metodi consigliati:

- **Zip**: tasto destro sulla cartella in Windows → *Invia a → Cartella compressa*, poi AirDrop/OneDrive/USB sul Mac e doppio clic per decomprimere.
- **USB**: copiare la cartella così com'è.
- **Git** (opzionale): `git init`, commit e push su un repository privato; sul Mac `git clone`.

Sul Mac posizionare la cartella, ad esempio, in `~/Developer/Presenze`.

> Evitare di aprire il progetto da iCloud Drive o Desktop sincronizzati se si incontrano problemi di build: preferire `~/Developer/`.

---

## 2. Installare Xcode

1. Installare **Xcode** dall'App Store (o da developer.apple.com).
2. Aprirlo almeno una volta e accettare la licenza / installare i componenti aggiuntivi.
3. Installare gli strumenti da riga di comando:

```bash
sudo xcode-select -s /Applications/Xcode.app/Contents/Developer
sudo xcodebuild -license accept
xcodebuild -version
```

Deve comparire la versione di Xcode (es. `Xcode 15.4`, `Xcode 16.x`).

4. Aprire **Xcode → Settings → Platforms** e verificare che sia installato un runtime iOS (es. iOS 17 o 18). Se manca, scaricarlo da **Components**.

---

## 3. Installare Homebrew e XcodeGen

Se Homebrew non è già installato:

```bash
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"
```

Seguire le istruzioni finali (aggiunta di `brew` al `PATH` per Apple Silicon o Intel) e poi:

```bash
brew install xcodegen
xcodegen --version
```

In alternativa a Homebrew, XcodeGen può essere scaricato come binario dalla pagina GitHub ufficiale (release) e messo in `/usr/local/bin`.

---

## 4. Generare il progetto Xcode

Da Terminale:

```bash
cd ~/Developer/Presenze        # adattare al percorso reale
xcodegen generate
```

Output atteso:

```
Generated project at .../Presenze/Presenze.xcodeproj
```

Viene creato `Presenze.xcodeproj` con:

- target app **Presenze** (bundle id `com.presenzepro.app`, iOS 17+, iPhone + iPad);
- target test **PresenzeTests**;
- scheme **Presenze** con test già configurati.

> `Presenze.xcodeproj` è generato: se si aggiungono o spostano file `.swift` basta rilanciare `xcodegen generate`. Non è necessario modificare il progetto a mano.

---

## 5. Aprire in Xcode e compilare sul simulatore

```bash
open Presenze.xcodeproj
```

In Xcode:

1. In alto, accanto a ▶, selezionare lo scheme **Presenze**.
2. Scegliere come destinazione un simulatore iPhone (es. *iPhone 16* o *iPhone 15*; l'elenco dipende dall'Xcode installato). Se non compare nessun simulatore: **Window → Devices and Simulators** oppure `xcrun simctl list devices available`.
3. Premere **⌘R** (Run).

La prima build può richiedere qualche minuto. Se tutto va a buon fine si apre il simulatore con l'app **Presenze Pro**.

### Cosa provare nel simulatore

1. Completare l'onboarding (nome attività, sede, PIN, dati dimostrativi attivi).
2. Sbloccare con il PIN scelto.
3. Dashboard: KPI, grafico incassi, avvisi, lezioni di oggi.
4. **Check-in**: scegliere un iscritto e registrare l'ingresso; provare "Vendi ingresso singolo" e "Vendi abbonamento".
5. **Calendario**: aprire una lezione, prenotare un iscritto, segnare presente, annullare una prenotazione.
6. **Iscritti**: aprire una scheda, visualizzare il QR, rinnovare/sospendere un abbonamento, esportare una ricevuta PDF.
7. **Altro → Report e incassi**: esportare CSV e PDF.
8. **Altro → Impostazioni**: esportare una configurazione selettiva JSON v3 (scegliendo le sezioni), reimportarla e verificare che le sezioni escluse restino invariate; provare anche l'import di un file esportato dall'app PC Windows.

> Nel simulatore la fotocamera non esiste: lo scanner QR mostra un messaggio con indicazione di usare la ricerca manuale. Tutto il resto funziona.

---

## 6. Eseguire i test

Da Xcode: **⌘U** (Product → Test).

Da Terminale:

```bash
xcodebuild test \
  -project Presenze.xcodeproj \
  -scheme Presenze \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

Sostituire `iPhone 16` con un simulatore installato. Per conoscere i nomi disponibili:

```bash
xcrun simctl list devices available
```

I test usano uno store SwiftData **in memoria** e non toccano i dati dell'app.

---

## 7. Installare su iPhone/iPad reale (per QR, Face ID e notifiche)

1. Collegare il dispositivo al Mac (o usare la firma via Apple ID con il dispositivo sulla stessa rete).
2. In Xcode selezionare il progetto **Presenze** → target **Presenze** → tab **Signing & Capabilities**.
3. Spuntare **Automatically manage signing**.
4. In **Team** scegliere il proprio Apple ID personale (aggiungibile da **Xcode → Settings → Accounts**) o il team dell'account Developer.
5. Se Xcode segnala che il bundle id non è disponibile, cambiare **Bundle Identifier** in qualcosa di univoco, ad esempio `com.nomecognome.presenzepro`. In alternativa modificare `PRODUCT_BUNDLE_IDENTIFIER` in `project.yml` e rilanciare `xcodegen generate`.
6. Selezionare il dispositivo come destinazione e premere **⌘R**.
7. Al primo avvio sul dispositivo, se richiesto: **Impostazioni → Generali → VPN e gestione dispositivo → Fidarsi dello sviluppatore**.
8. Con Apple ID gratuito la firma scade dopo 7 giorni: basta ricollegare il Mac e rilanciare l'app.

Permessi richiesti al primo utilizzo:

- **Fotocamera** per scansionare il QR della tessera.
- **Face ID / Touch ID** per lo sblocco biometrico.
- **Notifiche** per gli avvisi di scadenza e crediti bassi.

Tutti i testi dei permessi sono già presenti in `Presenze/Resources/Info.plist` (`NSCameraUsageDescription`, `NSFaceIDUsageDescription`).

---

## 8. Build da riga di comando (opzionale)

```bash
# Compilazione per simulatore
xcodebuild build \
  -project Presenze.xcodeproj \
  -scheme Presenze \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

Per installare e avviare manualmente sul simulatore:

```bash
xcrun simctl boot "iPhone 16"        # se non è già avviato
open -a Simulator
xcodebuild -project Presenze.xcodeproj -scheme Presenze \
  -destination 'platform=iOS Simulator,name=iPhone 16' \
  -derivedDataPath build build
xcrun simctl install booted build/Build/Products/Debug-iphonesimulator/Presenze.app
xcrun simctl launch booted com.presenzepro.app
```

---

## 9. Se la prima build dà errori

Il codice è stato scritto e revisionato con attenzione ma **senza compilatore Swift** (ambiente Windows). È possibile che la prima build richieda 1–3 correzioni rapide.

Procedura consigliata:

1. In Xcode aprire il **Issue Navigator** (⌘5) e fare doppio clic sul primo errore (partire sempre dal primo in ordine di file/riga: a volte un errore ne genera a cascata).
2. Copiare l'intero messaggio, ad esempio:
   ```
   Presenze/Features/.../File.swift:42:17 Member 'foo' expects argument of type 'Bar'
   ```
3. Correggere il file (o incollare qui gli errori per farsi proporre la patch), poi **⌘B** per ricompilare.
4. Ripetere fino a build pulita; rieseguire **⌘U** per i test.

Per raccogliere tutti gli errori in un colpo solo:

```bash
xcodebuild build \
  -project Presenze.xcodeproj \
  -scheme Presenze \
  -destination 'platform=iOS Simulator,name=iPhone 16' 2>&1 | grep -E "error:|warning: .*Presenze" | head -50
```

### Problemi comuni e soluzioni rapide

| Sintomo | Soluzione |
|---|---|
| `zsh: command not found: xcodegen` | Riavviare il Terminale dopo `brew install xcodegen`; verificare `brew --prefix` nel `PATH`. |
| `xcodebuild: error: The project ... does not contain a scheme named "Presenze"` | Eseguire `xcodegen generate` nella cartella che contiene `project.yml`. |
| Nessun simulatore disponibile / destinazione non trovata | Installare un runtime iOS da **Xcode → Settings → Platforms** e scegliere un simulatore dell'elenco. |
| `Signing for "Presenze" requires a development team` | Selezionare il Team in **Signing & Capabilities** (serve solo per dispositivo fisico; sul simulatore non è necessario). |
| `The bundle identifier ... is not available` | Cambiare bundle id come indicato al punto 7.5 e rigenerare. |
| App si chiude all'avvio con messaggio sul database | Eliminare l'app dal simulatore/dispositivo e reinstallare (reset dello store SwiftData); verificare eventuali modifiche allo schema dei modelli. |
| Il QR non si apre / scanner non disponibile | Normale su simulatore: usare la ricerca manuale. Su dispositivo verificare il permesso Fotocamera. |
| Notifiche non arrivano | Verificare i permessi in **Impostazioni iOS → Presenze Pro → Notifiche**; le notifiche vengono ripianificate all'avvio e al ritorno in foreground. |
| `xcodegen` segnala `PresenzeTests` mancante | Assicurarsi che la cartella `PresenzeTests` sia stata copiata accanto a `Presenze`. |
| File aggiunti ma non compaiono in Xcode | Rilanciare `xcodegen generate` e riaprire il progetto. |

### Note tecniche per il debug

- **Lingua Swift**: il progetto usa `SWIFT_VERSION = 5.0` (linguaggio Swift 5, compatibile con Xcode 15/16+); `SWIFT_STRICT_CONCURRENCY = minimal`.
- **Deployment target**: iOS 17.0 (richiesto da SwiftData e `@Observable`-free architecture basata su `ObservableObject`).
- **Modelli SwiftData**: le relazioni con cancellazione a cascata sono dichiarate su `Member`, `Course` e `Location`. Se si modifica la struttura dei modelli durante lo sviluppo, disinstallare l'app dal simulatore per ricreare lo store.
- **File generati**: `Presenze.xcodeproj` è ignorato da git (vedi `.gitignore`); la fonte di verità è `project.yml`.

---

## 10. Checklist finale

- [ ] `xcodegen generate` eseguito senza errori
- [ ] Build su simulatore completata (⌘B / ⌘R)
- [ ] Test superati (⌘U)
- [ ] Onboarding completato e login con PIN verificato
- [ ] Check-in, vendita ingresso/abbonamento, calendario e report provati
- [ ] Esportazione backup, CSV e PDF provata
- [ ] (Opzionale) App installata su iPhone/iPad con firma e test QR reale
