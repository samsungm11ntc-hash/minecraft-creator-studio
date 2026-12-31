package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiCreatorRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiCreatorRepository {

    private val blockSchema = Schema.obj(
        properties = mapOf(
            "displayName" to Schema.string(description = "Tên khối tiếng Việt ngắn gọn, tự nhiên."),
            "blockKey" to Schema.string(description = "Tên định danh chỉ gồm chữ thường a-z, số 0-9 và gạch dưới."),
            "category" to Schema.enumeration(listOf("construction", "nature", "equipment", "items")),
            "geometryType" to Schema.enumeration(listOf("full_block", "slab", "pillar", "glow_cube")),
            "soundType" to Schema.enumeration(listOf("stone", "wood", "metal", "glass", "amethyst", "netherite", "sand", "grass")),
            "destroyTime" to Schema.double(description = "Thời gian đào bằng giây (0.2 đến 50.0)."),
            "explosionResistance" to Schema.double(description = "Độ kháng nổ (1.0 đến 1200.0)."),
            "lightEmission" to Schema.integer(description = "Mức phát sáng 0 đến 15."),
            "lightDampening" to Schema.integer(description = "Mức chặn sáng 0 đến 15."),
            "friction" to Schema.double(description = "Hệ số ma sát 0.1 đến 0.9."),
            "flammable" to Schema.boolean(description = "Khối có thể cháy không."),
            "mapColor" to Schema.string(description = "Mã màu hex dạng #RRGGBB."),
            "textureBaseColor" to Schema.string(description = "Màu nền texture 16x16 dạng #RRGGBB."),
            "textureAccentColor" to Schema.string(description = "Màu điểm nhấn texture 16x16 dạng #RRGGBB."),
            "texturePattern" to Schema.enumeration(listOf("ore", "brick", "pillar", "glow", "planks")),
            "explanation" to Schema.string(description = "Giải thích ngắn bằng tiếng Việt về thiết kế khối.")
        )
    )

    private fun blockModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = blockSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "Bạn là chuyên gia thiết kế addon Minecraft Bedrock 1.26.x thích ứng thành tựu (Achievement-Friendly). " +
                        "Không dùng tính năng thử nghiệm (Experiments / Holiday Creator Features / Beta APIs). " +
                        "Luôn trả về thông số cân bằng, hợp lý và sử dụng tiếng Việt tự nhiên."
                )
            }
        )

    private fun textModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "Bạn là trợ lý lập trình Minecraft Bedrock 1.26.x Script API (@minecraft/server bản ổn định 1.18.0) " +
                        "và JSON addons TƯƠNG THÍCH THÀNH TỰU (Achievement-Friendly). " +
                        "Quy tắc bắt buộc: dùng format_version '1.26.0', thêm metadata.product_type='addon' khi viết manifest.json, " +
                        "TUYỆT ĐỐI KHÔNG dùng API '-beta', lệnh gian lận (/give, /gamemode, /op) hoặc component cũ (on_interact, unit_cube, creative_category, block_light_emission, destroy_time). " +
                        "Trả lời bằng tiếng Việt rõ ràng, súc tích, mã nguồn chính xác."
                )
            }
        )

    private val primaryBlockModel by lazy {
        blockModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackBlockModel by lazy {
        blockModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryTextModel by lazy {
        textModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        textModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateBlockDraft(prompt: String, namespace: String): Result<GeneratedBlockDraft> {
        return try {
            val fullPrompt = "Hãy thiết kế một khối (block) mới cho Minecraft Bedrock 1.26.x " +
                "thuộc namespace '$namespace' theo mô tả: $prompt"
            val jsonText = runWithFallback(primaryBlockModel, fallbackBlockModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI không trả về dữ liệu JSON."))
            }
            val obj = JSONObject(jsonText)
            val draft = GeneratedBlockDraft(
                displayName = obj.optString("displayName", "Khối AI Mới").take(60),
                blockKey = StudioRepository.sanitizeKey(obj.optString("blockKey", "ai_block")),
                category = BlockCategory.fromKey(obj.optString("category", "construction")).key,
                geometryType = BlockGeometry.fromKey(obj.optString("geometryType", "full_block")).key,
                soundType = BlockSound.fromKey(obj.optString("soundType", "stone")).key,
                destroyTime = obj.optDouble("destroyTime", 2.5).coerceIn(0.1, 100.0),
                explosionResistance = obj.optDouble("explosionResistance", 12.0).coerceIn(0.0, 2000.0),
                lightEmission = obj.optInt("lightEmission", 0).coerceIn(0, 15),
                lightDampening = obj.optInt("lightDampening", 15).coerceIn(0, 15),
                friction = obj.optDouble("friction", 0.4).coerceIn(0.0, 1.0),
                flammable = obj.optBoolean("flammable", false),
                mapColor = obj.optString("mapColor", "#2CE574").takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: "#2CE574",
                textureBaseColor = obj.optString("textureBaseColor", "#37443D").takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: "#37443D",
                textureAccentColor = obj.optString("textureAccentColor", "#2CE574").takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: "#2CE574",
                texturePattern = obj.optString("texturePattern", "ore"),
                explanation = obj.optString("explanation", "Đã tối ưu cho Bedrock 1.26.x.")
            )
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Block generation timed out", e)
            Result.failure(Exception("Yêu cầu AI quá thời gian chờ. Vui lòng thử lại."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate block draft", e)
            Result.failure(e)
        }
    }

    suspend fun generateAddonContentStream(
        prompt: String,
        modeLabel: String,
        onChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val fullPrompt = "Tạo nội dung [$modeLabel] chuẩn THÍCH ỨNG THÀNH TỰU (không Experiments, không -beta, không lệnh cheat) cho Minecraft Bedrock 1.26.x theo yêu cầu sau:\n$prompt"
            val result = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onChunk(sb.toString())
                    }
                }
                sb.toString()
            }
            if (result.isBlank()) {
                Result.failure(IllegalStateException("AI không trả về nội dung."))
            } else {
                Result.success(result)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Content stream timed out", e)
            Result.failure(Exception("Yêu cầu AI quá thời gian chờ. Vui lòng thử lại."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate content", e)
            Result.failure(e)
        }
    }

    private val itemSchema = Schema.obj(
        properties = mapOf(
            "displayName" to Schema.string(description = "Tên vật phẩm tiếng Việt."),
            "itemKey" to Schema.string(description = "Mã vật phẩm chỉ gồm chữ thường a-z, số 0-9 và gạch dưới."),
            "maxStackSize" to Schema.integer(description = "Số lượng xếp chồng tối đa (1 đến 64)."),
            "handEquipped" to Schema.boolean(description = "Hiển thị dạng công cụ/vũ khí trên tay."),
            "damage" to Schema.integer(description = "Sát thương cơ bản (0 đến 25)."),
            "foodNutrition" to Schema.integer(description = "Điểm hồi đói nếu là thức ăn (0 đến 20)."),
            "explanation" to Schema.string(description = "Giải thích ngắn bằng tiếng Việt.")
        )
    )

    private fun itemModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = itemSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "Bạn là chuyên gia thiết kế vật phẩm (item) cho Minecraft Bedrock 1.26.x thích ứng thành tựu (Achievement-Friendly). " +
                        "Chỉ dùng component ổn định, không dùng Experiments hay component cũ bị loại bỏ. Trả lời bằng tiếng Việt."
                )
            }
        )

    private val primaryItemModel by lazy { itemModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackItemModel by lazy { itemModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    suspend fun generateItemDraft(prompt: String, namespace: String): Result<GeneratedItemDraft> {
        return try {
            val fullPrompt = "Thiết kế vật phẩm mới cho Minecraft Bedrock 1.26.x (namespace '$namespace'): $prompt"
            val jsonText = runWithFallback(primaryItemModel, fallbackItemModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }
            if (jsonText.isBlank()) return Result.failure(IllegalStateException("AI không trả về dữ liệu item."))
            val obj = JSONObject(jsonText)
            val displayName = obj.optString("displayName", "Vật phẩm AI").take(60)
            val itemKey = StudioRepository.sanitizeKey(obj.optString("itemKey", "ai_item"))
            val stackSize = obj.optInt("maxStackSize", 64).coerceIn(1, 64)
            val handEquipped = obj.optBoolean("handEquipped", false)
            val damage = obj.optInt("damage", 0).coerceIn(0, 25)
            val foodNutrition = obj.optInt("foodNutrition", 0).coerceIn(0, 20)
            val explanation = obj.optString("explanation", "Đã thiết kế chuẩn Bedrock 1.26.x.")

            val itemJson = JSONObject().apply {
                put("format_version", "1.26.0")
                put("minecraft:item", JSONObject().apply {
                    put("description", JSONObject().apply { put("identifier", "$namespace:$itemKey") })
                    put("components", JSONObject().apply {
                        put("minecraft:max_stack_size", stackSize)
                        put("minecraft:icon", itemKey)
                        put("minecraft:display_name", JSONObject().apply { put("value", displayName) })
                        if (handEquipped) put("minecraft:hand_equipped", true)
                        if (damage > 0) put("minecraft:damage", JSONObject().apply { put("value", damage) })
                        if (foodNutrition > 0) put("minecraft:food", JSONObject().apply { put("nutrition", foodNutrition) })
                    })
                })
            }.toString(2)

            Result.success(
                GeneratedItemDraft(
                    displayName = displayName,
                    itemKey = itemKey,
                    maxStackSize = stackSize,
                    handEquipped = handEquipped,
                    damage = damage,
                    foodNutrition = foodNutrition,
                    explanation = explanation,
                    jsonContent = itemJson
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Item generation timed out", e)
            Result.failure(Exception("Yêu cầu AI quá thời gian chờ. Vui lòng thử lại."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate item draft", e)
            Result.failure(e)
        }
    }

    suspend fun fixErrorStream(
        errorOrCode: String,
        onChunk: (String) -> Unit
    ): Result<String> {
        return generateAddonContentStream(
            prompt = "Hãy phân tích nguyên nhân lỗi Minecraft Bedrock 1.26.x dưới đây, giải thích ngắn gọn bằng tiếng Việt và đưa ra phiên bản JSON/JavaScript đã sửa hoàn chỉnh, đảm bảo thích ứng thành tựu (không Experiments, không API -beta, không lệnh gian lận):\n\n$errorOrCode",
            modeLabel = "AI Sửa Lỗi",
            onChunk = onChunk
        )
    }
}
