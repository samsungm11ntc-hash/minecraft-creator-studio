package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class AddonProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val namespace: String = "studio",
    val description: String = "",
    val targetVersion: String = "1.26.0",
    val packVersion: String = "0.1.0",
    val status: String = "active",
    val authorName: String? = null,
    val iconTextureId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomBlock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val displayName: String = "",
    val identifier: String = "studio:custom_block",
    val category: String = "construction",
    val geometryType: String = "full_block",
    val soundType: String = "stone",
    val destroyTime: Double = 2.0,
    val explosionResistance: Double = 10.0,
    val lightEmission: Long = 0L,
    val lightDampening: Long = 15L,
    val friction: Double = 0.4,
    val flammable: Boolean = false,
    val mapColor: String = "#2CE574",
    val textureMode: String = "all",
    val textureAllId: String = "preset_emerald_ore",
    val textureTopId: String = "preset_emerald_ore",
    val textureBottomId: String = "preset_emerald_ore",
    val textureSideId: String = "preset_emerald_ore",
    val customJsonOverride: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PixelTexture(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val name: String = "",
    val textureKey: String = "custom_texture",
    val pixelsData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioAsset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val assetType: String = "item",
    val name: String = "",
    val identifier: String = "studio:asset",
    val summary: String = "",
    val codeContent: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectVersion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val versionLabel: String = "0.1.0",
    val notes: String = "",
    val blockCount: Long = 0L,
    val textureCount: Long = 0L,
    val assetCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val visibility: String = "public",
    val title: String = "",
    val description: String = "",
    val identifier: String = "studio:block",
    val category: String = "construction",
    val destroyTime: Double = 2.0,
    val explosionResistance: Double = 10.0,
    val lightEmission: Long = 0L,
    val soundType: String = "stone",
    val mapColor: String = "#2CE574",
    val pixelsData: String = "",
    val jsonSnippet: String = "",
    val targetVersion: String = "1.26.0",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GeneratedBlockDraft(
    val displayName: String,
    val blockKey: String,
    val category: String,
    val geometryType: String,
    val soundType: String,
    val destroyTime: Double,
    val explosionResistance: Double,
    val lightEmission: Int,
    val lightDampening: Int,
    val friction: Double,
    val flammable: Boolean,
    val mapColor: String,
    val textureBaseColor: String,
    val textureAccentColor: String,
    val texturePattern: String,
    val explanation: String
)

data class GeneratedItemDraft(
    val displayName: String,
    val itemKey: String,
    val maxStackSize: Int,
    val handEquipped: Boolean,
    val damage: Int,
    val foodNutrition: Int,
    val explanation: String,
    val jsonContent: String
)

data class PackStructureCheck(
    val id: String,
    val label: String,
    val detail: String,
    val passed: Boolean
)

enum class BlockCategory(val key: String, val labelVi: String) {
    CONSTRUCTION("construction", "Xây dựng"),
    NATURE("nature", "Tự nhiên"),
    EQUIPMENT("equipment", "Trang bị"),
    ITEMS("items", "Vật phẩm");

    companion object {
        fun fromKey(key: String): BlockCategory =
            entries.firstOrNull { it.key == key } ?: CONSTRUCTION
    }
}

enum class BlockGeometry(val key: String, val labelVi: String) {
    FULL_BLOCK("full_block", "Khối đầy"),
    SLAB("slab", "Phiến nửa"),
    PILLAR("pillar", "Trụ cột"),
    GLOW_CUBE("glow_cube", "Lõi phát sáng");

    companion object {
        fun fromKey(key: String): BlockGeometry =
            entries.firstOrNull { it.key == key } ?: FULL_BLOCK
    }
}

enum class BlockSound(val key: String, val labelVi: String) {
    STONE("stone", "Đá"),
    WOOD("wood", "Gỗ"),
    METAL("metal", "Kim loại"),
    GLASS("glass", "Thủy tinh"),
    AMETHYST("amethyst", "Thạch anh"),
    NETHERITE("netherite", "Netherite"),
    SAND("sand", "Cát"),
    GRASS("grass", "Cỏ");

    companion object {
        fun fromKey(key: String): BlockSound =
            entries.firstOrNull { it.key == key } ?: STONE
    }
}

enum class AssetType(val key: String, val labelVi: String, val shortVi: String) {
    ITEM("item", "Vật phẩm (Item)", "Item"),
    MOB("mob", "Sinh vật (Mob)", "Mob"),
    RECIPE("recipe", "Công thức (Recipe)", "Recipe"),
    WORLD("world", "Thế giới & Cấu trúc", "World"),
    SCRIPT("script", "Mã JavaScript (Script)", "Script"),
    JSON("json", "Tệp JSON nâng cao", "JSON");

    companion object {
        fun fromKey(key: String): AssetType =
            entries.firstOrNull { it.key == key } ?: ITEM
    }
}

enum class LintSeverity { ERROR, WARNING, INFO }

data class LintIssue(
    val id: String,
    val severity: LintSeverity,
    val title: String,
    val detail: String,
    val targetBlockId: String? = null,
    val targetAssetId: String? = null
)
