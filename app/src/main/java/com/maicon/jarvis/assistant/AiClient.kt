package com.maicon.jarvis.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.maicon.jarvis.data.AssistantPrefs
import com.maicon.jarvis.data.SecretStore
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.util.concurrent.Executors

class AiClient(context: Context) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun ask(question: String, callback: (String) -> Unit) {
        executor.execute {
            val answer = try {
                request(question)
            } catch (error: Exception) {
                "Não consegui acessar o serviço de IA. Verifique internet, endereço, modelo e chave. Detalhe: " +
                    (error.message ?: "erro de conexão")
            }
            mainHandler.post { callback(answer) }
        }
    }

    private fun request(question: String): String {
        val key = SecretStore(appContext).read()
        if (key.isBlank()) {
            return "Meus comandos locais estão disponíveis. Para perguntas gerais, abra AJUSTES e configure uma chave de API de um provedor compatível."
        }

        val settings = AssistantPrefs(appContext)
        val base = settings.endpoint.trim().trimEnd('/')
        val requestUrl = if (base.endsWith("/chat/completions")) {
            base
        } else {
            "$base/chat/completions"
        }

        require(requestUrl.startsWith("https://")) {
            "Use um endpoint HTTPS por segurança."
        }
        require(settings.model.isNotBlank()) {
            "Informe o identificador do modelo."
        }

        val messages = JSONArray()
            .put(
                JSONObject()
                    .put("role", "system")
                    .put(
                        "content",
                        "Você é JARVIS, um assistente pessoal para Android. Responda em português do Brasil, com clareza e honestidade. Não afirme que executou ações no aparelho se elas não foram executadas pelo aplicativo. Para ações no dispositivo, instrua o usuário a usar os comandos locais disponíveis."
                    )
            )
            .put(
                JSONObject()
                    .put("role", "user")
                    .put("content", question)
            )

        val payload = JSONObject()
            .put("model", settings.model)
            .put("messages", messages)
            .put("temperature", 0.6)

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }

        return try {
            connection.outputStream.use {
                it.write(payload.toString().toByteArray(Charset.forName("UTF-8")))
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = stream?.bufferedReader(Charset.forName("UTF-8"))?.use {
                it.readText()
            }.orEmpty()

            if (status !in 200..299) {
                val detail = try {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                throw IllegalStateException(
                    "HTTP $status" + if (!detail.isNullOrBlank()) ": $detail" else ""
                )
            }

            val answer = JSONObject(body)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()

            if (answer.isBlank()) {
                "O provedor respondeu, mas não retornou texto."
            } else {
                answer.trim()
            }
        } finally {
            connection.disconnect()
        }
    }

    fun close() {
        executor.shutdownNow()
    }
}
