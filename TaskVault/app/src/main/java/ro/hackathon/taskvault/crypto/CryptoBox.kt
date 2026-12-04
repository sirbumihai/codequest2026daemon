package ro.hackathon.taskvault.crypto

import org.bouncycastle.crypto.agreement.X25519Agreement
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters
import org.bouncycastle.crypto.params.X25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Primitive criptografice de bază. Fără dependențe Android, ca să poată fi testat pe JVM.
 *
 *  - AES-256-GCM (JCA)          → confidențialitate + integritate (tag 128 biți)
 *  - X25519 (BouncyCastle)      → acord de chei (~128 biți securitate)
 *  - Ed25519 (BouncyCastle)     → semnături (~128 biți securitate)
 *  - HKDF-SHA256                → derivare chei din secretul ECDH
 *  - Argon2id                   → derivare cheie din parolă (memory-hard)
 */
object CryptoBox {
    const val KEY_LEN = 32
    const val NONCE_LEN = 12
    const val TAG_LEN = 16
    const val X25519_LEN = 32
    const val ED25519_LEN = 32

    private val rng = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { rng.nextBytes(it) }

    // ---------------- AES-256-GCM ----------------

    /** Returnează ciphertext || tag (16 octeți). */
    fun aesGcmEncrypt(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray {
        require(key.size == KEY_LEN) { "cheie AES invalidă" }
        require(nonce.size == NONCE_LEN) { "nonce invalid" }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_LEN * 8, nonce))
        c.updateAAD(aad)
        return c.doFinal(plaintext)
    }

    /** Aruncă javax.crypto.AEADBadTagException dacă tag-ul/AAD/cheia nu corespund. */
    fun aesGcmDecrypt(key: ByteArray, nonce: ByteArray, ciphertextAndTag: ByteArray, aad: ByteArray): ByteArray {
        require(key.size == KEY_LEN) { "cheie AES invalidă" }
        require(nonce.size == NONCE_LEN) { "nonce invalid" }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_LEN * 8, nonce))
        c.updateAAD(aad)
        return c.doFinal(ciphertextAndTag)
    }

    // ---------------- KDF-uri ----------------

    data class Argon2Params(val memoryKiB: Int = 19_456, val iterations: Int = 2, val parallelism: Int = 1)

    fun argon2id(password: CharArray, salt: ByteArray, p: Argon2Params, outLen: Int = KEY_LEN): ByteArray {
        val pwBytes = utf8(password)
        try {
            val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withSalt(salt)
                .withMemoryAsKB(p.memoryKiB)
                .withIterations(p.iterations)
                .withParallelism(p.parallelism)
                .build()
            val gen = Argon2BytesGenerator()
            gen.init(params)
            val out = ByteArray(outLen)
            gen.generateBytes(pwBytes, out)
            return out
        } finally {
            pwBytes.fill(0)
        }
    }

    fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, outLen: Int = KEY_LEN): ByteArray {
        val gen = HKDFBytesGenerator(SHA256Digest())
        gen.init(HKDFParameters(ikm, salt, info))
        return ByteArray(outLen).also { gen.generateBytes(it, 0, outLen) }
    }

    fun sha256(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        parts.forEach { md.update(it) }
        return md.digest()
    }

    // ---------------- Chei de identitate ----------------

    class IdentityKeys(
        val encPriv: ByteArray,   // X25519 privată (32)
        val encPub: ByteArray,    // X25519 publică (32)
        val signPriv: ByteArray,  // Ed25519 privată / seed (32)
        val signPub: ByteArray,   // Ed25519 publică (32)
    ) {
        /** Suprascrie cheile private în memorie (la logout). */
        fun wipe() {
            encPriv.fill(0); signPriv.fill(0)
        }
    }

    fun generateIdentity(): IdentityKeys {
        val x = X25519PrivateKeyParameters(rng)
        val e = Ed25519PrivateKeyParameters(rng)
        return IdentityKeys(
            encPriv = x.encoded,
            encPub = x.generatePublicKey().encoded,
            signPriv = e.encoded,
            signPub = e.generatePublicKey().encoded,
        )
    }

    fun x25519PublicFromPrivate(priv: ByteArray): ByteArray =
        X25519PrivateKeyParameters(priv, 0).generatePublicKey().encoded

    fun ed25519PublicFromPrivate(priv: ByteArray): ByteArray =
        Ed25519PrivateKeyParameters(priv, 0).generatePublicKey().encoded

    /** X25519; aruncă IllegalStateException dacă rezultatul e zero (cheie publică de ordin mic). */
    fun x25519(priv: ByteArray, peerPub: ByteArray): ByteArray {
        require(peerPub.size == X25519_LEN) { "cheie publică X25519 invalidă" }
        val agreement = X25519Agreement()
        agreement.init(X25519PrivateKeyParameters(priv, 0))
        val out = ByteArray(agreement.agreementSize)
        agreement.calculateAgreement(X25519PublicKeyParameters(peerPub, 0), out, 0)
        return out
    }

    fun ed25519Sign(priv: ByteArray, message: ByteArray): ByteArray {
        val s = Ed25519Signer()
        s.init(true, Ed25519PrivateKeyParameters(priv, 0))
        s.update(message, 0, message.size)
        return s.generateSignature()
    }

    fun ed25519Verify(pub: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (pub.size != ED25519_LEN) return false
        return try {
            val s = Ed25519Signer()
            s.init(false, Ed25519PublicKeyParameters(pub, 0))
            s.update(message, 0, message.size)
            s.verifySignature(signature)
        } catch (_: Exception) {
            false
        }
    }

    // ---------------- Utilitare ----------------

    fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)

    fun hex(b: ByteArray): String = b.joinToString("") { "%02x".format(it) }

    fun utf8(chars: CharArray): ByteArray {
        val bb = Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(chars))
        val out = ByteArray(bb.remaining())
        bb.get(out)
        if (bb.hasArray()) bb.array().fill(0)
        return out
    }

    /**
     * Codificare canonică, fără ambiguitate: fiecare câmp = lungime (4 octeți, big-endian) + octeți.
     * Folosită pentru mesajele semnate și pentru AAD.
     */
    fun canonical(vararg fields: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (f in fields) {
            out.write(ByteBuffer.allocate(4).putInt(f.size).array())
            out.write(f)
        }
        return out.toByteArray()
    }

    fun canonical(vararg fields: String): ByteArray =
        canonical(*fields.map { it.toByteArray(Charsets.UTF_8) }.toTypedArray())
}
