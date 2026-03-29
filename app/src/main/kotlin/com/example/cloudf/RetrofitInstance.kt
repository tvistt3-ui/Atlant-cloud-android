package com.example.cloudf

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object RetrofitInstance {
    private var retrofit: Retrofit? = null
    private var lastCacheKey: String? = null
    private val gson = Gson()
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun getApi(context: Context? = null, forceConfig: ServerConfig? = null): ApiService {
        val ctx = context?.applicationContext ?: appContext ?: throw IllegalStateException("RetrofitInstance not initialized")
        if (appContext == null) appContext = ctx

        val current = forceConfig ?: run {
            val prefs = ctx.getSharedPreferences("cloudf_prefs", Context.MODE_PRIVATE)
            val serversJson = prefs.getString("server_list_json", "[]") ?: "[]"
            val currentId = prefs.getString("current_server_id", null)
            val list: List<ServerConfig> = gson.fromJson(serversJson, object : TypeToken<List<ServerConfig>>() {}.type)
            list.find { it.id == currentId } ?: list.firstOrNull()
        }

        val url = if (current != null) "http://${current.ip}:${current.port}/" else "http://127.0.0.1:8090/"
        val currentCacheKey = "${current?.id}|$url|${current?.apiToken}|${current?.memoryKey}"

        if (retrofit == null || lastCacheKey != currentCacheKey) {
            lastCacheKey = currentCacheKey
            val client = getUnsafeOkHttpClient()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.MINUTES)
                .writeTimeout(15, TimeUnit.MINUTES)
                .addInterceptor(SecureNetworkInterceptor(current))
                .build()

            retrofit = Retrofit.Builder()
                .baseUrl(url)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit!!.create(ApiService::class.java)
    }

    fun clearCache() {
        retrofit = null
        lastCacheKey = null
    }

    fun getUnsafeOkHttpClient(): OkHttpClient.Builder {
        val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
            override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = arrayOf()
        })
        val sslContext = SSLContext.getInstance("SSL")
        sslContext.init(null, trustAllCerts, java.security.SecureRandom())
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
    }

    fun getUnsafeOkHttpClientForCoil(config: ServerConfig?): OkHttpClient.Builder {
        return getUnsafeOkHttpClient().addInterceptor(SecureNetworkInterceptor(config))
    }
}
