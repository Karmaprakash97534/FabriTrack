package in.fabritrack.mobile

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class Dashboard(val enquiries: Int=0, val workers: Int=0, val projects: Int=0, val quotations: Int=0)
data class Enquiry(
    val customerName: String, val phone: String, val workType: String,
    val material: String, val dimensions: String, val quantity: Int,
    val location: String, val installationRequired: Boolean, val notes: String
)
interface FabriTrackApi {
    @GET("dashboard") suspend fun dashboard(): Dashboard
    @POST("enquiries") suspend fun addEnquiry(@Body enquiry: Enquiry): Enquiry
}
object ApiClient {
    // Android emulator -> host computer. For a physical phone, replace with your PC LAN IP.
    private const val BASE_URL = "http://10.0.2.2:8080/api/"
    val api: FabriTrackApi = Retrofit.Builder().baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create()).build().create(FabriTrackApi::class.java)
}
