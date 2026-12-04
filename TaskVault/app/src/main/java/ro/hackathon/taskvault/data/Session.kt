package ro.hackathon.taskvault.data

import ro.hackathon.taskvault.crypto.CryptoBox
import ro.hackathon.taskvault.data.remote.UserDto

/**
 * Sesiunea curentă, DOAR în RAM:
 *  - credențialele pentru HTTP Basic (serverul nu emite token, deci parola e trimisă la fiecare cerere, peste TLS);
 *  - cheile private deschise din seif.
 * La logout cheile sunt suprascrise cu zero și referința la parolă dispare.
 */
class Session(
    val user: UserDto,
    val password: String,
    val keys: CryptoBox.IdentityKeys,
) {
    val userId get() = user.id
    val username get() = user.username
    val role get() = user.role
    fun wipe() = keys.wipe()
}

object SessionHolder {
    @Volatile
    var current: Session? = null

    fun require(): Session = current ?: throw IllegalStateException("Nu ești autentificat")

    fun clear() {
        current?.wipe()
        current = null
    }
}
