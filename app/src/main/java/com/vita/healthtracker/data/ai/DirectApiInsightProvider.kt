package com.vita.healthtracker.data.ai

import com.vita.healthtracker.data.prefs.SettingsPreferences
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** API protocol dialect: most providers support OpenAI Chat Completions; Anthropic uses Messages API. */
enum class AiApiDialect { OPENAI, ANTHROPIC }

/** Provider preset with default HTTPS base URL, dialect, and model (all user-overridable). */
data class AiApiPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val dialect: AiApiDialect,
    val defaultModel: String,
)

object AiApiPresets {
    val ALL = listOf(
        AiApiPreset("deepseek", "DeepSeek", "https://api.deepseek.com/v1", AiApiDialect.OPENAI, "deepseek-chat"),
        AiApiPreset("anthropic", "Claude", "https://api.anthropic.com", AiApiDialect.ANTHROPIC, "claude-sonnet-4-6"),
        AiApiPreset("openai", "OpenAI", "https://api.openai.com/v1", AiApiDialect.OPENAI, "gpt-5.1"),
        AiApiPreset("moonshot", "Kimi", "https://api.moonshot.cn/v1", AiApiDialect.OPENAI, "kimi-latest"),
        AiApiPreset("qwen", "通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", AiApiDialect.OPENAI, "qwen-plus"),
        AiApiPreset("zhipu", "智谱", "https://open.bigmodel.cn/api/paas/v4", AiApiDialect.OPENAI, "glm-4.6"),
        AiApiPreset("gemini", "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", AiApiDialect.OPENAI, "gemini-2.5-flash"),
        AiApiPreset("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", AiApiDialect.OPENAI, "anthropic/claude-sonnet-4.5"),
        AiApiPreset("custom", "自定义", "", AiApiDialect.OPENAI, ""),
    )

    fun byId(id: String?): AiApiPreset = ALL.firstOrNull { it.id == id } ?: ALL.first()
}

/**
 * Direct HTTPS LLM API provider using user-supplied per-preset encrypted API keys.
 * Enforces HTTPS-only endpoints and supports immediate coroutine cancellation of in-flight network calls.
 */
