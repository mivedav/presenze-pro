# CI_SETUP — Pubblicare su GitHub e compilare in cloud

Guida per mettere **Presenze Pro** su GitHub e farlo compilare con **GitHub Actions** (build + test automatici su Android, iOS solo su richiesta) oppure **Codemagic** (utile anche per firmare e pubblicare su TestFlight). L'app **PC Windows** si compila e testa in locale con Gradle: vedi **[PC/PC_BUILD.md](PC/PC_BUILD.md)**.

Sono già pronti nel repository:

| File | A cosa serve |
|---|---|
| `.github/workflows/ci.yml` | GitHub Actions **iOS** (solo avvio manuale `workflow_dispatch`): genera il progetto, compila per simulatore e dispositivo (senza firma), esegue i test |
| `.github/workflows/android-ci.yml` | GitHub Actions **Android**: esegue i test JUnit/Robolectric, compila l'APK di debug e lo carica come artifact |
| `codemagic.yaml` | Codemagic: workflow `ios-ci` (build + test) e `ios-testflight` (firma + upload TestFlight, opzionale) |

> Il progetto non include `.xcodeproj`: viene rigenerato in CI con `xcodegen generate` da `project.yml`. È normale e voluto.

---

## 1. Repository GitHub

Il progetto è già pubblicato (repository privato): **<https://github.com/mivedav/presenze-pro>**, branch `main`, remoto `origin` configurato.

Dopo una modifica in locale basta:

```bash
cd "C:\Users\Mived\Documents\Opencode Project\Presenze"
git add -A
git commit -m "Descrizione modifica"
git push
```

La sezione che segue è la procedura seguita per la prima pubblicazione, utile se si vuole ricreare il repository da zero.

### Opzione A — Da terminale con GitHub CLI (più rapido)

```bash
# se non è installato: winget install GitHub.cli   (Windows)  |  brew install gh (Mac)
gh auth login

cd "C:\Users\Mived\Documents\Opencode Project\Presenze"   # percorso del progetto
gh repo create presenze-pro --private --source=. --remote=origin --push
```

Sostituire `--private` con `--public` se si vuole il repository pubblico. Con `gh repo create ... --push` il push avviene subito e la CI parte da sola. Se il push viene rifiutato con *refusing to allow an OAuth App to create or update workflow*, aggiungere lo scope `workflow` al token: `gh auth refresh -h github.com -s workflow` e ripetere `git push -u origin main`.

### Opzione B — Dal sito GitHub

1. Su <https://github.com/new> creare un repository vuoto (senza README, senza .gitignore), ad esempio `presenze-pro`.
2. Colleggere e caricare:

```bash
cd "C:\Users\Mived\Documents\Opencode Project\Presenze"
git remote add origin https://github.com/TUO-USERNAME/presenze-pro.git
git branch -M main
git push -u origin main
```

Se Git chiede credenziali su Windows, usare **Git Credential Manager** (incluso in Git per Windows) oppure un **Personal Access Token** come password. Su Mac va bene anche `gh auth setup-git`.

Se il commit iniziale è stato fatto con un autore segnaposto e si vuole usare il proprio nome:

```bash
git config user.name "Nome Cognome"
git config user.email "tua@email.it"
git commit --amend --reset-author --no-edit
git push -u origin main --force
```

---

## 2. GitHub Actions (build + test)

Ad ogni push su `main`:

- **Android CI** (`.github/workflows/android-ci.yml`) parte automaticamente quando cambia `Android/` (test, APK di debug e artifact);
- **iOS CI** (`.github/workflows/ci.yml`) **non parte automaticamente**: l'app viene distribuita e testata su Android. Il workflow iOS si avvia solo a mano da **Actions → iOS CI → Run workflow** quando serve compilare iOS.

Cosa fa il job su un runner macOS:

1. installa l'ultima versione stabile di Xcode;
2. installa **XcodeGen** con Homebrew;
3. genera `Presenze.xcodeproj`;
4. compila l'app per **iOS Simulator**;
5. compila l'app per **dispositivo iOS senza firma** (`CODE_SIGNING_ALLOWED=NO`) per verificare anche l'architettura arm64;
6. seleziona il primo simulatore iPhone disponibile e lancia **tutti i test unitari** (`PresenzeTests`);
7. carica `TestResults.xcresult` come artifact scaricabile (visibile anche in Xcode con *Xcode → Open Developer Tool → Xcode Result Bundle* o doppio clic).

