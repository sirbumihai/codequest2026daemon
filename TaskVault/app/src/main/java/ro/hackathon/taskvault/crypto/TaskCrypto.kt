package ro.hackathon.taskvault.crypto

import org.bouncycastle.crypto.AsymmetricCipherKeyPair
import org.bouncycastle.crypto.hpke.HPKE
import ro.hackathon.taskvault.crypto.CryptoBox.b64
import ro.hackathon.taskvault.crypto.CryptoBox.unb64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/** Conținutul sensibil al unui task: există în clar DOAR pe telefoanele participanților. */
data class TaskPayload(val title: String, val description: String, val deadline: String)

/** Exact câmpurile din TASKS / CreateTask (base64 canonic). */
data class EncryptedTask(
    val encryptedPayload: String,
    val ivNonce: String,
    val authTag: String,
    val signature: String,
)

class IntegrityException(msg: String) : SecurityException(msg)

/**
 * Schema E2E, compatibilă cu serverul Daemon (security/CryptoFormat.java):
 *
 *  TEK = 32 octeți aleatori, unic per task.
 *
 *  Payload:   AES-256-GCM(TEK, nonce 12B, encode(title, description, deadline),
 *                         AAD = canonical("DAEMON-TASK-V1", taskId, creatorId))
 *             → encryptedPayload = b64(ciphertext), ivNonce = b64(nonce), authTag = b64(tag 16B)
 *
 *  Semnătura: Ed25519(creator) peste UTF-8 de
 *             "DAEMON-TASK-V1\n" + taskId + "\n" + creatorId + "\n" + ivNonce + "\n" + authTag + "\n" + encryptedPayload
 *             (exact ce verifică serverul în CryptoFormat.verifyTask)
 *
 *  encryptedTek (TASK_KEYS), per destinatar: HPKE RFC 9180, mod base,
 *             DHKEM(X25519, HKDF-SHA256) + HKDF-SHA256 + AES-256-GCM,
 *             info = "DAEMON-TEK-V1\n" + taskId + "\n" + recipientId
 *             → "b64(enc 32B).b64(ciphertext 48B)"  (exact ce verifică serverul în validateEnvelope)
 *
 * Serverul validează formatele și semnătura, dar nu are niciodată TEK-ul.
 */
object TaskCrypto {
    private const val PAYLOAD_VERSION = 1
    private const val SIG_DOMAIN = "DAEMON-TASK-V1"

    fun newTek(): ByteArray = CryptoBox.randomBytes(CryptoBox.KEY_LEN)

    // ------------- payload -------------

    private fun encodePayload(p: TaskPayload): ByteArray {
        val bos = ByteArrayOutputStream()
        DataOutputStream(bos).use { out ->
            out.writeInt(PAYLOAD_VERSION)
            for (s in listOf(p.title, p.description, p.deadline)) {
                val b = s.toByteArray(Charsets.UTF_8)
                out.writeInt(b.size); out.write(b)
            }
        }
        return bos.toByteArray()
    }

    private fun decodePayload(b: ByteArray): TaskPayload {
        DataInputStream(ByteArrayInputStream(b)).use { inp ->
            val v = inp.readInt()
            if (v != PAYLOAD_VERSION) throw IntegrityException("versiune payload necunoscută: $v")
            fun str(): String {
                val n = inp.readInt()
                if (n < 0 || n > b.size) throw IntegrityException("payload malformat")
                val buf = ByteArray(n); inp.readFully(buf); return String(buf, Charsets.UTF_8)
            }
            return TaskPayload(str(), str(), str())
        }
    }

    private fun payloadAad(taskId: String, creatorId: String) = CryptoBox.canonical(SIG_DOMAIN, taskId, creatorId)

    /** Mesajul semnat, identic cu CryptoFormat.verifyTask de pe server. */
    fun signedMessage(taskId: String, creatorId: String, ivNonce: String, authTag: String, payload: String): ByteArray =
        listOf(SIG_DOMAIN, taskId, creatorId, ivNonce, authTag, payload).joinToString("\n").toByteArray(Charsets.UTF_8)

