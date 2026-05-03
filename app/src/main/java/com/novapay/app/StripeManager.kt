package com.novapay.app

import android.content.Context
import com.stripe.android.PaymentConfiguration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object StripeManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun init(context: Context) {
        PaymentConfiguration.init(
            context,
            BuildConfig.STRIPE_PUBLISHABLE_KEY
        )
    }

    // In production, this call must go to YOUR backend server (never call Stripe secret key from client)
    // Your backend creates the PaymentIntent and returns the client_secret
    suspend fun createPaymentIntent(amountCents: Long): PaymentResult {
        return withContext(Dispatchers.IO) {
            try {
                // Replace with your own backend URL
                val backendUrl = BuildConfig.BACKEND_URL
                val json = JSONObject().apply {
                    put("amount", amountCents)
                    put("currency", "cad")
                    put("payment_method_types", "card")
                }
                val body = json.toString().toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url("$backendUrl/create-payment-intent")
                    .post(body)
                    .build()

                val response = client.newCall(request).execute()
                if (response.isSuccessful) {
                    val responseBody = response.body?.string() ?: ""
                    val responseJson = JSONObject(responseBody)
                    PaymentResult(
                        success = true,
                        clientSecret = responseJson.optString("client_secret"),
                        paymentIntentId = responseJson.optString("id")
                    )
                } else {
                    PaymentResult(success = false, error = "Erreur serveur: ${response.code}")
                }
            } catch (e: Exception) {
                PaymentResult(success = false, error = e.message ?: "Erreur inconnue")
            }
        }
    }
}

data class PaymentResult(
    val success: Boolean,
    val clientSecret: String? = null,
    val paymentIntentId: String? = null,
    val error: String? = null
)
