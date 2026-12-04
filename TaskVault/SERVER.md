# Integrarea cu serverul Daemon (`sirbumihai/codequest2026daemon`)

Aplicația e scrisă pe API-ul **real** din repo (commit `057e4ab`). Fișierul ăsta descrie ce folosește aplicația,
ce trebuie să facă cel care rulează serverul și ce am observat în backend.

## 1. Pornirea serverului (pe laptopul colegului)

```bash
export DB_PASSWORD=...        # parola Postgres
export SSL_PASSWORD=...       # parola keystore.p12
docker compose up -d          # Postgres 17 pe 127.0.0.1:5432
./mvnw spring-boot:run        # HTTPS pe 0.0.0.0:8443
curl --cacert daemon.crt https://localhost:8443/api/health   # {"status":"UP","application":"Daemon"}
```

`keystore.p12` (alias `daemon`) **nu e în git**, iar `daemon.crt` trebuie să fie perechea lui.
Dacă se schimbă IP-ul laptopului: `server-cert/regen-server-cert.sh <ip-nou>` în repo-ul serverului, commit
`daemon.crt`, apoi `server-cert/import-cert.sh` în proiectul Android și rebuild.

## 1b. Patch-ul cu regulile noi (OBLIGATORIU pentru versiunea actuală a aplicației)

`server-patch/daemon-rules.patch` modifică 10 fișiere din backend:

| Regulă | Unde |
|---|---|
| primul cont înregistrat devine ADMIN, restul USER (atomic, cu advisory lock) | `AuthService.register`, `UserRepository.lockRegistration` |
| rolul ADMIN **nu** se poate acorda prin API; un admin nu poate modifica/dezactiva alt admin | `UserService.changeRole` |
| `DELETE /api/admin/users/{id}` = **dezactivare** (soft delete): login blocat, scos din grupuri, nu mai primește task-uri | `UserService.deactivate`, `User.active`, `CustomUserDetailsService` |
| alocare/delegare doar către **același rol sau mai mic** (USER→USER, MANAGER→USER/MANAGER, ADMIN→oricine) | `TaskService.requireAllowedRecipients` |
| statusul (PENDING/CLOSED) îl schimbă **doar destinatarii**, nu creatorul/managerul | `TaskService.status` |
| conturile dezactivate nu pot fi adăugate în grupuri / nu primesc task-uri | `GroupService.add`, `TaskService.resolve` |
| audit pentru `CHANGE_ROLE`, `DEACTIVATE_USER` | `AuditAction` |

```bash
cd codequest2026daemon
git apply --check ../TaskVault/server-patch/daemon-rules.patch && git apply ../TaskVault/server-patch/daemon-rules.patch
docker exec -i daemon-postgres psql -U daemon_admin -d daemon_db < ../TaskVault/server-patch/migrate.sql
./mvnw spring-boot:run
```
`migrate.sql` e necesar: Hibernate 6 pune o constrângere CHECK pe coloana enum `audit_logs.action`, iar
`ddl-auto: update` nu o actualizează, deci fără el valorile noi de audit ar da eroare la INSERT.
Patch-ul nu a putut fi compilat aici (fără acces la Maven Central), deci prima compilare e la colegul de backend.

## 2. Roluri: cine ce poate

| Rol | Cum îl obții | Ce poate |
|---|---|---|
| **USER** | automat la înregistrare (serverul ignoră orice rol trimis) | creează task-uri **doar pentru alți USER**, deleagă ce a primit, pornește/închide task-urile primite |
| **MANAGER** | îl acordă un ADMIN din ecranul „Administrare” | + alocă și altor MANAGER, creează grupuri și administrează membrii grupurilor lui |
| **ADMIN** | **primul cont înregistrat pe server** (vezi mai jos); niciun admin nu poate crea alt admin prin aplicație | + USER↔MANAGER, dezactivează conturi, grupuri pentru alți manageri, audit global |

Înregistrarea nu mai are câmp de rol: nimeni nu se poate face singur manager sau admin.
Serverul impune asta (`AuthService.register` → `Role.USER`), iar UI-ul doar arată ce e permis.

### Primul ADMIN: primul cont înregistrat

`AuthService.register` (din patch): dacă tabela `users` e **goală**, contul primește ADMIN; toate celelalte, USER.
Rolul nu vine niciodată din cerere. Un `pg_advisory_xact_lock` serializează înregistrările, ca două cereri
simultane pe o bază goală să nu devină amândouă admin. Evenimentul apare în audit (`REGISTER` + `CHANGE_ROLE`)
și în log (`Bootstrap: first registered user '…' is ADMIN`).

**Atenție:** fereastra de risc e între pornirea unui server cu baza goală și prima înregistrare.
Oricine ajunge primul devine admin, așa că **adminul se înregistrează imediat după primul start**.

Baza voastră are deja utilizatori, deci regula nu se mai declanșează singură. Două variante:
- **reset complet** (toți își refac conturile, apoi te înregistrezi PRIMUL):
  ```bash
  docker compose down -v && docker compose up -d     # șterge volumul Postgres
  ```
  Pe telefoane nu trebuie șters nimic: la re-înregistrare, seiful local al aceluiași username e înlocuit.
- **fără reset**: promovare manuală, o singură dată:
  ```bash
  docker exec -it daemon-postgres psql -U daemon_admin -d daemon_db -c "UPDATE users SET role='ADMIN' WHERE username='darian';"
  ```

După bootstrap, adminul face restul din aplicație: **Administrare → Roluri** (`PATCH /api/admin/users/{id}/role`,
doar USER/MANAGER) și **Dezactivează** (`DELETE /api/admin/users/{id}`). Al doilea admin se face tot din DB, deliberat.
Rolul nou se aplică imediat, pentru că serverul îl citește din DB la fiecare cerere. În aplicație îl vezi după re-login.

