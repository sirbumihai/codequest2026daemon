package ro.hackathon.taskvault.crypto

/**
 * Seif pentru cheile private ale UNUI utilizator, protejat cu parola lui.
 *
 *   KEK        = Argon2id(parolă, salt aleator 16 B, m=19 MiB, t=2, p=1)   → 32 B
 *   ciphertext = AES-256-GCM(KEK, nonce, x25519Priv || ed25519Priv, AAD = canonical("TV1-VAULT", username))
 *
 * Parola NU se „hash-uiește" pentru asta. Hash-ul e unidirecțional și nu are cum să decripteze ceva.
 * Din parolă se DERIVĂ o cheie (KDF), iar cu ea se CRIPTEAZĂ cheile private.
 *
 * Fiecare cont de pe telefon are propriul seif (propriul rând în local_identities). Managerul și
 * userul de pe același dispozitiv nu își pot deschide unul altuia cheile fără parolă.
 */
object KeyVault {
    class Sealed(
        val salt: ByteArray,
        val nonce: ByteArray,
        val ciphertext: ByteArray,
        val params: CryptoBox.Argon2Params,
    )

    class WrongPasswordException : SecurityException("parolă greșită sau seif corupt")

    private fun aad(username: String) = CryptoBox.canonical("TV1-VAULT", username.lowercase())

    fun seal(username: String, password: CharArray, keys: CryptoBox.IdentityKeys,
             params: CryptoBox.Argon2Params = CryptoBox.Argon2Params()): Sealed {
        val salt = CryptoBox.randomBytes(16)
        val kek = CryptoBox.argon2id(password, salt, params)
        val nonce = CryptoBox.randomBytes(CryptoBox.NONCE_LEN)
        val plain = keys.encPriv + keys.signPriv
        try {
            return Sealed(salt, nonce, CryptoBox.aesGcmEncrypt(kek, nonce, plain, aad(username)), params)
        } finally {
            kek.fill(0); plain.fill(0)
        }
    }

    /** Deschide seiful și verifică dacă cheile private corespund cheilor publice înregistrate. */
    fun open(username: String, password: CharArray, sealed: Sealed,
             expectedEncPub: ByteArray, expectedSignPub: ByteArray): CryptoBox.IdentityKeys {
        val kek = CryptoBox.argon2id(password, sealed.salt, sealed.params)
        val plain = try {
            CryptoBox.aesGcmDecrypt(kek, sealed.nonce, sealed.ciphertext, aad(username))
        } catch (e: Exception) {
            throw WrongPasswordException()
        } finally {
            kek.fill(0)
        }
        val encPriv = plain.copyOfRange(0, 32)
        val signPriv = plain.copyOfRange(32, 64)
        plain.fill(0)
        val keys = CryptoBox.IdentityKeys(
            encPriv, CryptoBox.x25519PublicFromPrivate(encPriv),
            signPriv, CryptoBox.ed25519PublicFromPrivate(signPriv),
        )
        if (!keys.encPub.contentEquals(expectedEncPub) || !keys.signPub.contentEquals(expectedSignPub)) {
            keys.wipe()
            throw IntegrityException("cheile din seif nu corespund cheilor publice așteptate")
        }
        return keys
    }
}
