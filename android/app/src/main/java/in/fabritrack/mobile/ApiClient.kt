package `in`.fabritrack.mobile

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Interceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Field
import retrofit2.http.Header

data class Dashboard(val enquiries: Int=0, val workers: Int=0, val projects: Int=0, val quotations: Int=0)
data class Enquiry(
    val customerName: String, val phone: String, val workType: String,
    val material: String, val dimensions: String, val quantity: Int,
    val location: String, val installationRequired: Boolean, val notes: String
)
data class CsrfResponse(val token: String)
interface FabriTrackApi {
    @GET("csrf") suspend fun csrf(): CsrfResponse
    @FormUrlEncoded @POST("login")
    suspend fun login(@Field("username") username: String, @Field("password") password: String,
                      @Field("_csrf") csrf: String): okhttp3.ResponseBody
    @GET("api/dashboard") suspend fun dashboard(): Dashboard
    @POST("api/enquiries") suspend fun addEnquiry(@Body enquiry: Enquiry,
        @Header("X-XSRF-TOKEN") csrf: String): Enquiry
}
object ApiClient {
    private const val BASE_URL = "https://fabritrack-c0kv.onrender.com/"
    @Volatile private var csrfToken: String = ""
    private val cookieJar = object : CookieJar {
        private val store = mutableMapOf<String, List<Cookie>>()
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(store) { val updated = store[url.host].orEmpty().associateBy { it.name }.toMutableMap(); cookies.forEach { updated[it.name] = it }; store[url.host] = updated.values.toList() }
        }
        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            synchronized(store) { store[url.host].orEmpty().filter { it.matches(url) } }
    }
    private val client = OkHttpClient.Builder().cookieJar(cookieJar)
        .addInterceptor(Interceptor { chain ->
            val request = chain.request().newBuilder()
            val token = csrfToken
            if (token.isNotBlank() && chain.request().method !in listOf("GET", "HEAD", "OPTIONS"))
                request.header("X-XSRF-TOKEN", token)
            chain.proceed(request.build())
        }).build()
    val api: FabriTrackApi = Retrofit.Builder().baseUrl(BASE_URL).client(client)
        .addConverterFactory(GsonConverterFactory.create()).build().create(FabriTrackApi::class.java)
    suspend fun signIn(username: String, password: String): Dashboard {
        csrfToken = api.csrf().token
        api.login(username, password, csrfToken).close()
        return api.dashboard()
    }
    fun csrfHeader(): String = csrfToken
}
