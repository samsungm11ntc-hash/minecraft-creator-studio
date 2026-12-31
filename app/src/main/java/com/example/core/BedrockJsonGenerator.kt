package com.example.core

import com.example.data.AddonProject
import com.example.data.CustomBlock
import com.example.data.LintIssue
import com.example.data.LintSeverity
import com.example.data.PackStructureCheck
import com.example.data.PixelTexture
import com.example.data.ProjectVersion
import com.example.data.StudioAsset
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object BedrockJsonGenerator {

    const val TARGET_FORMAT_VERSION = "1.26.0"
    const val STABLE_SCRIPT_API_VERSION = "1.18.0"

    private val DEPRECATED_EXPERIMENTAL_KEYS = listOf(
        "minecraft:on_interact",
        "minecraft:on_step_on",
        "minecraft:on_step_off",
        "minecraft:on_player_placing",
        "minecraft:on_placed",
        "minecraft:on_fall_on",
        "minecraft:unit_cube",
        "minecraft:creative_category",
        "minecraft:block_light_emission",
        "minecraft:block_light_absorption",
        "minecraft:destroy_time",
        "minecraft:explosion_resistance",
        "\"experimental\""
    )

    private val BETA_OR_CHEAT_SCRIPT_PATTERNS = listOf(
        "-beta",
        "watchdogTerminate",
        "runCommand(\"/give",
        "runCommand(\"give ",
        "runCommand(\"/gamemode",
        "runCommand(\"gamemode ",
        "runCommand(\"/op ",
        "runCommand(\"op ",
        "runCommandAsync(\"/give",
        "runCommandAsync(\"give ",
        "runCommandAsync(\"/gamemode",
        "runCommandAsync(\"gamemode "
    )

    private fun deterministicUuid(seed: String): String =
        UUID.nameUUIDFromBytes(seed.toByteArray(Charsets.UTF_8)).toString()

    private fun parseVersionArray(version: String): JSONArray {
        val parts = version.split(".").mapNotNull { it.trim().toIntOrNull() }
        val major = parts.getOrElse(0) { 0 }
        val minor = parts.getOrElse(1) { 1 }
        val patch = parts.getOrElse(2) { 0 }
        return JSONArray().apply {
            put(major)
            put(minor)
            put(patch)
        }
    }

    fun generateBlockJson(block: CustomBlock, textures: List<PixelTexture>): String {
        if (block.customJsonOverride.isNotBlank()) {
            return block.customJsonOverride
        }

        val allKey = PixelTextureUtils.resolveTextureKey(block.textureAllId, textures)
        val topKey = PixelTextureUtils.resolveTextureKey(block.textureTopId, textures)
        val bottomKey = PixelTextureUtils.resolveTextureKey(block.textureBottomId, textures)
        val sideKey = PixelTextureUtils.resolveTextureKey(block.textureSideId, textures)

        val renderMethod = if (block.lightEmission >= 10L) "opaque" else "opaque"

        val materialInstances = JSONObject().apply {
            if (block.textureMode == "per_face") {
                put("up", JSONObject().apply {
                    put("texture", topKey)
                    put("render_method", renderMethod)
                })
                put("down", JSONObject().apply {
                    put("texture", bottomKey)
                    put("render_method", renderMethod)
                })
                put("*", JSONObject().apply {
                    put("texture", sideKey)
                    put("render_method", renderMethod)
                })
            } else {
                put("*", JSONObject().apply {
                    put("texture", allKey)
                    put("render_method", renderMethod)
                })
            }
        }

        val geometryValue = when (block.geometryType) {
            "slab" -> "geometry.slab_bottom"
            "pillar" -> "geometry.pillar_full"
            "glow_cube" -> "minecraft:geometry.full_block"
            else -> "minecraft:geometry.full_block"
        }

        val components = JSONObject().apply {
            put("minecraft:destructible_by_mining", JSONObject().apply {
                put("seconds_to_destroy", block.destroyTime)
            })
            put("minecraft:destructible_by_explosion", JSONObject().apply {
                put("explosion_resistance", block.explosionResistance)
            })
            put("minecraft:light_emission", block.lightEmission.toInt().coerceIn(0, 15))
            put("minecraft:light_dampening", block.lightDampening.toInt().coerceIn(0, 15))
            put("minecraft:friction", block.friction.coerceIn(0.0, 1.0))
            put("minecraft:map_color", block.mapColor)
            put("minecraft:geometry", geometryValue)
            put("minecraft:material_instances", materialInstances)
            put("minecraft:display_name", block.displayName)
            if (block.flammable) {
                put("minecraft:flammable", JSONObject().apply {
                    put("catch_chance_modifier", 5)
                    put("destroy_chance_modifier", 20)
                })
            }
        }

        val root = JSONObject().apply {
            put("format_version", TARGET_FORMAT_VERSION)
            put("minecraft:block", JSONObject().apply {
                put("description", JSONObject().apply {
                    put("identifier", block.identifier)
                    put("menu_category", JSONObject().apply {
                        put("category", block.category)
                    })
                })
                put("components", components)
            })
        }

        return root.toString(2)
    }

    fun generateTerrainTextureJson(
        project: AddonProject,
        blocks: List<CustomBlock>,
        textures: List<PixelTexture>
    ): String {
        val textureData = JSONObject()

        textures.forEach { tex ->
            textureData.put(tex.textureKey, JSONObject().apply {
                put("textures", "textures/blocks/${tex.textureKey}")
            })
        }

        val usedKeys = blocks.flatMap {
            listOf(
                PixelTextureUtils.resolveTextureKey(it.textureAllId, textures),
                PixelTextureUtils.resolveTextureKey(it.textureTopId, textures),
                PixelTextureUtils.resolveTextureKey(it.textureBottomId, textures),
                PixelTextureUtils.resolveTextureKey(it.textureSideId, textures)
            )
        }.toSet()

        usedKeys.forEach { key ->
            if (!textureData.has(key)) {
                textureData.put(key, JSONObject().apply {
                    put("textures", "textures/blocks/$key")
                })
            }
        }

        return JSONObject().apply {
            put("resource_pack_name", project.namespace.ifBlank { "studio_rp" })
            put("texture_name", "atlas.terrain")
            put("padding", 8)
            put("num_mip_levels", 4)
            put("texture_data", textureData)
        }.toString(2)
    }

    fun generateBlocksCatalogJson(
        blocks: List<CustomBlock>,
        textures: List<PixelTexture>
    ): String {
        val root = JSONObject().apply {
            put("format_version", JSONArray().apply {
                put(1); put(1); put(0)
            })
        }
        blocks.forEach { block ->
            val shortId = block.identifier
            val texObj = if (block.textureMode == "per_face") {
                JSONObject().apply {
                    put("up", PixelTextureUtils.resolveTextureKey(block.textureTopId, textures))
                    put("down", PixelTextureUtils.resolveTextureKey(block.textureBottomId, textures))
                    put("side", PixelTextureUtils.resolveTextureKey(block.textureSideId, textures))
                }
            } else {
                PixelTextureUtils.resolveTextureKey(block.textureAllId, textures)
            }
            root.put(shortId, JSONObject().apply {
                put("sound", block.soundType)
                put("textures", texObj)
            })
        }
        return root.toString(2)
    }

    fun resolvePrimaryScriptEntry(assets: List<StudioAsset>): String? {
        val firstScript = assets.firstOrNull { it.assetType == "script" } ?: return null
        val rawKey = firstScript.identifier.substringAfter(":", firstScript.name.lowercase().replace(" ", "_"))
        val safeKey = rawKey.replace(Regex("[^a-z0-9_.]"), "_").ifBlank { "main" }
        return "scripts/$safeKey.js"
    }

    fun generateManifestJson(
        project: AddonProject,
        isResourcePack: Boolean,
        scriptEntry: String? = null
    ): String {
        val packType = if (isResourcePack) "resources" else "data"
        val suffix = if (isResourcePack) "RP" else "BP"
        val seedPrefix = "${project.id}_${project.namespace}_$suffix"
        val headerUuid = deterministicUuid("${seedPrefix}_header")
        val moduleUuid = deterministicUuid("${seedPrefix}_module")
        val scriptModuleUuid = deterministicUuid("${seedPrefix}_script_module")
        val depUuid = deterministicUuid("${project.id}_${project.namespace}_${if (isResourcePack) "BP" else "RP"}_header")
        val hasScripts = !isResourcePack && !scriptEntry.isNullOrBlank()
        val authorLabel = project.authorName?.takeIf { it.isNotBlank() } ?: "Minecraft Creator Studio"

        val modulesArray = JSONArray().apply {
            put(JSONObject().apply {
                put("type", packType)
                put("uuid", moduleUuid)
                put("version", parseVersionArray(project.packVersion))
            })
            if (hasScripts) {
                put(JSONObject().apply {
                    put("description", "Stable Script API (Achievement-Friendly)")
                    put("type", "script")
                    put("language", "javascript")
                    put("uuid", scriptModuleUuid)
                    put("version", parseVersionArray(project.packVersion))
                    put("entry", scriptEntry)
                })
            }
        }

        val dependenciesArray = JSONArray().apply {
            put(JSONObject().apply {
                put("uuid", depUuid)
                put("version", parseVersionArray(project.packVersion))
            })
            if (hasScripts) {
                put(JSONObject().apply {
                    put("module_name", "@minecraft/server")
                    put("version", STABLE_SCRIPT_API_VERSION)
                })
            }
        }

        val root = JSONObject().apply {
            put("format_version", 2)
            put("header", JSONObject().apply {
                put("name", "${project.name} ($suffix)")
                put(
                    "description",
                    project.description.ifBlank { "Tạo bởi Minecraft Creator Studio • Tương thích thành tựu (Bedrock 1.26.x)" }
                )
                put("uuid", headerUuid)
                put("version", parseVersionArray(project.packVersion))
                put("min_engine_version", parseVersionArray(project.targetVersion))
            })
            put("modules", modulesArray)
            put("dependencies", dependenciesArray)
            put("metadata", JSONObject().apply {
                put("product_type", "addon")
                put("authors", JSONArray().apply { put(authorLabel) })
            })
        }
        return root.toString(2)
    }

    fun generateAchievementNotes(project: AddonProject): String = """
        === HUONG DAN THICH UNG THANH TUU (ACHIEVEMENT-FRIENDLY) ===
        Du an: ${project.name} (${project.namespace}) v${project.packVersion}
        Muc tieu: Minecraft Bedrock ${project.targetVersion}

        1. Cau hinh da duoc chuan hoa trong goi nay:
           - manifest.json da khai bao metadata.product_type = "addon" va authors.
           - UUID duy nhat cho Header, Data Module, Resource Module va Script Module.
           - Khong bat cu co thu nghiem (Experiments) nao nhu Holiday Creator Features hay Beta APIs.
           - Script API dung @minecraft/server phien ban on dinh ($STABLE_SCRIPT_API_VERSION), khong dung "-beta".
           - Khong su dung component cu bi loai bo (minecraft:on_interact, unit_cube, creative_category...).

        2. Thiet lap bat buoc trong the gioi Minecraft Bedrock:
           - Che do choi: Sinh ton (Survival) - khong tung mo o che do Sang tao (Creative).
           - Cho phep gian lan (Allow Cheats): TAT (OFF).
           - Cac cong tac thu nghiem (Experiments): TAT TOAN BO.

        3. Luu y quan trong (Chinh sach Minecraft Bedrock 1.21.50+/1.26.x):
           - Goi do Studio xuat ra dat day du tieu chuan cau truc thich ung thanh tuu.
           - Tuy nhien, tren mot so phien ban Bedrock moi, Minecraft co the van khoa thanh tuu
             doi voi cac goi Behavior Pack nhap cuc bo (khong qua Marketplace chinh thuc).
    """.trimIndent()

    fun generateLangFile(
        project: AddonProject,
        blocks: List<CustomBlock>,
        assets: List<StudioAsset>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("pack.name=${project.name}")
        sb.appendLine("pack.description=${project.description.ifBlank { "Addon Bedrock 1.26.x" }}")
        sb.appendLine()
        blocks.forEach { block ->
            sb.appendLine("tile.${block.identifier}.name=${block.displayName}")
        }
        assets.filter { it.assetType == "item" }.forEach { item ->
            sb.appendLine("item.${item.identifier}.name=${item.name}")
        }
        assets.filter { it.assetType == "mob" }.forEach { mob ->
            sb.appendLine("entity.${mob.identifier}.name=${mob.name}")
        }
        return sb.toString()
    }

    fun runErrorChecker(
        project: AddonProject?,
        blocks: List<CustomBlock>,
        textures: List<PixelTexture>,
        assets: List<StudioAsset>
    ): List<LintIssue> {
        val issues = mutableListOf<LintIssue>()
        if (project == null) {
            issues += LintIssue(
                id = "no_project",
                severity = LintSeverity.WARNING,
                title = "Chưa có dự án đang mở",
                detail = "Hãy tạo hoặc chọn một dự án addon ở Trang chủ trước khi kiểm tra lỗi."
            )
            return issues
        }

        val idCounts = blocks.groupingBy { it.identifier }.eachCount()
        val idRegex = Regex("^[a-z0-9_]+:[a-z0-9_]+$")

        blocks.forEach { block ->
            if (!idRegex.matches(block.identifier)) {
                issues += LintIssue(
                    id = "bad_id_${block.id}",
                    severity = LintSeverity.ERROR,
                    title = "Định danh khối không hợp lệ: ${block.displayName}",
                    detail = "'${block.identifier}' phải đúng định dạng namespace:ten_khoi (chữ thường, số, gạch dưới).",
                    targetBlockId = block.id
                )
            }
            if ((idCounts[block.identifier] ?: 0) > 1) {
                issues += LintIssue(
                    id = "dup_id_${block.id}",
                    severity = LintSeverity.ERROR,
                    title = "Trùng định danh khối",
                    detail = "Định danh '${block.identifier}' đang bị trùng ở nhiều khối trong dự án.",
                    targetBlockId = block.id
                )
            }
            if (block.displayName.isBlank()) {
                issues += LintIssue(
                    id = "empty_name_${block.id}",
                    severity = LintSeverity.WARNING,
                    title = "Khối thiếu tên hiển thị",
                    detail = "Khối '${block.identifier}' chưa có tên tiếng Việt để đưa vào file lang.",
                    targetBlockId = block.id
                )
            }
            if (!block.identifier.startsWith("${project.namespace}:")) {
                issues += LintIssue(
                    id = "ns_mismatch_${block.id}",
                    severity = LintSeverity.INFO,
                    title = "Namespace khác dự án",
                    detail = "'${block.identifier}' không dùng namespace '${project.namespace}' của dự án hiện tại.",
                    targetBlockId = block.id
                )
            }
            val linkedIds = if (block.textureMode == "per_face") {
                listOf(block.textureTopId, block.textureBottomId, block.textureSideId)
            } else {
                listOf(block.textureAllId)
            }
            val hasMissingTex = linkedIds.any { texId ->
                texId.isBlank() || (
                    textures.none { it.id == texId || it.textureKey == texId } &&
                        PixelTextureUtils.BuiltInPresets.none { it.id == texId || it.textureKey == texId }
                    )
            }
            if (hasMissingTex) {
                issues += LintIssue(
                    id = "missing_tex_${block.id}",
                    severity = LintSeverity.ERROR,
                    title = "Thiếu liên kết texture",
                    detail = "Khối '${block.displayName}' đang trỏ tới texture không tồn tại.",
                    targetBlockId = block.id
                )
            }
            if (block.customJsonOverride.isNotBlank()) {
                try {
                    val obj = JSONObject(block.customJsonOverride)
                    val fv = obj.optString("format_version", "")
                    if (fv.startsWith("1.16") || fv.startsWith("1.17") || fv.startsWith("1.18") || fv.startsWith("1.19")) {
                        issues += LintIssue(
                            id = "ach_old_fv_${block.id}",
                            severity = LintSeverity.WARNING,
                            title = "Format version cũ ảnh hưởng thành tựu",
                            detail = "Khối '${block.displayName}' dùng format_version '$fv'. Nên nâng lên '$TARGET_FORMAT_VERSION' để không cần bật Experiments.",
                            targetBlockId = block.id
                        )
                    }
                    val foundLegacy = DEPRECATED_EXPERIMENTAL_KEYS.firstOrNull { block.customJsonOverride.contains(it) }
                    if (foundLegacy != null) {
                        issues += LintIssue(
                            id = "ach_legacy_${block.id}",
                            severity = LintSeverity.WARNING,
                            title = "Component gây khóa thành tựu: ${block.displayName}",
                            detail = "Phát hiện '$foundLegacy' trong JSON ghi đè — dễ yêu cầu Holiday Creator Features.",
                            targetBlockId = block.id
                        )
                    }
                } catch (e: Exception) {
                    issues += LintIssue(
                        id = "bad_json_${block.id}",
                        severity = LintSeverity.ERROR,
                        title = "Lỗi cú pháp JSON ghi đè",
                        detail = "Khối '${block.displayName}': ${e.localizedMessage ?: "JSON không hợp lệ"}",
                        targetBlockId = block.id
                    )
                }
            }
        }

        assets.forEach { asset ->
            if (asset.assetType != "script") {
                try {
                    JSONObject(asset.codeContent)
                    val foundLegacy = DEPRECATED_EXPERIMENTAL_KEYS.firstOrNull { asset.codeContent.contains(it) }
                    if (foundLegacy != null) {
                        issues += LintIssue(
                            id = "ach_asset_exp_${asset.id}",
                            severity = LintSeverity.WARNING,
                            title = "Tài nguyên có thể khóa thành tựu: ${asset.name}",
                            detail = "Phát hiện '$foundLegacy' yêu cầu bật Experiments. Hãy chạy chuẩn hóa thành tựu trong Tự động hóa.",
                            targetAssetId = asset.id
                        )
                    }
                } catch (e: Exception) {
                    issues += LintIssue(
                        id = "asset_json_${asset.id}",
                        severity = LintSeverity.ERROR,
                        title = "Lỗi JSON trong ${asset.name}",
                        detail = e.localizedMessage ?: "Cấu trúc JSON không hợp lệ.",
                        targetAssetId = asset.id
                    )
                }
            } else {
                if (asset.codeContent.count { it == '{' } != asset.codeContent.count { it == '}' }) {
                    issues += LintIssue(
                        id = "asset_js_${asset.id}",
                        severity = LintSeverity.WARNING,
                        title = "Lệch dấu ngoặc nhọn trong ${asset.name}",
                        detail = "Kiểm tra lại các cặp dấu { } trong mã JavaScript.",
                        targetAssetId = asset.id
                    )
                }
                val lowerCode = asset.codeContent.lowercase()
                val foundBadScript = BETA_OR_CHEAT_SCRIPT_PATTERNS.firstOrNull { lowerCode.contains(it.lowercase()) }
                if (foundBadScript != null) {
                    issues += LintIssue(
                        id = "ach_script_${asset.id}",
                        severity = LintSeverity.WARNING,
                        title = "Script dùng API beta/gian lận: ${asset.name}",
                        detail = "Phát hiện '$foundBadScript' — dễ buộc bật Beta APIs hoặc vi phạm chế độ Sinh tồn thành tựu.",
                        targetAssetId = asset.id
                    )
                }
            }
        }

        return issues
    }

    fun defaultAssetTemplate(type: String, namespace: String, shortName: String): String {
        val safeNs = namespace.ifBlank { "studio" }
        val safeKey = shortName.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "sample" }
        return when (type) {
            "item" -> JSONObject().apply {
                put("format_version", TARGET_FORMAT_VERSION)
                put("minecraft:item", JSONObject().apply {
                    put("description", JSONObject().apply {
                        put("identifier", "$safeNs:$safeKey")
                    })
                    put("components", JSONObject().apply {
                        put("minecraft:max_stack_size", 64)
                        put("minecraft:icon", safeKey)
                        put("minecraft:hand_equipped", true)
                    })
                })
            }.toString(2)
            "mob" -> JSONObject().apply {
                put("format_version", TARGET_FORMAT_VERSION)
                put("minecraft:entity", JSONObject().apply {
                    put("description", JSONObject().apply {
                        put("identifier", "$safeNs:$safeKey")
                        put("is_spawnable", true)
                        put("is_summonable", true)
                    })
                    put("components", JSONObject().apply {
                        put("minecraft:health", JSONObject().apply { put("value", 24); put("max", 24) })
                        put("minecraft:movement", JSONObject().apply { put("value", 0.25) })
                        put("minecraft:physics", JSONObject())
                    })
                })
            }.toString(2)
            "recipe" -> JSONObject().apply {
                put("format_version", "1.20.10")
                put("minecraft:recipe_shaped", JSONObject().apply {
                    put("description", JSONObject().apply { put("identifier", "$safeNs:$safeKey") })
                    put("tags", JSONArray().apply { put("crafting_table") })
                    put("pattern", JSONArray().apply { put("EEE"); put("ESE"); put("EEE") })
                    put("key", JSONObject().apply {
                        put("E", JSONObject().apply { put("item", "minecraft:emerald") })
                        put("S", JSONObject().apply { put("item", "minecraft:stone") })
                    })
                    put("result", JSONObject().apply { put("item", "$safeNs:$safeKey"); put("count", 1) })
                })
            }.toString(2)
            "world" -> JSONObject().apply {
                put("format_version", "1.21.40")
                put("minecraft:ore_feature", JSONObject().apply {
                    put("description", JSONObject().apply { put("identifier", "$safeNs:${safeKey}_feature") })
                    put("count", 8)
                    put("replace_rules", JSONArray().apply {
                        put(JSONObject().apply {
                            put("places_block", "$safeNs:$safeKey")
                            put("may_replace", JSONArray().apply { put("minecraft:stone"); put("minecraft:deepslate") })
                        })
                    })
                })
            }.toString(2)
            "script" -> """
                import { world, system } from "@minecraft/server";

                world.afterEvents.playerBreakBlock.subscribe((event) => {
                  const { block, player } = event;
                  if (block.typeId.startsWith("$safeNs:")) {
                    player.sendMessage("§aBạn vừa khai thác khối tùy chỉnh: " + block.typeId);
                  }
                });

                system.run(() => {
                  console.warn("[$safeNs] Addon Bedrock 1.26.x đã khởi động!");
                });
            """.trimIndent()
            else -> JSONObject().apply {
                put("format_version", TARGET_FORMAT_VERSION)
                put("studio_note", "Tệp JSON tùy chỉnh trong dự án $safeNs")
                put("identifier", "$safeNs:$safeKey")
            }.toString(2)
        }
    }

    fun runStructureChecks(
        project: AddonProject?,
        blocks: List<CustomBlock>,
        textures: List<PixelTexture>,
        assets: List<StudioAsset>,
        versions: List<ProjectVersion>
    ): List<PackStructureCheck> {
        if (project == null) {
            return listOf(
                PackStructureCheck(
                    id = "has_project",
                    label = "Dự án addon đang mở",
                    detail = "Chưa có dự án nào được chọn. Hãy tạo dự án ở Trang chủ.",
                    passed = false
                )
            )
        }

        val manifestValid = project.namespace.isNotBlank() &&
            Regex("^[a-z0-9_]+$").matches(project.namespace) &&
            project.targetVersion.startsWith("1.26")

        val allTexIds = blocks.flatMap {
            if (it.textureMode == "per_face") listOf(it.textureTopId, it.textureBottomId, it.textureSideId)
            else listOf(it.textureAllId)
        }
        val texParityOk = blocks.isEmpty() || allTexIds.all { texId ->
            texId.isNotBlank() && (
                textures.any { it.id == texId || it.textureKey == texId } ||
                    PixelTextureUtils.BuiltInPresets.any { it.id == texId || it.textureKey == texId }
                )
        }

        val allIdentifiers = blocks.map { it.identifier } +
            assets.filter { it.assetType == "item" || it.assetType == "mob" }.map { it.identifier }
        val uniqueIdsOk = allIdentifiers.size == allIdentifiers.toSet().size

        val jsonOk = blocks.all { b ->
            b.customJsonOverride.isBlank() || runCatching { JSONObject(b.customJsonOverride) }.isSuccess
        } && assets.filter { it.assetType != "script" }.all { a ->
            runCatching { JSONObject(a.codeContent) }.isSuccess
        }

        val scripts = assets.filter { it.assetType == "script" }
        val jsBalanced = scripts.all { s ->
            s.codeContent.count { it == '{' } == s.codeContent.count { it == '}' } &&
                s.codeContent.count { it == '(' } == s.codeContent.count { it == ')' }
        }

        val releaseReady = (blocks.isNotEmpty() || assets.isNotEmpty()) && versions.isNotEmpty()

        val noExperimentalComponents = blocks.all { b ->
            b.customJsonOverride.isBlank() || (
                DEPRECATED_EXPERIMENTAL_KEYS.none { b.customJsonOverride.contains(it) } &&
                    !Regex("\"format_version\"\\s*:\\s*\"1\\.(1[6-9])\\.").containsMatchIn(b.customJsonOverride)
                )
        } && assets.filter { it.assetType != "script" }.all { a ->
            DEPRECATED_EXPERIMENTAL_KEYS.none { a.codeContent.contains(it) }
        }

        val stableScriptsOnly = scripts.all { s ->
            val lower = s.codeContent.lowercase()
            BETA_OR_CHEAT_SCRIPT_PATTERNS.none { lower.contains(it.lowercase()) }
        }

        return listOf(
            PackStructureCheck(
                id = "achievement_manifest",
                label = "Manifest thích ứng thành tựu (product_type: addon)",
                detail = if (manifestValid) "Tự động khai báo metadata.product_type='addon', tác giả & UUID duy nhất"
                else "Cần chuẩn hóa namespace chữ thường và target 1.26.x",
                passed = manifestValid
            ),
            PackStructureCheck(
                id = "achievement_no_experiments",
                label = "Không dùng Experiments (Holiday/Legacy)",
                detail = if (noExperimentalComponents) "Toàn bộ Block/Item/Mob dùng component ổn định Bedrock 1.26.x"
                else "Phát hiện component cũ/thử nghiệm — hãy chạy \"Chuẩn hóa thích ứng thành tựu\"",
                passed = noExperimentalComponents
            ),
            PackStructureCheck(
                id = "achievement_stable_scripts",
                label = "Script API ổn định (Không Beta/Cheats)",
                detail = if (scripts.isEmpty()) "Chưa có script — hoàn toàn an toàn với thành tựu"
                else if (stableScriptsOnly) "${scripts.size} script dùng @minecraft/server $STABLE_SCRIPT_API_VERSION ổn định"
                else "Phát hiện tham chiếu -beta hoặc lệnh gian lận trong script",
                passed = stableScriptsOnly
            ),
            PackStructureCheck(
                id = "terrain_blocks_parity",
                label = "Đồng bộ terrain_texture.json & blocks.json",
                detail = if (texParityOk) "Tất cả ${blocks.size} block đều liên kết texture 16×16 hợp lệ"
                else "Có block đang trỏ tới texture không tồn tại trong thư viện",
                passed = texParityOk
            ),
            PackStructureCheck(
                id = "unique_identifiers",
                label = "Định danh duy nhất (Block / Item / Mob)",
                detail = if (uniqueIdsOk) "${allIdentifiers.size} định danh không bị trùng lặp"
                else "Phát hiện định danh trùng lặp — có thể ghi đè khi nạp vào Minecraft",
                passed = uniqueIdsOk
            ),
            PackStructureCheck(
                id = "valid_json",
                label = "Cú pháp JSON hợp lệ",
                detail = if (jsonOk) "Tất cả tệp JSON đều phân tích cú pháp thành công"
                else "Có lỗi cú pháp JSON trong block ghi đè hoặc tài nguyên",
                passed = jsonOk
            ),
            PackStructureCheck(
                id = "js_syntax",
                label = "Cân bằng cú pháp Script JavaScript",
                detail = if (scripts.isEmpty()) "Chưa có script (tùy chọn)"
                else if (jsBalanced) "${scripts.size} script có dấu ngoặc cân bằng"
                else "Có script bị lệch dấu { } hoặc ( )",
                passed = jsBalanced
            ),
            PackStructureCheck(
                id = "release_readiness",
                label = "Sẵn sàng phát hành v1.0.0",
                detail = if (releaseReady) "Đã có nội dung (${blocks.size} block, ${assets.size} asset) và ${versions.size} bản snapshot"
                else "Cần ít nhất 1 block/asset và 1 snapshot phiên bản trong Project Manager",
                passed = releaseReady
            )
        )
    }

    fun sanitizeForAchievements(raw: String, isScript: Boolean): String {
        if (isScript) {
            var out = raw.replace("-beta", "")
            val cheatLineRegex = Regex("^(\\s*)(.*(?:runCommand|runCommandAsync)\\s*\\(\\s*\"/?(?:give|gamemode|op)\\b.*)$", RegexOption.MULTILINE)
            out = cheatLineRegex.replace(out) { m ->
                "${m.groupValues[1]}// [Đã vô hiệu để thích ứng thành tựu] ${m.groupValues[2]}"
            }
            return out
        }
        return try {
            val obj = JSONObject(raw)
            val fv = obj.optString("format_version", "")
            if (fv.startsWith("1.16") || fv.startsWith("1.17") || fv.startsWith("1.18") || fv.startsWith("1.19")) {
                obj.put("format_version", TARGET_FORMAT_VERSION)
            }
            val blockObj = obj.optJSONObject("minecraft:block")
            val components = blockObj?.optJSONObject("components")
            if (components != null) {
                if (components.has("minecraft:block_light_emission")) {
                    val v = components.remove("minecraft:block_light_emission")
                    val intVal = when (v) {
                        is Number -> if (v.toDouble() <= 1.0) (v.toDouble() * 15).toInt() else v.toInt()
                        else -> 0
                    }.coerceIn(0, 15)
                    components.put("minecraft:light_emission", intVal)
                }
                if (components.has("minecraft:block_light_absorption")) {
                    val v = components.remove("minecraft:block_light_absorption")
                    components.put("minecraft:light_dampening", (v as? Number)?.toInt()?.coerceIn(0, 15) ?: 15)
                }
                if (components.has("minecraft:destroy_time")) {
                    val v = (components.remove("minecraft:destroy_time") as? Number)?.toDouble() ?: 2.0
                    components.put("minecraft:destructible_by_mining", JSONObject().apply { put("seconds_to_destroy", v) })
                }
                if (components.has("minecraft:explosion_resistance")) {
                    val v = (components.remove("minecraft:explosion_resistance") as? Number)?.toDouble() ?: 10.0
                    components.put("minecraft:destructible_by_explosion", JSONObject().apply { put("explosion_resistance", v) })
                }
                components.remove("minecraft:unit_cube")
                components.remove("minecraft:creative_category")
                components.remove("minecraft:on_interact")
                components.remove("minecraft:on_step_on")
                components.remove("minecraft:on_step_off")
                components.remove("minecraft:on_player_placing")
                components.remove("minecraft:on_placed")
                components.remove("minecraft:on_fall_on")
            }
            val itemObj = obj.optJSONObject("minecraft:item")
            val itemComponents = itemObj?.optJSONObject("components")
            itemComponents?.remove("minecraft:creative_category")
            itemComponents?.remove("minecraft:on_use")
            obj.toString(2)
        } catch (_: Exception) {
            raw.replace("\"minecraft:unit_cube\": {},", "")
                .replace("\"minecraft:unit_cube\":{}", "")
        }
    }

    fun generateShapedRecipeForBlock(block: CustomBlock, namespace: String): String {
        val safeNs = namespace.ifBlank { "studio" }
        val shortKey = block.identifier.substringAfter(":", "block")
        val coreItem = when (block.category) {
            "nature" -> "minecraft:moss_block"
            "equipment" -> "minecraft:iron_ingot"
            "items" -> "minecraft:gold_ingot"
            else -> "minecraft:stone_bricks"
        }
        val accentItem = when {
            block.lightEmission >= 8L -> "minecraft:glowstone_dust"
            block.soundType == "amethyst" -> "minecraft:amethyst_shard"
            block.soundType == "metal" || block.soundType == "netherite" -> "minecraft:copper_ingot"
            block.flammable -> "minecraft:oak_planks"
            else -> "minecraft:emerald"
        }
        return JSONObject().apply {
            put("format_version", "1.20.10")
            put("minecraft:recipe_shaped", JSONObject().apply {
                put("description", JSONObject().apply {
                    put("identifier", "$safeNs:${shortKey}_recipe")
                })
                put("tags", JSONArray().apply { put("crafting_table") })
                put("pattern", JSONArray().apply {
                    put("ACA")
                    put("CAC")
                    put("ACA")
                })
                put("key", JSONObject().apply {
                    put("A", JSONObject().apply { put("item", accentItem) })
                    put("C", JSONObject().apply { put("item", coreItem) })
                })
                put("result", JSONObject().apply {
                    put("item", block.identifier)
                    put("count", 4)
                })
            })
        }.toString(2)
    }

    fun generateAutoEventScript(project: AddonProject, blocks: List<CustomBlock>): String {
        val safeNs = project.namespace.ifBlank { "studio" }
        val glowingIds = blocks.filter { it.lightEmission >= 6L }.joinToString(", ") { "\"${it.identifier}\"" }
        return """
            import { world, system } from "@minecraft/server";

            // Tự động sinh bởi Minecraft Creator Studio (Bedrock 1.26.x)
            const STUDIO_NAMESPACE = "$safeNs";
            const GLOWING_BLOCKS = new Set([$glowingIds]);

            world.afterEvents.playerPlaceBlock.subscribe((event) => {
              const { block, player } = event;
              if (!block.typeId.startsWith(STUDIO_NAMESPACE + ":")) return;
              if (GLOWING_BLOCKS.has(block.typeId)) {
                player.onScreenDisplay.setActionBar("§b✦ Đã đặt khối phát sáng: " + block.typeId);
              }
            });

            world.afterEvents.playerBreakBlock.subscribe((event) => {
              const { brokenBlockPermutation, player } = event;
              const id = brokenBlockPermutation.type.id;
              if (id.startsWith(STUDIO_NAMESPACE + ":")) {
                player.sendMessage("§a[" + STUDIO_NAMESPACE + "] Đã khai thác: " + id);
              }
            });

            system.run(() => {
              console.warn("[" + STUDIO_NAMESPACE + "] Addon v${project.packVersion} đã nạp ${blocks.size} block tùy chỉnh!");
            });
        """.trimIndent()
    }
}
