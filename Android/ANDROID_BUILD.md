# ANDROID_BUILD — Compilare e installare Presenze Pro su Android

L'app Android è la versione nativa per smartphone Android di **Presenze Pro**, con le stesse funzioni dell'app iOS (dashboard, check-in, iscritti, abbonamenti, listino, calendario, corsi, istruttori, report, sedi/sale, staff, impostazioni, backup) e in più la **tessera QR condivisibile via WhatsApp** per lo studente.

È scritta in **Kotlin + Jetpack Compose (Material 3) + Room**, con:
- **stesso identificativo app** dell'iOS: `com.presenzepro.app`;
- **Android 8.0+** (API 26 minimo), target/compile SDK 36;
- **nessun permesso INTERNET**: tutti i dati restano sul telefono;
- **configurazione JSON v3 selettiva compatibile** con l'app iOS e con l'app PC Windows: si scelgono le sezioni da esportare e l'importazione sostituisce solo quelle incluse, lasciando invariate le altre (i file v1/v2 restano importabili come configurazione completa).

Il progetto Android si trova nella cartella **`Android/`** del repository. Gli stessi comandi vengono eseguiti automaticamente dalla CI GitHub Actions (`.github/workflows/android-ci.yml`).

---

## 1. Cosa serve

- Un PC Windows, macOS o Linux con **Android Studio** (versione recente con supporto ad AGP 9 / SDK 36).
- **Android SDK Platform 36** e **Build-Tools 36.0.0** (Android Studio li propone al primo sync o si installano da *SDK Manager*).
- **JDK 17 o superiore** (quello incluso in Android Studio, JBR, va benissimo).
- Un **telefono Android** (Android 8.0 o successivo) con cavo USB oppure l'APK da copiare sul telefono.
- Connessione a internet **solo al primo build** per scaricare le dipendenze Gradle. L'app poi funziona completamente offline.

> Non è necessario pubblicare l'app sul Play Store: si installa direttamente sul proprio telefono (sideload).

---

## 2. Compilare con Android Studio (consigliato)

1. Aprire **Android Studio**.
2. Scegliere **Open** e selezionare la cartella **`Android/`** (non la cartella principale del repository).
3. Attendere la sincronizzazione Gradle (*Sync Project with Gradle Files*): al primo avvio scarica le dipendenze.
4. Collegare il telefono con **Debug USB** attivo, oppure creare un emulatore da *Device Manager*.
5. Premere **Run ▶** (o `Shift+F10`): Android Studio compila e installa l'app sul dispositivo selezionato.

Per generare solo l'APK di debug senza telefono collegato:

- Menu **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
- L'APK viene salvato in `Android/app/build/outputs/apk/debug/app-debug.apk`.

---

## 3. Compilare da terminale

Da PowerShell (Windows), Terminal (macOS) o bash (Linux), nella cartella `Android/`:

```powershell
cd "C:\Users\Mived\Documents\Opencode Project\Presenze\Android"

$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"   # se Java non è già nel PATH
.\gradlew.bat :app:assembleDebug --console=plain
```

Su macOS/Linux:

```bash
cd Android
./gradlew :app:assembleDebug --console=plain
```

Risultato: **`Android/app/build/outputs/apk/debug/app-debug.apk`**.

Eseguire i **test unitari** (53 test JUnit/Robolectric, inclusi i test della configurazione selettiva v3):