Non servono né certificati né segreti.

### Note pratiche

- **Costi**: per i repository pubblici le macOS runner sono gratuite; per i repository privati consumano minuti del piano GitHub (le runner macOS costano più delle Linux: verificare il proprio piano).
- **Runner**: il workflow usa `runs-on: macos-15`. GitHub mantiene più immagini macOS; se in futuro `macos-15` venisse ritirata, cambiare con `macos-latest` (o l'immagine più recente disponibile).
- **Versione Xcode**: regolata da `maxim-lobanov/setup-xcode` con `xcode-version: latest-stable`. Per bloccarla a una versione precisa (es. `16.4`) modificare quella riga.
- **Simulatore**: la destinazione viene scelta dinamicamente tra i simulatori iPhone disponibili, così non dipende dal nome esatto (iPhone 15/16/17) dell'Xcode installato sulla runner.
- **Badge** (opzionale): in cima al `README.md` si può aggiungere
  `![iOS CI](https://github.com/TUO-USERNAME/presenze-pro/actions/workflows/ci.yml/badge.svg)`.
- **Build fallita?** Aprire il log dello step rosso: contiene l'output completo di `xcodebuild` (`error:` con file e riga). Gli stessi errori si ottengono in locale su Mac con `MAC_BUILD.md`.

### Workflow Android CI (APK + test)

Ad ogni push che modifica `Android/` (o il workflow stesso) parte anche **Android CI** su un runner `ubuntu-latest`:

1. installa **JDK 21** (Temurin) e i componenti **Android SDK 36** / Build-Tools 36;
2. esegue i **53 test unitari** (`./gradlew :app:testDebugUnitTest`, JUnit + Robolectric con Room in memoria);
3. compila l'**APK di debug** (`./gradlew :app:assembleDebug`, versione 1.0.4 / build 4, senza permesso `INTERNET`);
4. carica gli artifact **`presenze-pro-android-debug`** (contiene `app-debug.apk`) e `android-test-reports`.

Per installare l'APK sul proprio telefono: scaricare l'artifact dall'ultima esecuzione verde di **Actions → Android CI**, scompattarlo e aprire `app-debug.apk` sul telefono (consentendo l'installazione da app sconosciute). Istruzioni dettagliate in **[ANDROID_BUILD.md](ANDROID_BUILD.md)**. Non serve alcun segreto né account Play Store.

### Vuoi anche l'IPA con GitHub Actions?

Per firmare e caricare su TestFlight da GitHub Actions servono un certificato di distribuzione, un profilo di provisioning e una chiave API App Store Connect salvati come **GitHub Secrets**, più un export `ExportOptions.plist`. È possibile farlo con `fastlane` o action dedicate, ma richiede più configurazione. Per la distribuzione consigliamo **Codemagic** (sezione successiva), che gestisce la firma automaticamente.

---

## 3. Codemagic (alternativa: build + test + TestFlight)

Codemagic è un servizio CI/CD specifico per app mobili; il file `codemagic.yaml` è già nella radice del progetto.

### 3.1 Workflow `ios-ci` — build e test (nessuna firma)

1. Accedere a <https://codemagic.io> con l'account GitHub.
2. **Add application** → selezionare il repository `presenze-pro`.
3. Scegliere **iOS App** / progetto con `codemagic.yaml` (Codemagic rileva automaticamente il file).
4. Aprire il workflow **iOS CI (build + test)** e avviarlo (pulsante *Start new build*), oppure fare un push: parte da solo su push e pull request.
5. Al termine, il log completo è nella build; l'artifact `TestResults.xcresult` è scaricabile dalla scheda artifacts.

Il workflow usa una macchina `mac_mini_m2` e Xcode `latest`.

### 3.2 Workflow `ios-testflight` — firma e upload su TestFlight (opzionale)

Serve un account **Apple Developer Program** a pagamento e l'app già creata su App Store Connect.

