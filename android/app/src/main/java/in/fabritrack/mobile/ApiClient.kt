package com.fabritrack.mobile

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
import retrofit2.http.PUT
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Field
import retrofit2.http.Header

data class Dashboard(val enquiries: Int=0, val workers: Int=0, val projects: Int=0, val quotations: Int=0)
data class Enquiry(
    val customerName: String="", val phone: String="", val workType: String="",
    val material: String="", val dimensions: String="", val quantity: Int=1,
    val location: String="", val installationRequired: Boolean=false, val notes: String="",
    val status: String="", val createdAt: String=""
)
data class CustomerAccount(val id: Long=0, val fullName: String="", val email: String="", val phone: String="")
data class ProjectSummary(val id: Long=0, val projectName: String="", val workType: String="", val location: String="", val status: String="", val targetDate: String="")
data class QuotationSummary(val id: Long=0, val workDescription: String="", val material: String="", val quantity: Int=0, val unitRate: String="", val totalAmount: String="", val status: String="")
data class CustomerEnquiryInput(val workType: String, val material: String, val dimensions: String, val quantity: Int, val location: String, val installationRequired: Boolean, val notes: String)
data class ProfileInput(val fullName: String, val phone: String)
data class RegisterInput(val fullName: String, val email: String, val phone: String, val password: String)
data class LoginInput(val email: String, val password: String)
data class CsrfResponse(val token: String)

interface FabriTrackApi {
    @GET("csrf") suspend fun csrf(): CsrfResponse
    @FormUrlEncoded @POST("login")
    suspend fun adminLogin(@Field("username") username: String, @Field("password") password: String,
                           @Field("_csrf") csrf: String): okhttp3.ResponseBody
    @GET("api/dashboard") suspend fun dashboard(): Dashboard
    @POST("api/enquiries") suspend fun addAdminEnquiry(@Body enquiry: Enquiry): Enquiry

    @POST("api/customer/register") suspend fun registerCustomer(@Body input: RegisterInput): CustomerAccount
    @POST("api/customer/login") suspend fun customerLogin(@Body input: LoginInput): CustomerAccount
    @POST("api/customer/logout") suspend fun customerLogout(): okhttp3.ResponseBody
    @GET("api/customer/me") suspend fun customerMe(): CustomerAccount
    @PUT("api/customer/profile") suspend fun updateProfile(@Body input: ProfileInput): CustomerAccount
    @GET("api/customer/enquiries") suspend fun myEnquiries(): List<Enquiry>
    @GET("api/customer/projects") suspend fun myProjects(): List<ProjectSummary>
    @GET("api/customer/quotations") suspend fun myQuotations(): List<QuotationSummary>
    @POST("api/customer/enquiries") suspend fun addCustomerEnquiry(@Body input: CustomerEnquiryInput): Enquiry
}

object ApiClient {
    private const val BASE_URL = "https://fabritrack-c0kv.onrender.com/"
    @Volatile private var csrfToken: String = ""
    private val cookieJar = object : CookieJar {
        private val store = mutableMapOf<String, List<Cookie>>()
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(store) {
                val updated = store[url.host].orEmpty().associateBy { it.name }.toMutableMap()
                cookies.forEach { updated[it.name] = it }
                store[url.host] = updated.values.toList()
            }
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

    suspend fun prepareSession() { csrfToken = api.csrf().token }
    suspend fun signInAdmin(username: String, password: String): Dashboard {
        prepareSession()
        api.adminLogin(username, password, csrfToken).use { }
        return api.dashboard()
    }
}