class DirectApiInsightProvider(
    private val prefs: SettingsPreferences,
) : AiInsightProvider {

    private val json = Json {
        explicitNulls = false
        encodeDefaults = false
        ignoreUnknownKeys = true
    }
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.MINUTES)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private data class ApiConfig(
        val dialect: AiApiDialect,
        val baseUrl: String,
        val apiKey: String,
        val model: String,
    )

    override suspend fun analyze(payload: AiAnalysisPayload): AiInsight = withContext(Dispatchers.IO) {
        val cfg = resolveConfig()
        val dataJson = json.encodeToString(AiAnalysisPayload.serializer(), payload)
        val cycleEnabled = prefs.cycleTrackingEnabled.first()
        val includeCycle = cycleEnabled && payload.cycle.isNotEmpty()
        val locale = Locale.getDefault()
        val prompt = if (payload.focus == AiAnalysisPayload.FOCUS_TODAY) {
            AiAnalysisPrompt.buildToday(dataJson, includeCycle = includeCycle, locale = locale)
        } else {
            AiAnalysisPrompt.build(dataJson, includeCycle = includeCycle, locale = locale)
        }
        val text = complete(cfg, prompt, maxTokens = ANALYZE_MAX_TOKENS)
        val insight = runCatching {
            json.decodeFromString(AiInsight.serializer(), extractJsonObject(text))
        }.getOrElse {
            throw AiInsightException("模型返回了无法解析的内容, 换个模型或重试一次。", it)
        }
        if (insight.overall.isBlank()) {
            throw AiInsightException("分析结果缺少总评, 换个模型或重试一次。")
        }
        if (insight.model == null) insight.copy(model = cfg.model) else insight
    }

    /** Sends a minimal probe request to verify endpoint, API key, and model connectivity. */
    suspend fun testConnection(): String = withContext(Dispatchers.IO) {
        val cfg = resolveConfig()
        val ping = if (Locale.getDefault().language.equals("zh", ignoreCase = true)) {
            "请只回复两个字: 正常"
        } else {
            "Reply with only: OK"
        }
        complete(cfg, ping, maxTokens = 64)
        "连接正常 · ${cfg.model}"
    }

    // ─── Configuration ───────────────────────────────────────

    private suspend fun resolveConfig(): ApiConfig {
        val preset = AiApiPresets.byId(prefs.aiApiPreset.first())
        val baseUrl = prefs.aiApiBaseUrl.first().trim().ifEmpty { preset.baseUrl }
        val apiKey = prefs.getApiKeyForPreset(preset.id).trim()
        val model = prefs.aiApiModel.first().trim().ifEmpty { preset.defaultModel }
        if (baseUrl.isEmpty()) throw AiInsightException("请先在设置页填写 API 地址。")
        if (apiKey.isEmpty()) throw AiInsightException("请先在设置页填写 API Key。")
        if (model.isEmpty()) throw AiInsightException("请先在设置页填写模型名称。")
        return ApiConfig(preset.dialect, normalizeBaseUrl(baseUrl), apiKey, model)
    }

    // ─── Requests ────────────────────────────────────────────

    private suspend fun complete(cfg: ApiConfig, prompt: String, maxTokens: Int): String = when (cfg.dialect) {
        AiApiDialect.OPENAI -> completeOpenAi(cfg, prompt)
        AiApiDialect.ANTHROPIC -> completeAnthropic(cfg, prompt, maxTokens)
    }

    /** OpenAI Chat Completions protocol. */
    private suspend fun completeOpenAi(cfg: ApiConfig, prompt: String): String {
        val body = buildJsonObject {
            put("model", cfg.model)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", prompt)
                }
            }
        }
        val root = execute(
            cfg = cfg,
            url = resolveEndpointUrl(cfg.baseUrl, AiApiDialect.OPENAI),
            headers = mapOf("Authorization" to "Bearer ${cfg.apiKey}"),
            bodyJson = body.toString(),
        )
        val content = runCatching {
            root.jsonObject["choices"]!!.jsonArray[0]
                .jsonObject["message"]!!.jsonObject["content"]!!.jsonPrimitive.content
        }.getOrNull()
        if (content.isNullOrBlank()) throw AiInsightException("模型没有返回内容, 换个模型或重试一次。")
        return content
    }

    /** Anthropic Messages protocol. */
    private suspend fun completeAnthropic(cfg: ApiConfig, prompt: String, maxTokens: Int): String {
        val body = buildJsonObject {
            put("model", cfg.model)
            put("max_tokens", maxTokens)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", prompt)
                }
            }
        }
        val root = execute(
            cfg = cfg,
            url = resolveEndpointUrl(cfg.baseUrl, AiApiDialect.ANTHROPIC),
            headers = mapOf(
                "x-api-key" to cfg.apiKey,
                "anthropic-version" to "2023-06-01",
            ),
            bodyJson = body.toString(),
        )
        val content = runCatching {
            root.jsonObject["content"]!!.jsonArray
                .map { it.jsonObject }
                .filter { it["type"]?.jsonPrimitive?.content == "text" }
                .joinToString("") { it["text"]?.jsonPrimitive?.content.orEmpty() }
        }.getOrNull()
        if (content.isNullOrBlank()) throw AiInsightException("模型没有返回内容, 换个模型或重试一次。")
        return content
    }

    private suspend fun execute(
        cfg: ApiConfig,
        url: String,
        headers: Map<String, String>,
        bodyJson: String,
    ): JsonElement {
        val request = runCatching {
            val builder = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            headers.forEach { (k, v) -> builder.header(k, v) }
            builder.build()
        }.getOrElse { error ->
            throw AiInsightException("API 地址或 Key 格式无效，请检查后重试。", error)
        }

        val response = try {
            client.newCall(request).awaitResponse()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AiInsightException("连不上 ${cfg.baseUrl}，检查网络或 API 地址。", e)
        }

        response.use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw AiInsightException("API 返回错误: ${describeError(resp.code, text)}")
            }
            return runCatching { json.parseToJsonElement(text) }.getOrElse {
                throw AiInsightException("API 返回了无法解析的内容 (HTTP ${resp.code})。", it)
            }
        }
    }

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isCancelled) return
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isCancelled) {
                    response.close()
                    return
                }
                cont.resume(response) { _, res, _ ->
                    res.close()
                }
            }
        })
    }

    /** Extracts a readable error message from common provider error JSON shapes. */
    private fun describeError(code: Int, body: String): String {
        val message = runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val error = root["error"]
            when {
                error is JsonObject -> error["message"]?.jsonPrimitive?.content
                error != null -> error.jsonPrimitive.content
                else -> root["message"]?.jsonPrimitive?.content
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return message?.take(200) ?: "HTTP $code"
    }

    companion object {
        private const val ANALYZE_MAX_TOKENS = 8192
        private val TRAILING_V1_PATTERN = Regex("/v1$", RegexOption.IGNORE_CASE)

        /**
         * Validates and normalizes a provider base URL, strictly enforcing HTTPS (`https://`).
         * Cleartext `http://` and non-HTTPS schemes are rejected with a clear [AiInsightException].
         */
        internal fun normalizeBaseUrl(raw: String): String {
            var url = raw.trim().trimEnd('/')
            if (url.isEmpty()) {
                throw AiInsightException("请先在设置页填写 API 地址。")
            }
            val lower = url.lowercase(Locale.US)
            if (lower.startsWith("http://")) {
                throw AiInsightException("API 地址必须使用 HTTPS (https://)，不支持明文 HTTP。")
            }
            if (url.contains("://") && !lower.startsWith("https://")) {
                throw AiInsightException("API 地址必须使用 HTTPS (https://)。")
            }
            if (!lower.startsWith("https://")) {
                url = "https://$url"
            }
            val parsed = url.toHttpUrlOrNull()
            if (parsed == null || !parsed.isHttps || parsed.host.isBlank()) {
                throw AiInsightException("API 地址格式无效，请填写有效的 HTTPS 地址。")
            }
            return url.trimEnd('/')
        }

        /** Returns true iff [raw] is a valid HTTPS base URL accepted by [normalizeBaseUrl]. */
        fun isValidHttpsBaseUrl(raw: String): Boolean =
            runCatching { normalizeBaseUrl(raw) }.isSuccess

        /**
         * Resolves the concrete completion endpoint URL for [dialect].
         * Strips a trailing `/v1` before appending `/v1/messages` for Anthropic to avoid `/v1/v1/messages`.
         */
        internal fun resolveEndpointUrl(baseUrl: String, dialect: AiApiDialect): String {
            val normalized = normalizeBaseUrl(baseUrl)
            return when (dialect) {
                AiApiDialect.OPENAI -> "$normalized/chat/completions"
                AiApiDialect.ANTHROPIC -> {
                    val root = normalized.replace(TRAILING_V1_PATTERN, "").trimEnd('/')
                    "$root/v1/messages"
                }
            }
        }

        /** Extracts the top-level JSON object from model output, tolerating markdown code fences. */
        internal fun extractJsonObject(text: String): String {
            val cleaned = text.trim()
                .replace(Regex("^```[a-zA-Z]*\\s*"), "")
                .replace(Regex("\\s*```$"), "")
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start == -1 || end <= start) {
                throw AiInsightException("模型输出里没有 JSON 对象。")
            }
            return cleaned.substring(start, end + 1)
        }
    }
}
