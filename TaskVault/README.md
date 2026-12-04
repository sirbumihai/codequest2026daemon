# TaskVault – aplicația Android pentru serverul Daemon

Kotlin + Jetpack Compose · Room + SQLCipher · Retrofit/OkHttp peste TLS cu certificat pinned ·
BouncyCastle (X25519, Ed25519, HPKE, Argon2id). Backend: `sirbumihai/codequest2026daemon`, vezi **[SERVER.md](SERVER.md)**.

## 1. Setup pe Debian 12

```bash
sudo apt install -y qemu-kvm adb && sudo usermod -aG kvm $USER   # apoi logout/login
```
1. IntelliJ → Plugins → **Android** activat. Android SDK: **Platform 35** + **Build-Tools 35**.
2. Device Manager: un AVD **API 34/35, „Google APIs” x86_64**.
3. File → Open → `TaskVault/`. JDK pentru Gradle: 17 sau 21. Run `app`.
   (Dacă IntelliJ nu acceptă AGP 8.7.3, coboară versiunea în `build.gradle.kts` din rădăcină.)

## 2. Conectarea la server

Trebuie să se potrivească trei lucruri: **adresa** (`gradle.properties` → `taskvault.baseUrl`),
**certificatul** (`app/src/main/res/raw/server_cert.pem` = `daemon.crt` din repo-ul serverului) și
**lista de adrese de încredere** (`app/src/main/res/xml/network_security_config.xml`).
Certificatul actual acoperă `localhost`, `127.0.0.1`, `10.41.205.42`.

**A. Serverul pe laptopul colegului (`10.41.205.42`)**: e deja configurat. Verifică de pe Debian:
```bash
curl --cacert server-cert/daemon.crt https://10.41.205.42:8443/api/health
```
În aplicație, pe ecranul de login, butonul **Testează** face același lucru.

**B. Serverul pe același calculator cu emulatorul**:
```bash
adb reverse tcp:8443 tcp:8443      # localhost:8443 din emulator → localhost:8443 de pe Debian (o dată per pornire a emulatorului)
```
Apoi în `gradle.properties`: `taskvault.baseUrl=https://localhost:8443/` și rebuild.

**IP-ul colegului s-a schimbat?** El rulează `server-cert/regen-server-cert.sh <ip-nou>` în repo-ul lui și face commit
la `daemon.crt`. Tu rulezi `server-cert/import-cert.sh <cale>/daemon.crt`, actualizezi IP-ul în `gradle.properties`
și în `network_security_config.xml`, apoi rebuild.

| Ce vezi | Cauza |
|---|---|
| „Serverul nu poate fi contactat” | server oprit, IP greșit, firewall sau Wi-Fi cu client isolation (încercați hotspot) |
| „TLS eșuat…” | `server_cert.pem` nu e perechea `keystore.p12` de pe server, sau IP-ul nu e în SAN |
| „Utilizator sau parolă greșită” | 401 de la HTTP Basic |
| „Cheile private… nu există pe acest dispozitiv” | contul a fost creat pe alt emulator: fă cont nou de aici |
| „Cerere respinsă: Invalid task signature” | cheia publică de pe server nu e cea din seiful tău (baza serverului a fost resetată și contul re-creat de pe alt dispozitiv) |

## 3. Roluri

**Primul cont înregistrat pe server devine ADMIN**, toate celelalte USER (impus de server, nu există câmp de rol în UI).
Adminul face USER ↔ MANAGER și dezactivează conturi din ⚙ **Administrare**; nimeni nu poate crea alt admin prin
aplicație sau prin API. Detalii și ce faci cu o bază care are deja utilizatori: SERVER.md §2.

## 4. Structura

```
app/src/main/java/ro/hackathon/taskvault/
├── TaskVaultApp.kt / MainActivity.kt / Notifier.kt
├── crypto/      CryptoBox (primitive) · TaskCrypto (task E2E + HPKE) · KeyVault (seif per user)
│                AuditChain (lanț hash) · DbKeyProvider (cheia SQLCipher în Android Keystore)
├── data/        Session (Basic auth + chei în RAM) · AuthRepository · TaskRepository · AuditLogger
│   ├── local/   Room: local_identities, tasks (ciphertext), assignments, users_cache, groups_cache, audit_logs
│   └── remote/  Dto (oglinda ApiModels.java) · ApiService (rutele) · ApiClient (TLS, Basic, erori)
└── ui/          AppViewModel · Screens (Auth, Tasks, CreateTask, TaskDetail, Groups, Admin, Logs) · Components (FlowTree…)
server-cert/     daemon.crt · regen-server-cert.sh (pentru backend) · import-cert.sh (pentru mobil)
```

## 5. Securitate (pentru prezentare)

| Cerință | Implementare |
|---|---|
| E2E ≥ 128 biți | AES-256-GCM pe conținut; TEK împachetat cu HPKE (X25519 ~128 biți) per destinatar; Ed25519 pe task |
| Confidențialitate | serverul vede doar ciphertext; TLS pinned; SQLCipher; seif Argon2id per user; `FLAG_SECURE`; fără backup |
| Integritate | tag GCM + AAD; semnătura verificată **și de server, și de fiecare client**; lanț SHA-256 în jurnalul local |
| Autenticitate | HTTP Basic peste TLS; verificarea cheilor publice la login; TOFU pe cheile celorlalți |
| Disponibilitate | cache local offline; polling cu reîncercare; Postgres cu healthcheck pe server |
| Delegare ≤ 3, fără repetare | verificat în aplicație (UX) și pe server (`TaskService.delegate`) |
| Notificări | serverul creează notificări la CLOSED; aplicația decriptează titlul local și afișează notificarea |

**Limite asumate:** cheile private există doar pe telefonul de înregistrare; serverul vede metadatele (cine cu cine);
parola e trimisă la fiecare cerere (HTTP Basic, peste TLS); emulatorul are Keystore software, nu TEE.

## 6. Testul crypto

`app/src/test/java/CryptoSelfTest.kt` a rulat pe JVM cu o copie a `CryptoFormat.java` de pe server
(pachetul `servercheck`): serverul acceptă cheile, semnătura și envelope-urile produse de aplicație, iar atacurile
(cheie greșită, payload modificat, semnătură falsă, chei substituite, jurnal alterat) sunt respinse.
