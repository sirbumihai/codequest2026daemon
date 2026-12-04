import ro.hackathon.taskvault.crypto.*
import java.util.UUID

// Rulat pe JVM împreună cu o copie a security/CryptoFormat.java din serverul Daemon
// (pachetul servercheck), ca să verificăm că serverul acceptă exact ce produce aplicația.

fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg"); println("ok  - $msg") }
inline fun expectThrows(msg: String, block: () -> Unit) {
    val threw = try { block(); false } catch (e: Exception) { true }
    check(threw, msg)
}

fun main() {
    val server = servercheck.CryptoFormat()
    val alice = CryptoBox.generateIdentity()
    val bob = CryptoBox.generateIdentity()
    val eve = CryptoBox.generateIdentity()
    val taskId = UUID.randomUUID().toString()
    val aliceId = UUID.randomUUID().toString(); val bobId = UUID.randomUUID().toString()

    // 0. serverul acceptă cheile publice generate de aplicație
    server.validateKeys(CryptoBox.b64(alice.encPub), CryptoBox.b64(alice.signPub))
    check(true, "serverul acceptă cheile publice (X25519 + Ed25519, base64 canonic)")

    // 1. creare task
    val tek = TaskCrypto.newTek()
    val payload = TaskPayload("Audit ședință", "Descriere cu diacritice: ăîșțâ 🚀", "2026-12-05")
    val enc = TaskCrypto.encryptTask(taskId, aliceId, payload, tek, alice.signPriv)
    server.verifyTask(UUID.fromString(taskId), UUID.fromString(aliceId), enc.encryptedPayload, enc.ivNonce,
        enc.authTag, enc.signature, CryptoBox.b64(alice.signPub))
    check(true, "serverul acceptă semnătura task-ului (DAEMON-TASK-V1)")
    check(enc.ivNonce.length <= 24 && enc.authTag.length <= 32 && enc.signature.length <= 88, "lungimile respectă @Size din CreateTask")

    val forAlice = TaskCrypto.wrapTek(tek, taskId, aliceId, alice.encPub)
    val forBob = TaskCrypto.wrapTek(tek, taskId, bobId, bob.encPub)
    server.validateEnvelope(forBob)
    check(forBob.length <= 256, "serverul acceptă envelope-ul HPKE enc.ciphertext (${forBob.length} caractere ≤ 256)")

    val tekA = TaskCrypto.unwrapTek(forAlice, taskId, aliceId, alice.encPriv, alice.encPub)
    check(TaskCrypto.decryptTask(taskId, aliceId, enc, tekA, alice.signPub) == payload, "creatorul își decriptează task-ul")
    val tekB = TaskCrypto.unwrapTek(forBob, taskId, bobId, bob.encPriv, bob.encPub)
    check(TaskCrypto.decryptTask(taskId, aliceId, enc, tekB, alice.signPub) == payload, "destinatarul decriptează task-ul")

    // 2. atacuri
    expectThrows("Eve nu poate despacheta cheia lui Bob") { TaskCrypto.unwrapTek(forBob, taskId, bobId, eve.encPriv, eve.encPub) }
    expectThrows("cheia lui Bob nu poate fi mutată pe alt task") { TaskCrypto.unwrapTek(forBob, "alt-task", bobId, bob.encPriv, bob.encPub) }
    expectThrows("cheia lui Bob nu poate fi re-atribuită altui userId") { TaskCrypto.unwrapTek(forBob, taskId, "eve", bob.encPriv, bob.encPub) }
    val flipped = CryptoBox.unb64(enc.encryptedPayload).also { it[0] = (it[0].toInt() xor 1).toByte() }
    val tampered = enc.copy(encryptedPayload = CryptoBox.b64(flipped))
    expectThrows("payload modificat => respins de client") { TaskCrypto.decryptTask(taskId, aliceId, tampered, tekB, alice.signPub) }
    expectThrows("payload modificat => respins și de server") {
        server.verifyTask(UUID.fromString(taskId), UUID.fromString(aliceId), tampered.encryptedPayload, enc.ivNonce,
            enc.authTag, enc.signature, CryptoBox.b64(alice.signPub))
    }
    expectThrows("semnătură de la alt creator => respins") { TaskCrypto.decryptTask(taskId, aliceId, enc, tekB, eve.signPub) }
    expectThrows("ciphertext mutat pe alt taskId => respins") { TaskCrypto.decryptTask(UUID.randomUUID().toString(), aliceId, enc, tekB, alice.signPub) }
    val forged = TaskCrypto.encryptTask(taskId, aliceId, TaskPayload("fals", "", ""), tek, eve.signPriv)
    expectThrows("task falsificat (semnat de altcineva) => respins") { TaskCrypto.decryptTask(taskId, aliceId, forged, tekB, alice.signPub) }

    // 3. seiful de chei
    val pw = "Parola#Sigura123".toCharArray()
    val t0 = System.currentTimeMillis()
    val sealed = KeyVault.seal("alice", pw, alice)
    println("    Argon2id (19 MiB, t=2) a durat ${System.currentTimeMillis() - t0} ms pe JVM")
    val opened = KeyVault.open("alice", pw, sealed, alice.encPub, alice.signPub)
    check(opened.encPriv.contentEquals(alice.encPriv) && opened.signPriv.contentEquals(alice.signPriv), "seiful se deschide cu parola corectă")
    expectThrows("parolă greșită => respins") { KeyVault.open("alice", "gresit".toCharArray(), sealed, alice.encPub, alice.signPub) }
    expectThrows("seiful lui Alice nu se deschide ca alt username") { KeyVault.open("bob", pw, sealed, alice.encPub, alice.signPub) }
    expectThrows("chei publice substituite de server => respins") { KeyVault.open("alice", pw, sealed, eve.encPub, eve.signPub) }

    // 4. lanțul de audit
    val entries = mutableListOf<AuditChain.Entry>()
    var prev = AuditChain.GENESIS
    for (i in 0 until 5) {
        val h = AuditChain.computeHash(prev, "id$i", "alice", "ACTION$i", "t$i", null, 1000L + i)
        entries += AuditChain.Entry("id$i", "alice", "ACTION$i", "t$i", null, 1000L + i, prev, h); prev = h
    }
    check(AuditChain.firstBroken(entries) == null, "lanțul de audit e intact")
    check(AuditChain.firstBroken(entries.toMutableList().also { it[2] = it[2].copy(action = "X") }) == 2, "modificarea intrării 2 este detectată")
    check(AuditChain.firstBroken(entries.toMutableList().also { it.removeAt(1) }) == 1, "ștergerea unei intrări este detectată")

    println("\nTOATE TESTELE AU TRECUT")
}
