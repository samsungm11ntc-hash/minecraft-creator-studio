package com.example.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BuildCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.PixelTextureUtils
import com.example.data.AddonProject
import com.example.data.BlockCategory
import com.example.data.BlockGeometry
import com.example.data.BlockSound
import com.example.data.GeneratedBlockDraft
import com.example.data.GeneratedItemDraft
import com.example.ui.components.CodePreviewCard
import com.example.ui.components.IsometricBlockCanvas

private enum class AiMode(val key: String, val labelVi: String, val hintVi: String) {
    BLOCK(
        "block",
        "Tạo Block 3D",
        "Vd: Khối đá tinh thể băng phát sáng nhẹ, kháng nổ cao, dùng xây đền cổ..."
    ),
    ITEM(
        "item",
        "Tạo Item chuẩn",
        "Vd: Kiếm ngọc lục bảo gây sát thương 9, cầm tay, không xếp chồng..."
    ),
    SCRIPT(
        "script",
        "Mã Script JS",
        "Vd: Khi người chơi phá khối ngọc sẽ nhận hiệu ứng tốc độ 5 giây..."
    ),
    FIX(
        "fix",
        "AI Sửa Lỗi",
        "Dán thông báo lỗi hoặc đoạn JSON/JavaScript Bedrock 1.26.x bị lỗi..."
    ),
    MOB(
        "mob",
        "Thiết kế Mob",
        "Vd: Golem đồng mini bảo vệ làng và sửa chữa công trình..."
    ),
    RECIPE(
        "recipe",
        "Công thức",
        "Vd: Công thức chế tạo đèn hổ phách từ 4 mảnh vàng và 1 ngọc lục bảo..."
    );

    val targetAssetType: String
        get() = when (this) {
            SCRIPT -> "script"
            ITEM -> "item"
            MOB -> "mob"
            RECIPE -> "recipe"
            else -> "json"
        }

    companion object {
        fun fromKey(key: String): AiMode =
            entries.firstOrNull { it.key == key } ?: BLOCK
    }
}

private val QUICK_PROMPTS_BY_MODE: Map<AiMode, List<String>> = mapOf(
    AiMode.BLOCK to listOf(
        "Khối pha lê tím phát sáng mức 12 dùng trang trí hang động",
        "Khối gạch đồng cổ chịu nổ cao cho căn cứ",
        "Khối gỗ ánh trăng nhẹ, dễ cháy, ma sát thấp"
    ),
    AiMode.ITEM to listOf(
        "Kiếm ngọc lục bảo sát thương 10, cầm trên tay, xếp chồng 1",
        "Quả táo pha lê hồi 8 điểm đói, xếp chồng 16",
        "Chìa khóa cổ đại hiếm để mở hầm ngục, xếp chồng 1"
    ),
    AiMode.SCRIPT to listOf(
        "Khi người chơi đặt khối phát sáng thì hiện thanh thông báo trên màn hình",
        "Khi phá khối quặng tùy chỉnh sẽ cộng thêm kinh nghiệm cho người chơi"
    ),
    AiMode.FIX to listOf(
        "Định danh khối 'My Block' báo lỗi không hợp lệ trong Bedrock 1.26.x",
        "Lỗi thiếu texture trong terrain_texture.json khi xuất .mcaddon"
    )
)

