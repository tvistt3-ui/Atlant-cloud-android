package com.example.cloudf

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {
    @POST("/list")
    @Headers("X-Encrypt-Body: true")
    suspend fun listFiles(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/delete")
    @Headers("X-Encrypt-Body: true")
    suspend fun deleteFile(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @Multipart
    @POST("/upload")
    suspend fun uploadFile(
        @Header("X-Encryption-IV") iv: String?,
        @Header("X-Upload-Meta-IV") metaIv: String?,
        @Part("meta") meta: RequestBody,
        @Part file: MultipartBody.Part
    ): Response<ResponseBody>

    @Streaming
    @POST("/download")
    @Headers("X-Encrypt-Body: true")
    suspend fun downloadFile(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/download")
    @Headers("X-Encrypt-Body: true")
    suspend fun getFileText(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/root")
    @Headers("X-Encrypt-Body: true")
    suspend fun rootList(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @Streaming
    @POST("/root")
    @Headers("X-Encrypt-Body: true")
    suspend fun rootDownload(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/root")
    @Headers("X-Encrypt-Body: true")
    suspend fun rootGetText(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/root")
    @Headers("X-Encrypt-Body: true")
    suspend fun rootDelete(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/root")
    @Headers("X-Encrypt-Body: true")
    suspend fun rootMkdir(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/mkdir")
    @Headers("X-Encrypt-Body: true")
    suspend fun mkdir(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/stats")
    @Headers("X-Encrypt-Body: true")
    suspend fun getStats(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/exec")
    @Headers("X-Encrypt-Body: true")
    suspend fun executeSecureCommand(@Body body: EncryptedRequestWrapper): Response<ResponseBody>

    @POST("/thumb")
    @Headers("X-Encrypt-Body: true")
    suspend fun getThumbnail(@Body body: EncryptedRequestWrapper): Response<ResponseBody>
}
