package ro.hackathon.taskvault.data.remote

import com.google.gson.Gson
import okhttp3.ConnectionSpec
import okhttp3.Credentials
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.TlsVersion
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ro.hackathon.taskvault.BuildConfig
import ro.hackathon.taskvault.data.SessionHolder
import java.io.IOException
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** Ce s-a negociat efectiv pe ultima conexiune: dovada că traficul e HTTPS/TLS. */
data class TlsInfo(
    val url: String,
    val tlsVersion: String,       // ex. TLSv1.3
    val cipherSuite: String,      // ex. TLS_AES_256_GCM_SHA384
    val httpProtocol: String,     // http/1.1 sau h2, ÎN INTERIORUL tunelului TLS
    val peerSubject: String,      // CN=Daemon
    val certSha256: String,       // amprenta certificatului serverului (= cel pinned din res/raw)
)

object ApiClient {
    private val gson = Gson()

    @Volatile
    var lastTls: TlsInfo? = null
        private set

    /** Network interceptor: are acces la conexiunea reală, deci la handshake-ul TLS. */
    private val tlsInspector = Interceptor { chain ->
        val conn = chain.connection()
        val hs = conn?.handshake()
        if (conn != null && hs != null) {
            val cert = hs.peerCertificates.firstOrNull() as? X509Certificate
            lastTls = TlsInfo(
                url = chain.request().url.toString(),
                tlsVersion = hs.tlsVersion.javaName,
                cipherSuite = hs.cipherSuite.javaName,
                httpProtocol = conn.protocol().toString(),
                peerSubject = cert?.subjectX500Principal?.name ?: "?",
                certSha256 = cert?.let {
                    MessageDigest.getInstance("SHA-256").digest(it.encoded).joinToString(":") { b -> "%02X".format(b) }
                } ?: "?",
            )
        }
        chain.proceed(chain.request())
    }

    fun basic(username: String, password: String): String = Credentials.basic(username, password, Charsets.UTF_8)

    /**
     * Serverul folosește HTTP Basic (fără sesiune, fără JWT): user:parolă pe fiecare cerere.
     * E acceptabil DOAR pentru că transportul e TLS cu certificat pinned.
     */
    private val authInterceptor = Interceptor { chain ->
        val req = chain.request()
        val s = SessionHolder.current
        if (req.header("Authorization") != null || s == null) {
            chain.proceed(req)
        } else {
            chain.proceed(req.newBuilder().header("Authorization", basic(s.username, s.password)).build())
        }
    }

    val api: ApiService by lazy {
        // Serverul permite TLSv1.2 și TLSv1.3; clientul acceptă doar suite AEAD moderne.
        val tls = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
            .tlsVersions(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2)
            .build()

        val logging = HttpLoggingInterceptor().apply {
            // BASIC = metodă, URL, cod, durată. Fără headere (Basic auth!) și fără body.
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }

        val client = OkHttpClient.Builder()
            .connectionSpecs(listOf(tls))
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .addNetworkInterceptor(tlsInspector)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    /** Mesaje de eroare pentru utilizator. Serverul răspunde cu {"error": "..."}. */
    fun humanError(t: Throwable): String = when (t) {
        is HttpException -> {
            val body = try { t.response()?.errorBody()?.string() } catch (_: Exception) { null }
            val serverMsg = try { gson.fromJson(body, ErrorDto::class.java)?.error } catch (_: Exception) { null }
            when (t.code()) {
                401 -> "Utilizator sau parolă greșită"
                403 -> "Nu ai dreptul: " + (serverMsg ?: "acțiune interzisă pentru rolul tău")
                404 -> serverMsg ?: "Resursă inexistentă"
                409 -> "Conflict: " + (serverMsg ?: "regulă încălcată")
                400 -> "Cerere respinsă: " + (serverMsg ?: "date invalide")
                else -> "Eroare server ${t.code()}" + (serverMsg?.let { ": $it" } ?: "")
            }
        }
        is SSLException -> "TLS eșuat: certificatul serverului nu e cel de încredere sau IP-ul nu e în certificat (${t.message})"
        is IOException -> "Serverul nu poate fi contactat la ${BuildConfig.BASE_URL} (${t.message})"
        else -> t.message ?: t.javaClass.simpleName
    }
}
