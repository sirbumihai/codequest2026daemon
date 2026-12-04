package ro.hackathon.taskvault.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ro.hackathon.taskvault.crypto.CryptoBox
import ro.hackathon.taskvault.crypto.IntegrityException
import ro.hackathon.taskvault.crypto.KeyVault
import ro.hackathon.taskvault.data.local.IdentityDao
import ro.hackathon.taskvault.data.local.LocalIdentity
import ro.hackathon.taskvault.data.remote.ApiClient
import ro.hackathon.taskvault.data.remote.ApiService
import ro.hackathon.taskvault.data.remote.RegisterRequest
import ro.hackathon.taskvault.data.remote.UserDto

class NoLocalKeysException(username: String) : IllegalStateException(
    "Contul „$username” nu are cheile private pe acest dispozitiv (a fost înregistrat pe alt telefon/emulator " +
        "sau datele aplicației au fost șterse). Fără ele task-urile nu pot fi decriptate."
)

/** Aceleași reguli ca RegisterRequest.java pe server, verificate local pentru mesaje clare. */
object CredentialRules {
    private val USERNAME = Regex("^[a-zA-Z0-9_.-]{3,50}$")
    fun check(username: String, password: String) {
        require(USERNAME.matches(username)) { "Username: 3–50 caractere, doar litere, cifre, _ . -" }
        require(password.length >= 8) { "Parola trebuie să aibă minim 8 caractere" }
        require(password.toByteArray(Charsets.UTF_8).size <= 72) { "Parola depășește 72 de octeți (limita BCrypt)" }
    }
}

class AuthRepository(
    private val api: ApiService,
    private val identities: IdentityDao,
    private val audit: AuditLogger,
) {
    suspend fun health(): String = withContext(Dispatchers.IO) {
        val h = api.health()
        "${h.application ?: "server"}: ${h.status ?: "?"}"
    }

    /**
     * Înregistrare. Contul se creează mereu cu rolul USER (decide serverul, nu clientul).
     *  1. generează local X25519 + Ed25519; cheile private nu părăsesc telefonul
     *  2. POST /api/auth/register cu cheile PUBLICE (serverul le validează în CryptoFormat.validateKeys)
     *  3. criptează cheile private cu Argon2id(parolă) și le salvează în baza locală criptată
     */
    suspend fun register(username: String, password: String): UserDto = withContext(Dispatchers.Default) {
        val uname = username.trim().lowercase()
        CredentialRules.check(uname, password)
        val keys = CryptoBox.generateIdentity()
        try {
            val user = api.register(
                RegisterRequest(uname, password, CryptoBox.b64(keys.encPub), CryptoBox.b64(keys.signPub))
            )
            val pw = password.toCharArray()
            val sealed = KeyVault.seal(uname, pw, keys)
            pw.fill('\u0000')
            identities.upsert(
                LocalIdentity(
                    username = uname,
                    userId = user.id,
                    role = user.role,
                    publicKeyEnc = CryptoBox.b64(keys.encPub),
                    publicKeySign = CryptoBox.b64(keys.signPub),
                    vaultSalt = CryptoBox.b64(sealed.salt),
                    vaultNonce = CryptoBox.b64(sealed.nonce),
                    vaultCiphertext = CryptoBox.b64(sealed.ciphertext),
                    kdfMemoryKiB = sealed.params.memoryKiB,
                    kdfIterations = sealed.params.iterations,
                    kdfParallelism = sealed.params.parallelism,
                    createdAt = System.currentTimeMillis(),
                )
            )
            audit.log(uname, AuditAction.REGISTER, user.id)
            user
        } finally {
            keys.wipe()
        }
    }

    /**
     * Login:
     *  1. GET /api/auth/login cu HTTP Basic → profilul (inclusiv ROLUL curent, setat de admin)
     *  2. deschide seiful local cu parola
     *  3. verifică dacă cheile publice de pe server = cele din seif (detectează substituirea de către server)
     */
    suspend fun login(username: String, password: String): Session = withContext(Dispatchers.Default) {
        val uname = username.trim().lowercase()
        val user = try {
            api.login(ApiClient.basic(uname, password))
        } catch (e: Exception) {
            audit.log(uname, AuditAction.LOGIN_FAILED, details = "server")
            throw e
        }
        val identity = identities.find(uname) ?: run {
            audit.log(uname, AuditAction.LOGIN_FAILED, details = "no-local-keys")
            throw NoLocalKeysException(uname)
        }
        if (identity.userId != user.id) {
            throw IntegrityException("ID-ul utilizatorului de pe server nu corespunde celui local")
        }
        val sealed = KeyVault.Sealed(
            CryptoBox.unb64(identity.vaultSalt),
            CryptoBox.unb64(identity.vaultNonce),
            CryptoBox.unb64(identity.vaultCiphertext),
            CryptoBox.Argon2Params(identity.kdfMemoryKiB, identity.kdfIterations, identity.kdfParallelism),
        )
        val pw = password.toCharArray()
        val keys = try {
            KeyVault.open(
                uname, pw, sealed,
                expectedEncPub = CryptoBox.unb64(user.publicKeyEnc),
                expectedSignPub = CryptoBox.unb64(user.publicKeySign),
            )
        } catch (e: Exception) {
            audit.log(uname, AuditAction.INTEGRITY_FAIL, details = "vault: ${e.message}")
            throw e
        } finally {
            pw.fill('\u0000')
        }
        val session = Session(user, password, keys)
        SessionHolder.clear()
        SessionHolder.current = session
        audit.log(uname, AuditAction.LOGIN, user.id, "role=${user.role}")
        session
    }

    suspend fun logout() {
        SessionHolder.current?.let { audit.log(it.username, AuditAction.LOGOUT, it.userId) }
        SessionHolder.clear()
    }
}