```powershell
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

Il file `Android/local.properties` (percorso dell'SDK) viene creato automaticamente da Android Studio e **non va committato**: è già escluso da `.gitignore`.

> Se Gradle non trova l'SDK, creare `Android/local.properties` con la riga
> `sdk.dir=C\:\\Users\\TuoUtente\\AppData\\Local\\Android\\Sdk` (Windows) oppure
> `sdk.dir=/Users/tuoutente/Library/Android/sdk` (macOS).

---

## 4. Installare l'APK sul telefono (sideload)

1. Sul telefono: **Impostazioni → Info sul telefono → Tocca 7 volte il numero build** per attivare le *Opzioni sviluppatore*, poi attivare **Debug USB**.
2. Collegare il telefono al PC e, dalla cartella `Android/`:

   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

   (`adb` si trova in `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`.)

Oppure senza cavo:

1. Copiare `app-debug.apk` sul telefono (email a sé stessi, Google Drive, cavo USB, ecc.).
2. Aprire il file dall'app *File* del telefono.
3. Se richiesto, consentire **"Installa app sconosciute"** per l'app File.
4. Confermare l'installazione di **Presenze Pro**.

L'APK di debug è **autonomo** e non richiede firma separata. Non serve scaricare nulla da Google Play.

---

## 5. Primo avvio e utilizzo

1. **Onboarding in due passaggi**: nome attività, prima sede (nome, città, prezzo ingresso singolo); poi PIN a 4 cifre (opzionale ma consigliato), sblocco biometrico (impronta/volto, se il telefono lo supporta), notifiche locali e dati dimostrativi.
2. L'app chiede il **permesso fotocamera** solo quando si apre lo scanner QR del check-in.
3. Su Android 13+ il permesso **notifiche** viene chiesto quando si attivano gli avvisi di scadenza/crediti bassi.
4. L'app si **blocca con PIN o biometria** quando passa in background e alla riapertura (se il blocco è attivo).

### Tessera QR dello studente (invio via WhatsApp)

- **Iscritti → aprire l'iscritto → "Tessera QR / WhatsApp"** (oppure dalla scheda iscritto, sezione tessera).
- L'app genera un'immagine **badge** con nome attività, nome iscritto, codice tessera, QR e la scritta *"Mostra il QR in reception per registrare l'ingresso"*.
- **Invia via WhatsApp**: apre WhatsApp con l'immagine già allegata e una didascalia pronta; basta scegliere il contatto e inviare. Se WhatsApp non è installato si apre il menu di condivisione Android.
- **Salva immagine**: salva il PNG nella galleria del telefono.
- In reception l'operatore usa **Check-in → icona scanner QR**: inquadra il QR dello studente e registra l'ingresso con lo stesso flusso del check-in manuale.
- Il QR contiene il **codice tessera** (stesso formato dell'app iOS): un QR generato da iPhone è leggibile dall'app Android e viceversa.

### Privacy e backup

- L'app **non ha il permesso INTERNET**: nessun dato lascia il telefono. L'unica condivisione possibile è quella avviata esplicitamente dall'utente (WhatsApp, salvataggio immagine, esportazione backup/PDF/CSV).
- Il PIN è memorizzato solo come **hash cifrato** con chiave nel Keystore Android.
- **Impostazioni → Configurazione e dati** permette di esportare/importare la configurazione **JSON v3 selettiva** (compatibile iOS ↔ Android ↔ PC): all'esportazione si scelgono le sezioni (con pulsanti rapidi Tutto, Base, Iscritti e abbonamenti), all'importazione vengono sostituite solo le sezioni incluse con anteprima, validazione dei riferimenti combinati, conferma e importazione atomica. I file v1/v2 restano importabili come configurazione completa. Da qui si possono anche caricare i dati dimostrativi o azzerare tutto. L'importazione è disponibile anche dal primo passaggio dell'onboarding.

---

## 6. CI GitHub Actions

Il workflow **Android CI** (`.github/workflows/android-ci.yml`) parte su push/PR che modificano `Android/` e:

1. installa JDK 21 e Android SDK 36;
2. esegue `./gradlew :app:testDebugUnitTest`;
3. compila l'APK con `./gradlew :app:assembleDebug`;
4. carica come artifact **`presenze-pro-android-debug`** (file `app-debug.apk`) e i report dei test.

Per scaricare l'APK: GitHub → tab **Actions** → **Android CI** → ultima esecuzione verde → sezione **Artifacts** → `presenze-pro-android-debug`.

---

## 7. Problemi frequenti

| Problema | Soluzione |
|---|---|
| `JAVA_HOME is not set` / `Unable to locate a Java Runtime` | Impostare `JAVA_HOME` sul JBR di Android Studio (vedi sezione 3) o installare un JDK 17/21. |
| `SDK location not found` | Aprire prima il progetto una volta in Android Studio (crea `local.properties`) oppure crearlo a mano con `sdk.dir=...`. |
| `Failed to install the following Android SDK packages ... platforms;android-36` | Aprire *SDK Manager* in Android Studio e installare **Android 16 (API 36)** e **Build-Tools 36.0.0**; accettare le licenze. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Sul telefono esiste già un'app con lo stesso pacchetto (`com.presenzepro.app`) firmata diversamente: disinstallarla e reinstallare. |
| La fotocamera non si apre nello scanner | Concedere il permesso Fotocamera dalle impostazioni dell'app; su emulatore usare la ricerca manuale o il codice tessera. |
| Le notifiche non arrivano | Verificare che il permesso Notifiche sia concesso e che l'ottimizzazione batteria non limiti l'app; gli avvisi sono pianificati con WorkManager all'avvio e al ritorno in foreground. |
| WhatsApp non si apre con l'immagine | Installare WhatsApp/WhatsApp Business; in mancanza l'app mostra il menu di condivisione Android. |
| Build locale bloccata al primo avvio | Serve internet per scaricare Gradle e le dipendenze; riprovare. |
