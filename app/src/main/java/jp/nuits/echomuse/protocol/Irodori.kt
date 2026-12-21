package jp.nuits.echomuse.protocol

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object Irodori {
    private val client = OkHttpClient.Builder().followRedirects(false)
        .readTimeout(90, TimeUnit.SECONDS).callTimeout(95, TimeUnit.SECONDS).build()

    suspend fun render(voice: String, text: String): ByteArray = suspendCancellableCoroutine { cont ->
        val json = JSONObject().put("model", "irodori-tts").put("voice", voice)
            .put("input", text).put("response_format", "pcm")
        val call = client.newCall(Request.Builder().url("https://tts.fandaun.home.arpa/v1/audio/speech")
            .post(json.toString().toRequestBody("application/json".toMediaType())).build())
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)
            override fun onResponse(call: Call, response: Response) {
                cont.resumeWith(runCatching {
                    response.use {
                        val body = it.body ?: throw IOException("No speech")
                        check(it.isSuccessful && body.contentType()?.subtype == "pcm")
                        check(body.contentLength() in 2L..14400000L)
                        body.bytes().also { data -> check(data.size % 2 == 0) }
                    }
                })
            }
        })
    }
}