    fun encryptTask(taskId: String, creatorId: String, payload: TaskPayload, tek: ByteArray, signPriv: ByteArray): EncryptedTask {
        val nonce = CryptoBox.randomBytes(CryptoBox.NONCE_LEN)
        val pt = encodePayload(payload)
        val ctTag = CryptoBox.aesGcmEncrypt(tek, nonce, pt, payloadAad(taskId, creatorId))
        pt.fill(0)
        val ct = b64(ctTag.copyOfRange(0, ctTag.size - CryptoBox.TAG_LEN))
        val tag = b64(ctTag.copyOfRange(ctTag.size - CryptoBox.TAG_LEN, ctTag.size))
        val iv = b64(nonce)
        val sig = CryptoBox.ed25519Sign(signPriv, signedMessage(taskId, creatorId, iv, tag, ct))
        return EncryptedTask(ct, iv, tag, b64(sig))
    }

    /** Verifică întâi semnătura creatorului, apoi decriptează. Aruncă IntegrityException la orice neconcordanță. */
    fun decryptTask(taskId: String, creatorId: String, enc: EncryptedTask, tek: ByteArray, creatorSignPub: ByteArray): TaskPayload {
        val msg = signedMessage(taskId, creatorId, enc.ivNonce, enc.authTag, enc.encryptedPayload)
        val sigOk = try { CryptoBox.ed25519Verify(creatorSignPub, msg, unb64(enc.signature)) } catch (_: Exception) { false }
        if (!sigOk) throw IntegrityException("semnătura creatorului este invalidă")
        val pt = try {
            CryptoBox.aesGcmDecrypt(
                tek, unb64(enc.ivNonce), unb64(enc.encryptedPayload) + unb64(enc.authTag), payloadAad(taskId, creatorId),
            )
        } catch (e: Exception) {
            throw IntegrityException("tag GCM invalid (date modificate sau cheie greșită)")
        }
        return decodePayload(pt).also { pt.fill(0) }
    }

    // ------------- împachetarea TEK pentru un destinatar (HPKE) -------------

    private fun hpke() = HPKE(HPKE.mode_base, HPKE.kem_X25519_SHA256, HPKE.kdf_HKDF_SHA256, HPKE.aead_AES_GCM256)

    private fun wrapInfo(taskId: String, recipientId: String) =
        "DAEMON-TEK-V1\n$taskId\n$recipientId".toByteArray(Charsets.UTF_8)

    fun wrapTek(tek: ByteArray, taskId: String, recipientId: String, recipientEncPub: ByteArray): String {
        require(recipientEncPub.size == CryptoBox.X25519_LEN) { "cheie publică X25519 invalidă" }
        val h = hpke()
        val pkR = h.deserializePublicKey(recipientEncPub)
        val out = h.seal(pkR, wrapInfo(taskId, recipientId), ByteArray(0), tek, null, null, null)
        // BouncyCastle întoarce [ciphertext, enc]
        val ct = out[0]
        val enc = out[1]
        check(enc.size == 32 && ct.size == 48) { "HPKE: lungimi neașteptate enc=${enc.size} ct=${ct.size}" }
        return b64(enc) + "." + b64(ct)
    }

    fun unwrapTek(envelope: String, taskId: String, myUserId: String, myEncPriv: ByteArray, myEncPub: ByteArray): ByteArray {
        val parts = envelope.split('.')
        if (parts.size != 2) throw IntegrityException("encryptedTek malformat")
        val enc = try { unb64(parts[0]) } catch (_: Exception) { throw IntegrityException("encryptedTek malformat") }
        val ct = try { unb64(parts[1]) } catch (_: Exception) { throw IntegrityException("encryptedTek malformat") }
        if (enc.size != 32 || ct.size != 48) throw IntegrityException("encryptedTek are lungimi invalide")
        val h = hpke()
        val skR: AsymmetricCipherKeyPair = h.deserializePrivateKey(myEncPriv, myEncPub)
        return try {
            h.open(enc, skR, wrapInfo(taskId, myUserId), ByteArray(0), ct, null, null, null)
        } catch (e: Exception) {
            throw IntegrityException("nu pot despacheta cheia task-ului (nu îți este adresată sau a fost modificată)")
        }
    }
}
