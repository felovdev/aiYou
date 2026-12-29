package dev.felov.aiyou.data.remote

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Streaming
import retrofit2.http.Url

interface AiApiService {
    /**
     * @Streaming запрещает Retrofit буферизовать тело ответа целиком,
     * поэтому SSE-чанки становятся доступны сразу по мере прихода.
     */
    @Streaming
    @POST
    suspend fun streamChatCompletion(
        @Url url: String,
        @Header("Authorization") authorization: String?,
        @Header("Accept") accept: String,
        @Body body: RequestBody,
    ): Response<ResponseBody>
}