@Composable
fun AiCreatorScreen(
    activeProject: AddonProject?,
    aiState: AiUiState,
    pendingAiPrompt: Pair<String, String>?,
    onConsumePendingAiPrompt: () -> Unit,
    onGenerateBlock: (String) -> Unit,
    onGenerateItem: (String) -> Unit,
    onFixError: (String) -> Unit,
    onGenerateText: (String, String) -> Unit,
    onSaveAiBlock: (GeneratedBlockDraft) -> Unit,
    onSaveAiItem: (GeneratedItemDraft) -> Unit,
    onSaveAiAsset: (name: String, assetType: String, content: String) -> Unit,
    onResetAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(AiMode.BLOCK) }
    var prompt by remember { mutableStateOf("") }

    LaunchedEffect(pendingAiPrompt) {
        pendingAiPrompt?.let { (modeKey, prefilled) ->
            mode = AiMode.fromKey(modeKey)
            prompt = prefilled
            onResetAi()
            onConsumePendingAiPrompt()
        }
    }

    val quickSuggestions = QUICK_PROMPTS_BY_MODE[mode].orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (mode == AiMode.FIX) Icons.Rounded.BuildCircle else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text("AI Creator Studio", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (activeProject != null) "Tạo addon, vật phẩm, mã JS & sửa lỗi cho ${activeProject.name}"
                    else "AI Bedrock 1.26.x: Block, Item, Script JS & Sửa lỗi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Mode chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiMode.entries.forEach { item ->
                FilterChip(
                    selected = mode == item,
                    onClick = {
                        mode = item
                        onResetAi()
                    },
                    label = { Text(item.labelVi) },
                    modifier = Modifier.testTag("ai_mode_${item.key}")
                )
            }
        }

        // Prompt input
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = {
                Text(
                    if (mode == AiMode.FIX) "Mô tả lỗi hoặc đoạn JSON/JS cần sửa"
                    else "Mô tả ý tưởng addon của bạn"
                )
            },
            placeholder = { Text(mode.hintVi) },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_prompt_input")
        )

        if (quickSuggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickSuggestions.forEach { suggestion ->
                    FilterChip(
                        selected = false,
                        onClick = { prompt = suggestion },
                        label = {
                            Text(
                                if (suggestion.length > 34) suggestion.take(32) + "…"
                                else suggestion
                            )
                        }
                    )
                }
            }
        }

        Button(
            onClick = {
                val query = prompt.trim()
                if (query.isEmpty()) return@Button
                when (mode) {
                    AiMode.BLOCK -> onGenerateBlock(query)
                    AiMode.ITEM -> onGenerateItem(query)
                    AiMode.FIX -> onFixError(query)
                    else -> onGenerateText(query, mode.labelVi)
                }
            },
            enabled = prompt.isNotBlank() && aiState !is AiUiState.Loading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("ai_generate_button")
        ) {
            if (aiState is AiUiState.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("AI đang thiết kế nội dung...")
            } else {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Chạy AI (${mode.labelVi})")
            }
        }

        // Output state
        when (aiState) {
            is AiUiState.Idle -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = when (mode) {
                            AiMode.BLOCK -> "Ở chế độ \"Tạo Block 3D\", AI trả về thông số chuẩn 1.26.x, tự vẽ texture 16×16 và cho phép lưu thẳng vào Block Studio chỉ với 1 chạm."
                            AiMode.ITEM -> "Ở chế độ \"Tạo Item chuẩn\", AI tạo JSON minecraft:item có đầy đủ thành phần sát thương, thức ăn, xếp chồng để lưu trực tiếp vào Item Studio."
                            AiMode.FIX -> "Dán lỗi JSON/JS hoặc chạm nút \"Sửa bằng AI\" trong Error Checker để nhận giải thích tiếng Việt và mã sửa hoàn chỉnh."
                            else -> "AI sẽ sinh mã chuẩn Bedrock 1.26.x theo thời gian thực và bạn có thể lưu ngay vào dự án."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is AiUiState.Loading -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text(
                            "Đang sinh cấu trúc chuẩn Minecraft Bedrock 1.26.x...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            is AiUiState.Streaming -> {
                CodePreviewCard(
                    title = "Đang nhận dữ liệu AI...",
                    code = aiState.text,
                    badge = "Streaming",
                    maxHeightDp = 320
                )
            }
            is AiUiState.TextReady -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CodePreviewCard(
                        title = "Kết quả: ${aiState.modeLabel}",
                        code = aiState.text,
                        badge = "AI 1.26.x",
                        maxHeightDp = 360
                    )
                    if (activeProject != null && mode != AiMode.FIX) {
                        OutlinedButton(
                            onClick = {
                                val title = "AI ${mode.labelVi} ${(10..99).random()}"
                                onSaveAiAsset(title, mode.targetAssetType, aiState.text)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_ai_code_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lưu kết quả vào dự án (${mode.targetAssetType.uppercase()})")
                        }
                    }
                }
            }
            is AiUiState.ItemReady -> {
                val draft = aiState.draft
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Inventory2,
                                    contentDescription = "Vật phẩm AI",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(draft.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${activeProject?.namespace ?: "studio"}:${draft.itemKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Xếp chồng: ${draft.maxStackSize} • Sát thương: ${draft.damage} • Dinh dưỡng: ${draft.foodNutrition}" +
                                        if (draft.handEquipped) " • Cầm tay" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = draft.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        CodePreviewCard(
                            title = "JSON minecraft:item",
                            code = draft.jsonContent,
                            badge = "1.26.x",
                            maxHeightDp = 220
                        )

                        Button(
                            onClick = { onSaveAiItem(draft) },
                            enabled = activeProject != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_ai_item_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (activeProject != null) "Lưu vào Item Studio"
                                else "Hãy tạo dự án trước khi lưu"
                            )
                        }
                    }
                }
            }
            is AiUiState.BlockReady -> {
                val draft = aiState.draft
                val previewPixels = remember(draft) {
                    PixelTextureUtils.generateProceduralTexture(
                        draft.textureBaseColor,
                        draft.textureAccentColor,
                        draft.texturePattern
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                contentAlignment = Alignment.Center
                            ) {
                                IsometricBlockCanvas(
                                    topPixels = previewPixels,
                                    leftPixels = previewPixels,
                                    rightPixels = previewPixels,
                                    geometryType = draft.geometryType,
                                    lightEmission = draft.lightEmission,
                                    glowColorHex = draft.mapColor,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(draft.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${activeProject?.namespace ?: "studio"}:${draft.blockKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${BlockCategory.fromKey(draft.category).labelVi} • ${BlockGeometry.fromKey(draft.geometryType).labelVi} • ${BlockSound.fromKey(draft.soundType).labelVi}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Độ cứng: ${draft.destroyTime}s • Kháng nổ: ${draft.explosionResistance.toInt()} • Sáng: ${draft.lightEmission}/15",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        Text(
                            text = draft.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = { onSaveAiBlock(draft) },
                            enabled = activeProject != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_ai_block_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (activeProject != null) "Lưu khối & texture vào Block Studio"
                                else "Hãy tạo dự án trước khi lưu"
                            )
                        }
                    }
                }
            }
            is AiUiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "Không thể hoàn tất yêu cầu AI",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            aiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