1. **App Store Connect**: creare una nuova app con bundle id `com.presenzepro.app` (deve corrispondere a quello del progetto; per cambiarlo aggiornare `PRODUCT_BUNDLE_IDENTIFIER` in `project.yml` e `bundle_identifier` in `codemagic.yaml`).
2. **Codemagic → Teams → Integrations → Developer Portal / App Store Connect**: aggiungere una **App Store Connect API Key** (ruolo Admin o App Manager) e chiamare l'integrazione ad esempio `PRESENZE_APP_STORE_CONNECT`.
3. In `codemagic.yaml`, nel workflow `ios-testflight`:
   - sostituire `PRESENZE_APP_STORE_CONNECT` con il nome dell'integrazione creata;
   - sostituire `0000000000` in `APP_STORE_APPLE_ID` con l'Apple ID numerico dell'app (visibile in App Store Connect → Informazioni app → Apple ID).
4. Avviare il workflow manualmente da Codemagic oppure fare push sul branch `release` (il workflow è configurato per partire solo da quel branch, così non consuma minuti ad ogni push su `main`):

```bash
git checkout -b release
git push -u origin release
```

5. Codemagic crea certificati e profili di provisioning, archivia l'app, genera l'IPA firmato e lo invia a **TestFlight**. Dopo la lavorazione Apple (pochi minuti) la build compare in App Store Connect → TestFlight.

> In alternativa si può usare il workflow `ios-testflight` per produrre l'IPA e caricarlo a mano con l'app **Transporter** su Mac: basta scaricare l'artifact dell'IPA e disattivare `submit_to_testflight`.

### 3.3 Note su Codemagic

- Il piano gratuito/uso a consumo prevede minuti di build mensili su macOS: verificare i limiti attuali sul sito di Codemagic.
- Il workflow `ios-ci` non richiede alcuna integrazione Apple.
- Se il nome del branch principale non è `main`, aggiornare i filtri in `codemagic.yaml` e in `.github/workflows/ci.yml`.

---

## 4. Riepilogo rapido

| Obiettivo | Strumento | Cosa fare |
|---|---|---|
| Compilare e testare iOS solo su richiesta | GitHub Actions | Azioni → iOS CI → Run workflow (`workflow_dispatch`) |
| Compilare e testare con log mobile-friendly | Codemagic | Add application → workflow `ios-ci` |
| Pubblicare su TestFlight | Codemagic | Integrazione App Store Connect + workflow `ios-testflight` |
| Compilare in locale sul Mac | Xcode | Seguire `MAC_BUILD.md` |
| Compilare e testare Android ad ogni push | GitHub Actions | Push su `main` → Actions → Android CI |
| Installare l'app Android sul telefono | Artifact Android CI | Scaricare `presenze-pro-android-debug` e aprire `app-debug.apk` (vedi `ANDROID_BUILD.md`) |
| Compilare Android in locale | Android Studio o Gradle | Aprire `Android/` o seguire `ANDROID_BUILD.md` |
| Compilare e testare PC Windows | Gradle + JDK 21 | Seguire `PC/PC_BUILD.md` (JAR eseguibile o installer MSI/EXE) |

---

## 5. Problemi frequenti in CI

| Errore | Causa / soluzione |
|---|---|
| `xcodegen: command not found` | Lo step di installazione (`brew install xcodegen`) è fallito o è stato saltato; controllare il log dello step. |
| `Presenze.xcodeproj does not exist` | Manca `xcodegen generate` prima di `xcodebuild`; verificare che `project.yml` sia nel repository. |
| `Unable to find a destination matching ...` | Il simulatore scelto non esiste sull'immagine: il workflow seleziona già dinamicamente il primo iPhone disponibile; se si usa un comando manuale, controllare `xcrun simctl list devices available`. |
| Errori di compilazione Swift | Sono gli stessi della build locale: copiare le righe `error:` dal log e correggere (nel primo avvio sono possibili 1–3 iterazioni, vedi `MAC_BUILD.md`). |
| Test falliti | Scaricare `TestResults.xcresult` dall'artifact e aprirlo in Xcode per il dettaglio, oppure leggere l'output di `xcodebuild test` nel log. |
| `ios-testflight`: firma fallita | Bundle id non registrato su App Store Connect, integrazione API key assente o senza permessi, oppure `APP_STORE_APPLE_ID` sbagliato. |
| Runner GitHub non disponibile | Controllare lo stato di GitHub Actions su <https://www.githubstatus.com>; se `macos-15` è stato rimosso, passare a `macos-latest`. |
| YAML non valido in `codemagic.yaml` | Copiare il file nel validatore integrato di Codemagic o controllare indentazione (2 spazi, niente tab). |
