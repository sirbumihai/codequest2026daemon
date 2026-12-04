package ro.hackathon.taskvault.crypto

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Passphrase-ul bazei SQLCipher.
 *
 * - 32 de octeți aleatori, generați la prima pornire. NU derivăm passphrase-ul din parola unui user:
 *   baza e comună tuturor conturilor de pe telefon.
 * - Passphrase-ul e salvat în SharedPreferences doar CRIPTAT (AES-256-GCM) cu o cheie din Android Keystore,
 *   care nu poate fi exportată (TEE / StrongBox pe telefoane reale, software pe emulator).
 *
 * Separarea între conturi nu se face aici, ci prin E2E (task-urile sunt ciphertext în DB) și prin seiful
 * de chei per user (KeyVault).
 */
object DbKeyProvider {
    private const val TAG = "DbKeyProvider"
    private const val ALIAS = "taskvault_db_kek"
    private const val PREFS = "taskvault_secure"
    private const val PREF_CT = "db_pass_ct"
    private const val PREF_IV = "db_pass_iv"

    /** Pentru ecranul de info / prezentare. */
    var securityLevelDescription: String = "necunoscut"
        private set

    fun getOrCreate(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val ct = prefs.getString(PREF_CT, null)
        val iv = prefs.getString(PREF_IV, null)

        if (ct != null && iv != null && ks.containsAlias(ALIAS)) {
            try {
                val key = ks.getKey(ALIAS, null) as SecretKey
                describe(key)
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, CryptoBox.unb64(iv)))
                return c.doFinal(CryptoBox.unb64(ct))
            } catch (e: Exception) {
                // Cheia din Keystore a dispărut sau datele au fost modificate: baza veche nu mai poate fi deschisă.
                Log.e(TAG, "Nu pot decripta passphrase-ul DB; resetez baza locală", e)
                context.deleteDatabase("taskvault.db")
            }
        }

        if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS)
        val key = generateKek()
        describe(key)
        val pass = CryptoBox.randomBytes(32)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key) // Keystore alege IV-ul (encrypt randomizat obligatoriu)
        val enc = c.doFinal(pass)
        prefs.edit()
            .putString(PREF_CT, CryptoBox.b64(enc))
            .putString(PREF_IV, CryptoBox.b64(c.iv))
            .apply()
        return pass
    }

    private fun generateKek(): SecretKey {
        fun spec(strongBox: Boolean): KeyGenParameterSpec {
            val b = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
            if (strongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) b.setIsStrongBoxBacked(true)
            return b.build()
        }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                gen.init(spec(strongBox = true))
                return gen.generateKey()
            } catch (_: StrongBoxUnavailableException) {
                Log.i(TAG, "StrongBox indisponibil, folosesc TEE/software")
            } catch (e: Exception) {
                Log.i(TAG, "StrongBox a eșuat (${e.javaClass.simpleName}), folosesc TEE/software")
            }
        }
        gen.init(spec(strongBox = false))
        return gen.generateKey()
    }

    @Suppress("DEPRECATION")
    private fun describe(key: SecretKey) {
        securityLevelDescription = try {
            val f = javax.crypto.SecretKeyFactory.getInstance(key.algorithm, "AndroidKeyStore")
            val info = f.getKeySpec(key, android.security.keystore.KeyInfo::class.java) as android.security.keystore.KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (info.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> "StrongBox (secure element)"
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> "TEE (TrustZone)"
                    KeyProperties.SECURITY_LEVEL_SOFTWARE -> "software (emulator?)"
                    else -> "necunoscut (${info.securityLevel})"
                }
            } else {
                if (info.isInsideSecureHardware) "hardware securizat" else "software"
            }
        } catch (e: Exception) {
            "necunoscut"
        }
    }
}
