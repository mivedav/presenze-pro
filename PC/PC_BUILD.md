# PC_BUILD — Compilare e avviare Presenze Pro su Windows

**Presenze Pro per PC** è l'applicazione desktop nativa per Windows (10/11 a 64 bit) che affianca le app iOS/Android: gestisce dashboard, iscritti, abbonamenti, check-in, corsi e calendario, istruttori, report/PDF/Excel/CSV e impostazioni, e sincronizza la configurazione con il telefono tramite lo stesso **file JSON v3** (selettivo) esportato/importato dalle Impostazioni.

L'app funziona **completamente offline**: non richiede account, server o connessione a Internet.

- **Stack**: Kotlin + JetBrains Compose Desktop (Material 3), kotlinx.serialization.
- **Archivio locale (JAR portabile)**: `dati\configurazione.json` accanto al JAR, dentro il progetto (scrittura atomica). Avviando il JAR del progetto: `PC\app\build\compose\jars\dati\configurazione.json`.
- **Archivio locale (MSI/EXE installato)**: `%APPDATA%\PresenzePro\configurazione.json`.
- **Backup automatici**: `dati\backups\` (portabile) o `%APPDATA%\PresenzePro\backups\` (installato), ultimi 20, creati prima di importazioni, ripristini, demo e azzeramento.
- **Fallback**: se la cartella accanto al JAR non è scrivibile, l'app usa `%APPDATA%\PresenzePro`. La cartella dati può essere forzata con la variabile d'ambiente `PRESENZE_DATA_DIR` o la proprietà Java `-Dpresenze.dataDir=...`.
- **Scansione QR**: non inclusa nel PC; il check-in si effettua con ricerca manuale o codice tessera.
- **Versione**: 1.0.4 (JSON configurazione v3).

Il progetto si trova nella cartella **`PC/`** del repository.

---

## 1. Cosa serve

- **Windows 10 o 11** (64 bit).
- **JDK 21** (obbligatorio: il progetto usa `jvmToolchain(21)`). Va bene il JBR di Android Studio se basato su JDK 21, oppure **Eclipse Temurin 21** (consigliato per la distribuzione).
- Connessione a Internet **solo al primo build** per scaricare Gradle e le dipendenze. L'app poi funziona offline.

> Per generare l'installer `.msi`/`.exe` con `jpackage` serve un JDK completo con `jpackage` (es. Temurin 21) e, per l'MSI, **WiX Toolset 3**. In alternativa si può usare il JAR eseguibile (sezione 4).

---

## 2. Avviare l'app dai sorgenti (sviluppo)

Da PowerShell, nella cartella `PC/`:

```powershell
cd "C:\Users\Mived\Documents\Opencode Project\Presenze\PC"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"   # oppure il percorso del JDK 21
.\gradlew.bat :app:run --console=plain --no-daemon
```

Si apre la finestra **Presenze Pro 1.0.4**. Al primo avvio si può:

1. **Importare configurazione dal telefono** (file JSON v3/v2/v1) con anteprima, differenze per sezione e conferma;
2. **Caricare dati dimostrativi**;
3. **Iniziare da zero** (poi creare la prima sede in Impostazioni → Sedi).

---

## 3. Test automatici

```powershell
.\gradlew.bat :app:test --console=plain --no-daemon
```

I test del core (JUnit 5, 21 casi) verificano: codec JSON v3/v2/v1, export/import selettivo con sezioni non incluse invariate, validazione dei riferimenti combinati, calcolo dipendenze, diff di importazione, servizi di dominio (check-in, abbonamenti, corsi), esportatori PDF/CSV/XLSX, archivio atomico e backup, risoluzione della cartella portabile `dati\` accanto al JAR e override della cartella dati.

---

## 4. Compilare un JAR eseguibile (metodo più semplice)

```powershell
.\gradlew.bat :app:packageUberJarForCurrentOS --console=plain --no-daemon
```

Risultato: `PC\app\build\compose\jars\Presenze Pro-windows-x64-1.0.4.jar` (JAR autonomo con tutte le dipendenze).

Avvio:

```powershell
java -jar ".\app\build\compose\jars\Presenze Pro-windows-x64-1.0.4.jar"
```

Si può copiare il JAR dove si preferisce e creare un collegamento sul desktop. In modalità portabile l'archivio dati viene creato in `dati\` **accanto al JAR**: con il JAR del progetto si trova in `PC\app\build\compose\jars\dati\configurazione.json`, con i backup in `PC\app\build\compose\jars\dati\backups\`. Se il JAR viene copiato in un'altra cartella, la cartella `dati\` viene creata lì. La cartella `dati\` è esclusa da Git tramite `.gitignore`.

---

## 5. Creare l'installer Windows (MSI / EXE)

Con un **JDK 21 completo** (con `jpackage`) impostato in `JAVA_HOME`:

```powershell
.\gradlew.bat :app:packageDistributionForCurrentOS --console=plain --no-daemon
```

oppure i singoli target:

```powershell
.\gradlew.bat :app:packageMsi --console=plain --no-daemon
.\gradlew.bat :app:packageExe --console=plain --no-daemon
```

Gli installer vengono creati in `PC\app\build\compose\binaries\main\`. Per l'MSI installare **WiX Toolset 3** e aggiungerlo al `PATH` (il plugin Compose Desktop può anche scaricarlo automaticamente).

Se il JDK in uso non include `jpackage` (ad esempio alcune versioni del JBR), usare il JAR eseguibile della sezione 4 oppure installare Temurin 21 e impostare `JAVA_HOME` su quello.

### Installer MSI già pronto e installazione su un altro PC

L'installer MSI generato si trova in `PC\dist\Presenze Pro 1.0.4 Setup.msi` (circa 59 MB; la cartella `PC\dist\` è esclusa da Git).

Per installare su un altro PC Windows 10/11 a 64 bit:

1. copiare **`Presenze Pro 1.0.4 Setup.msi`** sul nuovo PC (chiavetta USB, OneDrive/Google Drive, rete locale, ecc.);
2. fare doppio clic sul file e seguire la procedura di installazione (Windows può chiedere la conferma amministratore; se compare l'avviso SmartScreen di Windows perché l'installer non è firmato: **Ulteriori informazioni → Esegui comunque**);
3. al termine avviare **Presenze Pro** dal menu Start o dal collegamento sul Desktop. L'app include il proprio runtime Java: **non serve installare Java** sul nuovo PC.

L'app installata con MSI/EXE salva i dati in `%APPDATA%\PresenzePro\` (`configurazione.json` e `backups\`), mentre il JAR eseguibile in modalità portabile li salva in `dati\` accanto al JAR. Per trasferire i dati da un PC all'altro:

- **Metodo consigliato**: sul vecchio PC aprire **Impostazioni → Sincronizza e backup → Esporta configurazione…**, selezionare tutte le sezioni e salvare il file JSON; sul nuovo PC importarlo da **Impostazioni → Sincronizza e backup → Importa configurazione…** (o dalla schermata iniziale).
- **Copia diretta** (a app chiusa): copiare `configurazione.json` da `PC\app\build\compose\jars\dati\` (o dalla vecchia cartella `dati\`) a `%APPDATA%\PresenzePro\configurazione.json` sul nuovo PC; i backup si possono copiare in `%APPDATA%\PresenzePro\backups\`.

---

## 6. Sincronizzazione con il telefono (JSON v3)

Il formato è lo stesso delle app iOS/Android 1.0.4+:

- le sezioni disponibili sono: `settings`, `locations`, `rooms`, `instructors`, `staff`, `plans`, `members`, `memberships`, `checkIns`, `payments`, `courses`, `sessions`, `bookings`, `audits`;
- il file v3 contiene `includedSections` con l'elenco esplicito delle sezioni esportate;
- in importazione vengono **sostituite solo le sezioni incluse** (anche le eventuali rimozioni al loro interno); tutte le sezioni non incluse restano invariate;
- i riferimenti incrociati vengono validati sull'unione di dati importati + dati già presenti sul PC: se manca una sezione collegata l'importazione è **bloccata** senza modificare nulla;
- prima di ogni importazione viene creato un **backup automatico**; l'anteprima mostra i conteggi, le differenze per sezione e gli eventuali problemi;
- i file v1/v2 restano importabili come configurazione completa.

### Telefono → PC

1. Sul telefono: **Altro → Impostazioni → Configurazione e dati → Esporta configurazione**, scegli le sezioni e salva/condividi il file JSON (o invialo al PC con cavo/USB/cloud personale).
2. Sul PC: **Impostazioni → Sincronizza e backup → Importa configurazione…** (oppure dal primo avvio), scegli il file.
3. Controlla anteprima, differenze ed eventuali problemi, poi conferma. Se l'importazione è bloccata, includi nel file anche le sezioni collegate.

### PC → Telefono

1. Sul PC: **Impostazioni → Sincronizza e backup → Esporta configurazione…**, scegli le sezioni (i pulsanti rapidi includono Tutto, Base, Iscritti e abbonamenti, Operatività; le sezioni collegate mancanti vengono segnalate e si possono includere automaticamente).
2. Salva il file JSON e trasferiscilo sul telefono.
3. Sul telefono: **Altro → Impostazioni → Configurazione e dati → Importa configurazione**, controlla il riepilogo e conferma. Le sezioni non incluse nel file restano invariate.

### Backup e ripristino sul PC

In **Impostazioni → Sincronizza e backup** trovi:

- elenco dei **backup automatici** con pulsante **Ripristina** (ripristino con anteprima e nuovo backup);
- **Apri cartella dati** e **Apri cartella backup** (nella versione portabile: `dati\` e `dati\backups\` accanto al JAR; nella versione installata con MSI/EXE: `%APPDATA%\PresenzePro` e `%APPDATA%\PresenzePro\backups`);
- **Carica dati dimostrativi** e **Azzera tutti i dati** (entrambi con backup automatico);
- **Registro attività** con le ultime operazioni.

---

## 7. Problemi frequenti

| Problema | Soluzione |
|---|---|
| `JAVA_HOME is not set` / Java non trovato | Impostare `JAVA_HOME` sul JDK 21 (es. JBR di Android Studio o Temurin 21) e riaprire il terminale. |
| `Cannot find a Java installation ... languageVersion=21` | Installare JDK 21 (Temurin) o far usare a Gradle il JDK 21 corretto. |
| La finestra non si apre / errore grafico | Avviare con il JAR eseguibile (`java -jar ...`) e verificare di essere su Windows 10/11 a 64 bit con sessione desktop attiva. |
| `jpackage` non trovato durante `packageMsi`/`packageExe` | Il JDK in uso non include `jpackage` (succede con alcuni JBR): usare `packageUberJarForCurrentOS` oppure installare Temurin 21. |
| Importazione bloccata per riferimenti mancanti | Il file contiene sezioni che dipendono da dati non inclusi e non presenti sul PC: riesportare dal telefono includendo anche le sezioni collegate oppure importare su un dispositivo che le contiene già. |
| File di configurazione non valido | Assicurarsi che sia un JSON v3 esportato da Presenze Pro 1.0.4+ (o v1/v2) e non modificato manualmente. |
| Backup o configurazione danneggiati | Aprire **Impostazioni → Sincronizza e backup**, scegliere un backup automatico e premere **Ripristina**. |