## 3. Rutele folosite de aplicație

| Acțiune în aplicație | Cerere |
|---|---|
| Testează conexiunea | `GET /api/health` (public) |
| Cont nou | `POST /api/auth/register` `{username, password, publicKeyEnc, publicKeySign}` |
| Login | `GET /api/auth/login` cu HTTP Basic |
| Toate celelalte | HTTP Basic pe fiecare cerere (serverul nu emite token) |
| Sincronizare | `GET /api/tasks`, apoi `GET /api/tasks/{id}/flow` pentru fiecare task, plus `GET /api/users`, `GET /api/groups` |
| Task nou | `POST /api/tasks` `{id, encryptedPayload, ivNonce, authTag, signature, recipient:{userId\|groupId}, keys:[{userId, encryptedTek}]}` |
| Delegare | `POST /api/tasks/{id}/delegate` `{parentAssignmentId, recipient, keys}` |
| Încep lucrul / Închide | `PATCH /api/tasks/{id}/status` `{status: PENDING\|CLOSED}` |
| Notificări | `GET /api/notifications` la fiecare 15 s, apoi `PATCH /api/notifications/{id}/read` |
| Grupuri | `GET/POST /api/groups`, `POST /api/groups/{id}/members`, `DELETE /api/groups/{id}/members/{userId}` |
| Jurnal server | `GET /api/audit/me`; adminul: `GET /api/admin/audit` |
| Roluri (admin) | `PATCH /api/admin/users/{id}/role` `{role}` |

## 4. Formatele criptografice (verificate cu `CryptoFormat.java`)

Testul `app/src/test/java/CryptoSelfTest.kt` rulează **o copie 1:1 a `CryptoFormat.java` de pe server** peste
ce produce aplicația. Serverul acceptă tot:

- chei publice: 32 B raw, base64 canonic (`validateKeys`, inclusiv verificarea low-order X25519);
- semnătura: Ed25519 peste `"DAEMON-TASK-V1\n{taskId}\n{creatorId}\n{ivNonce}\n{authTag}\n{encryptedPayload}"` (`verifyTask`);
- `encryptedTek`: HPKE RFC 9180 (DHKEM-X25519-HKDF-SHA256, HKDF-SHA256, AES-256-GCM),
  serializat `b64(enc 32 B) + "." + b64(ct 48 B)` (`validateEnvelope`);
  `info = "DAEMON-TEK-V1\n{taskId}\n{recipientId}"`, ceea ce leagă cheia de task și de destinatar.

## 5. Observații despre backend (pentru coleg)

1. **Nu există bootstrap pentru ADMIN în cod**, de aici comanda `psql` de mai sus. E o alegere bună, doar trebuie documentată la prezentare.
2. **BCrypt(12) la fiecare cerere** (HTTP Basic) costă ~250 ms CPU. O sincronizare face 3 + N cereri (N = numărul de task-uri),
   la fiecare 15 s, de pe fiecare telefon. La demo e ok. Dacă devine lent: `BCryptPasswordEncoder(10)` sau un
   endpoint care întoarce task-urile împreună cu flow-ul.
3. `GET /api/users` și `GET /api/groups` întorc **toți** utilizatorii și **toate** grupurile oricărui user logat.
   Aplicația are nevoie de cheile publice, deci e acceptabil, dar e o scurgere de metadate de menționat ca limită.
4. Creatorul unui task **nu poate face o a doua alocare inițială** (`delegate` cere `parentAssignmentId`, iar creatorul
   nu e destinatar). Aplicația respectă asta: creatorul alocă doar la creare.
5. `AuditAction.ACCESS_DENIED` există, dar nu e folosit nicăieri. Ar putea fi scris dintr-un `AccessDeniedHandler`.
6. Fără rate limiting la login. Brute-force-ul e frânat doar de BCrypt.

## 6. Cum demonstrezi că se folosește HTTPS (cerința de 5p)

1. **În aplicație:** pe ecranul de login, „Testează”. Cardul verde arată ce s-a negociat efectiv pe conexiune
   (citit din handshake-ul OkHttp): `TLSv1.3`, suita de cifrare (de ex. `TLS_AES_256_GCM_SHA384`), certificatul
   `CN=Daemon` și amprenta lui SHA-256. Același card apare și în „Jurnal”.
2. **HTTP în clar nu există:** serverul are un singur conector, TLS pe 8443:
   `curl http://10.41.205.42:8443/api/health` → `400 … This combination of host and port requires TLS`.
   Iar aplicația refuză `http://` din `network_security_config.xml` (`cleartextTrafficPermitted="false"`).
3. **Handshake-ul:** `openssl s_client -connect 10.41.205.42:8443 -servername localhost </dev/null | grep -E "Protocol|Cipher|subject"`
4. **Pe fir:** `sudo tcpdump -A -i any port 8443` în timp ce folosești aplicația. Vezi doar octeți aleatori
   (TLS Application Data), niciun JSON, nicio parolă. Același lucru se vede în Wireshark (filtru `tcp.port==8443`).
5. **Pinning (anti-MITM):** pune alt certificat în `res/raw/server_cert.pem`, sau pune un proxy (mitmproxy) între
   aplicație și server. Conexiunea eșuează cu „TLS eșuat”, deși proxy-ul are un certificat „valid” pentru el.
6. **Logcat:** `HttpLoggingInterceptor` (nivel BASIC) afișează `--> GET https://…`; headerele, deci parola din HTTP Basic, nu se loghează.
