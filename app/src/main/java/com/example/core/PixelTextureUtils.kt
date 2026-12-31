package com.example.core

import android.graphics.Bitmap
import com.example.data.AddonProject
import com.example.data.CustomBlock
import com.example.data.PixelTexture
import com.example.data.StudioAsset
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

const val TEXTURE_SIZE = 16
const val TEXTURE_PIXEL_COUNT = TEXTURE_SIZE * TEXTURE_SIZE

data class PresetTexture(
    val id: String,
    val name: String,
    val textureKey: String,
    val pixels: IntArray
) {
    override fun equals(other: Any?): Boolean = other is PresetTexture && other.id == id
    override fun hashCode(): Int = id.hashCode()
}

object PixelTextureUtils {

    fun parseHexColor(hex: String, fallback: Int = 0xFF2CE574.toInt()): Int {
        val clean = hex.trim().removePrefix("#")
        return try {
            when (clean.length) {
                6 -> (0xFF000000L or clean.toLong(16)).toInt()
                8 -> clean.toLong(16).toInt()
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    fun toHexRgb(argb: Int): String {
        return String.format("#%06X", argb and 0xFFFFFF)
    }

    fun encodePixels(pixels: IntArray): String {
        val sb = StringBuilder(TEXTURE_PIXEL_COUNT * 8)
        for (i in 0 until TEXTURE_PIXEL_COUNT) {
            val color = if (i < pixels.size) pixels[i] else 0xFF24342B.toInt()
            sb.append(String.format("%08X", color))
        }
        return sb.toString()
    }

    fun decodePixels(data: String): IntArray {
        val result = IntArray(TEXTURE_PIXEL_COUNT) { 0xFF2A3B31.toInt() }
        if (data.length >= TEXTURE_PIXEL_COUNT * 8) {
            for (i in 0 until TEXTURE_PIXEL_COUNT) {
                val start = i * 8
                val slice = data.substring(start, start + 8)
                result[i] = try {
                    slice.toLong(16).toInt()
                } catch (_: Exception) {
                    0xFF2A3B31.toInt()
                }
            }
        } else if (data.length >= TEXTURE_PIXEL_COUNT * 6) {
            for (i in 0 until TEXTURE_PIXEL_COUNT) {
                val start = i * 6
                val slice = data.substring(start, start + 6)
                result[i] = try {
                    (0xFF000000L or slice.toLong(16)).toInt()
                } catch (_: Exception) {
                    0xFF2A3B31.toInt()
                }
            }
        }
        return result
    }

    fun shadeColor(argb: Int, factor: Float): Int {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun generateProceduralTexture(
        baseHex: String,
        accentHex: String,
        pattern: String = "ore"
    ): IntArray {
        val base = parseHexColor(baseHex, 0xFF475569.toInt())
        val accent = parseHexColor(accentHex, 0xFF2CE574.toInt())
        val dark = shadeColor(base, 0.76f)
        val light = shadeColor(base, 1.18f)
        val accentBright = shadeColor(accent, 1.25f)
        val out = IntArray(TEXTURE_PIXEL_COUNT)

        for (y in 0 until TEXTURE_SIZE) {
            for (x in 0 until TEXTURE_SIZE) {
                val hash = ((x * 73 + y * 137 + x * y * 19) xor (x * 29)) and 0xFF
                val idx = y * TEXTURE_SIZE + x
                val isBorder = x == 0 || y == 0 || x == 15 || y == 15
                out[idx] = when (pattern.lowercase()) {
                    "brick" -> {
                        val rowShift = if ((y / 4) % 2 == 0) 0 else 4
                        val isMortar = y % 4 == 0 || (x + rowShift) % 8 == 0
                        if (isMortar) dark
                        else if ((y % 4 == 1) || ((x + rowShift) % 8 == 1)) light
                        else if (hash > 220) accent
                        else if (hash < 40) dark else base
                    }
                    "pillar" -> {
                        when {
                            y == 0 || y == 15 -> dark
                            y == 1 || y == 14 -> accent
                            x % 4 == 0 -> dark
                            x % 4 == 1 -> light
                            hash > 210 -> accentBright
                            else -> base
                        }
                    }
                    "glow", "core" -> {
                        val dx = abs(x - 7.5f)
                        val dy = abs(y - 7.5f)
                        val dist = maxOf(dx, dy)
                        when {
                            isBorder -> dark
                            dist > 5.8f -> base
                            dist > 4.2f -> shadeColor(base, 1.1f)
                            dist > 2.4f -> accent
                            else -> accentBright
                        }
                    }
                    "planks" -> {
                        when {
                            y % 4 == 0 -> dark
                            y % 4 == 1 -> light
                            hash < 28 -> accent
                            hash > 210 -> shadeColor(base, 0.9f)
                            else -> base
                        }
                    }
                    else -> { // ore / crystalline stone
                        val crystalCluster =
                            ((x in 3..5 && y in 3..5) && hash > 100) ||
                                ((x in 9..12 && y in 4..6) && hash > 110) ||
                                ((x in 4..7 && y in 9..12) && hash > 105) ||
                                ((x in 10..12 && y in 10..12) && hash > 120)
                        when {
                            crystalCluster && hash > 195 -> accentBright
                            crystalCluster -> accent
                            isBorder && hash < 110 -> dark
                            hash < 45 -> dark
                            hash > 215 -> light
                            else -> base
                        }
                    }
                }
            }
        }
        return out
    }

    val BuiltInPresets: List<PresetTexture> by lazy {
        listOf(
            PresetTexture(
                id = "preset_emerald_ore",
                name = "Quặng Ngọc Lục Bảo",
                textureKey = "emerald_ore",
                pixels = generateProceduralTexture("#37443D", "#2CE574", "ore")
            ),
            PresetTexture(
                id = "preset_obsidian_core",
                name = "Lõi Hắc Diện Thạch",
                textureKey = "obsidian_core",
                pixels = generateProceduralTexture("#241F32", "#A78BFA", "core")
            ),
            PresetTexture(
                id = "preset_amethyst_brick",
                name = "Gạch Thạch Anh Tím",
                textureKey = "amethyst_brick",
                pixels = generateProceduralTexture("#4E3B6E", "#D8B4FE", "brick")
            ),
            PresetTexture(
                id = "preset_copper_tech",
                name = "Đồng Năng Lượng",
                textureKey = "copper_tech",
                pixels = generateProceduralTexture("#8B4D32", "#38BDF8", "pillar")
            ),
            PresetTexture(
                id = "preset_sun_lantern",
                name = "Đèn Hổ Phách",
                textureKey = "sun_lantern",
                pixels = generateProceduralTexture("#5C3D12", "#FBBF24", "glow")
            ),
            PresetTexture(
                id = "preset_moss_stone",
                name = "Đá Rêu Cổ Đại",
                textureKey = "moss_stone",
                pixels = generateProceduralTexture("#525B56", "#4ADE80", "brick")
            ),
            PresetTexture(
                id = "preset_void_planks",
                name = "Ván Gỗ Hư Không",
                textureKey = "void_planks",
                pixels = generateProceduralTexture("#3F3047", "#7DD3FC", "planks")
            ),
            PresetTexture(
                id = "preset_ice_crystal",
                name = "Pha Lê Băng Vĩnh Cửu",
                textureKey = "ice_crystal",
                pixels = generateProceduralTexture("#234E68", "#7DD3FC", "ore")
            ),
        )
    }

    fun resolveTexturePixels(
        textureId: String,
        projectTextures: List<PixelTexture>
    ): IntArray {
        val custom = projectTextures.firstOrNull { it.id == textureId || it.textureKey == textureId }
        if (custom != null && custom.pixelsData.isNotBlank()) {
            return decodePixels(custom.pixelsData)
        }
        val preset = BuiltInPresets.firstOrNull { it.id == textureId || it.textureKey == textureId }
        if (preset != null) {
            return preset.pixels
        }
        return BuiltInPresets.first().pixels
    }

    fun resolveTextureKey(
        textureId: String,
        projectTextures: List<PixelTexture>
    ): String {
        val custom = projectTextures.firstOrNull { it.id == textureId || it.textureKey == textureId }
        if (custom != null) return custom.textureKey
        val preset = BuiltInPresets.firstOrNull { it.id == textureId || it.textureKey == textureId }
        if (preset != null) return preset.textureKey
        return "emerald_ore"
    }

    fun resolveTextureName(
        textureId: String,
        projectTextures: List<PixelTexture>
    ): String {
        val custom = projectTextures.firstOrNull { it.id == textureId || it.textureKey == textureId }
        if (custom != null) return custom.name
        val preset = BuiltInPresets.firstOrNull { it.id == textureId || it.textureKey == textureId }
        if (preset != null) return preset.name
        return "Chưa liên kết"
    }

    fun pixelsToPngBytes(pixels: IntArray): ByteArray {
        val bitmap = Bitmap.createBitmap(TEXTURE_SIZE, TEXTURE_SIZE, Bitmap.Config.ARGB_8888)
        val safe = if (pixels.size >= TEXTURE_PIXEL_COUNT) pixels else decodePixels(encodePixels(pixels))
        bitmap.setPixels(safe, 0, TEXTURE_SIZE, 0, 0, TEXTURE_SIZE, TEXTURE_SIZE)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    fun buildMcAddonZipBytes(
        project: AddonProject,
        blocks: List<CustomBlock>,
        textures: List<PixelTexture>,
        assets: List<StudioAsset>
    ): ByteArray {
        val safeName = project.namespace.ifBlank { "studio_pack" }
        val bpDir = "${safeName}_BP"
        val rpDir = "${safeName}_RP"

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun addText(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            fun addBytes(path: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }

            val scriptEntry = BedrockJsonGenerator.resolvePrimaryScriptEntry(assets)

            // Behavior Pack manifest & blocks (Achievement-Friendly)
            addText(
                "$bpDir/manifest.json",
                BedrockJsonGenerator.generateManifestJson(project, isResourcePack = false, scriptEntry = scriptEntry)
            )
            addText(
                "$bpDir/HUONG_DAN_THANH_TUU.txt",
                BedrockJsonGenerator.generateAchievementNotes(project)
            )
            blocks.forEach { block ->
                val shortId = block.identifier.substringAfter(":", "block")
                addText(
                    "$bpDir/blocks/$shortId.json",
                    BedrockJsonGenerator.generateBlockJson(block, textures)
                )
            }

            // Other BP assets
            assets.forEach { asset ->
                val fileKey = asset.identifier.substringAfter(":", asset.name.lowercase().replace(" ", "_"))
                val safeKey = fileKey.replace(Regex("[^a-z0-9_.]"), "_")
                when (asset.assetType) {
                    "item" -> addText("$bpDir/items/$safeKey.json", asset.codeContent)
                    "mob" -> addText("$bpDir/entities/$safeKey.json", asset.codeContent)
                    "recipe" -> addText("$bpDir/recipes/$safeKey.json", asset.codeContent)
                    "script" -> addText("$bpDir/scripts/$safeKey.js", asset.codeContent)
                    "world" -> addText("$bpDir/features/$safeKey.json", asset.codeContent)
                    else -> addText("$bpDir/custom/$safeKey.json", asset.codeContent)
                }
            }

            // Resource Pack manifest, catalogs, lang, and real 16x16 PNG textures
            addText("$rpDir/manifest.json", BedrockJsonGenerator.generateManifestJson(project, isResourcePack = true))
            addText("$rpDir/blocks.json", BedrockJsonGenerator.generateBlocksCatalogJson(blocks, textures))
            addText("$rpDir/textures/terrain_texture.json", BedrockJsonGenerator.generateTerrainTextureJson(project, blocks, textures))
            addText("$rpDir/texts/vi_VN.lang", BedrockJsonGenerator.generateLangFile(project, blocks, assets))
            addText("$rpDir/texts/en_US.lang", BedrockJsonGenerator.generateLangFile(project, blocks, assets))

            val usedPresetIds = blocks.flatMap {
                listOf(it.textureAllId, it.textureTopId, it.textureBottomId, it.textureSideId)
            }.toSet()

            textures.forEach { tex ->
                addBytes(
                    "$rpDir/textures/blocks/${tex.textureKey}.png",
                    pixelsToPngBytes(decodePixels(tex.pixelsData))
                )
            }

            BuiltInPresets.filter { it.id in usedPresetIds || it.textureKey in usedPresetIds }.forEach { preset ->
                addBytes(
                    "$rpDir/textures/blocks/${preset.textureKey}.png",
                    pixelsToPngBytes(preset.pixels)
                )
            }
        }
        return out.toByteArray()
    }

    fun buildMcPackZipBytes(
        project: AddonProject,
        blocks: List<CustomBlock>,
        textures: List<PixelTexture>,
        assets: List<StudioAsset>,
        isResourcePack: Boolean
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun addText(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            fun addBytes(path: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }

            val scriptEntry = if (isResourcePack) null else BedrockJsonGenerator.resolvePrimaryScriptEntry(assets)
            addText(
                "manifest.json",
                BedrockJsonGenerator.generateManifestJson(project, isResourcePack, scriptEntry = scriptEntry)
            )
            addText("HUONG_DAN_THANH_TUU.txt", BedrockJsonGenerator.generateAchievementNotes(project))
            if (isResourcePack) {
                addText("blocks.json", BedrockJsonGenerator.generateBlocksCatalogJson(blocks, textures))
                addText("textures/terrain_texture.json", BedrockJsonGenerator.generateTerrainTextureJson(project, blocks, textures))
                addText("texts/vi_VN.lang", BedrockJsonGenerator.generateLangFile(project, blocks, assets))
                addText("texts/en_US.lang", BedrockJsonGenerator.generateLangFile(project, blocks, assets))
                val usedPresetIds = blocks.flatMap {
                    listOf(it.textureAllId, it.textureTopId, it.textureBottomId, it.textureSideId)
                }.toSet()
                textures.forEach { tex ->
                    addBytes("textures/blocks/${tex.textureKey}.png", pixelsToPngBytes(decodePixels(tex.pixelsData)))
                }
                BuiltInPresets.filter { it.id in usedPresetIds || it.textureKey in usedPresetIds }.forEach { preset ->
                    addBytes("textures/blocks/${preset.textureKey}.png", pixelsToPngBytes(preset.pixels))
                }
            } else {
                blocks.forEach { block ->
                    val shortId = block.identifier.substringAfter(":", "block")
                    addText("blocks/$shortId.json", BedrockJsonGenerator.generateBlockJson(block, textures))
                }
                assets.forEach { asset ->
                    val fileKey = asset.identifier.substringAfter(":", asset.name.lowercase().replace(" ", "_"))
                    val safeKey = fileKey.replace(Regex("[^a-z0-9_.]"), "_")
                    when (asset.assetType) {
                        "item" -> addText("items/$safeKey.json", asset.codeContent)
                        "mob" -> addText("entities/$safeKey.json", asset.codeContent)
                        "recipe" -> addText("recipes/$safeKey.json", asset.codeContent)
                        "script" -> addText("scripts/$safeKey.js", asset.codeContent)
                        "world" -> addText("features/$safeKey.json", asset.codeContent)
                        else -> addText("custom/$safeKey.json", asset.codeContent)
                    }
                }
            }
        }
        return out.toByteArray()
    }

    fun listPackEntries(
        project: AddonProject,
        blocks: List<CustomBlock>,
        textures: List<PixelTexture>,
        assets: List<StudioAsset>
    ): List<String> {
        val ns = project.namespace.ifBlank { "studio_pack" }
        val entries = mutableListOf(
            "${ns}_BP/manifest.json (product_type: addon)",
            "${ns}_BP/HUONG_DAN_THANH_TUU.txt",
            "${ns}_RP/manifest.json (product_type: addon)",
            "${ns}_RP/blocks.json",
            "${ns}_RP/textures/terrain_texture.json",
            "${ns}_RP/texts/vi_VN.lang"
        )
        blocks.forEach { b ->
            entries += "${ns}_BP/blocks/${b.identifier.substringAfter(":", "block")}.json"
        }
        textures.forEach { t ->
            entries += "${ns}_RP/textures/blocks/${t.textureKey}.png (16×16)"
        }
        assets.forEach { a ->
            val key = a.identifier.substringAfter(":", "asset").replace(Regex("[^a-z0-9_.]"), "_")
            val folder = when (a.assetType) {
                "item" -> "items"
                "mob" -> "entities"
                "recipe" -> "recipes"
                "script" -> "scripts"
                "world" -> "features"
                else -> "custom"
            }
            val ext = if (a.assetType == "script") "js" else "json"
            entries += "${ns}_BP/$folder/$key.$ext"
        }
        return entries
    }
}
