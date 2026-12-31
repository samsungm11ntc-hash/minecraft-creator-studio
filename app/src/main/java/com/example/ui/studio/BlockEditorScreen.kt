package com.example.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BedrockJsonGenerator
import com.example.core.PixelTextureUtils
import com.example.data.AddonProject
import com.example.data.BlockCategory
import com.example.data.BlockGeometry
import com.example.data.BlockSound
import com.example.data.CustomBlock
import com.example.data.PixelTexture
import com.example.data.StudioRepository
import com.example.ui.components.CodePreviewCard
import com.example.ui.components.IsometricBlockCanvas
import com.example.ui.components.PixelTextureSwatch
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

private val MAP_COLOR_SWATCHES = listOf(
    "#2CE574", "#38BDF8", "#A78BFA", "#F59E0B",
    "#EF4444", "#F472B6", "#94A3B8", "#10B981",
    "#6366F1", "#D97706", "#374151", "#F8FAFC"
)

@Composable
fun BlockEditorScreen(
    project: AddonProject,
    initialBlock: CustomBlock?,
    projectTextures: List<PixelTexture>,
    newlyLinkedFace: Pair<String, String>?,
    onClearNewlyLinkedFace: () -> Unit,
    onSave: (CustomBlock) -> Unit,
    onBack: () -> Unit,
    onOpenTexturePainterForFace: (face: String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val baseId = initialBlock?.id.orEmpty()
    val defaultShortKey = initialBlock?.identifier?.substringAfter(":", "new_block") ?: "custom_block"

    var displayName by remember(baseId) { mutableStateOf(initialBlock?.displayName ?: "Khối Ngọc Mới") }
    var blockKey by remember(baseId) { mutableStateOf(defaultShortKey) }
    var category by remember(baseId) { mutableStateOf(initialBlock?.category ?: "construction") }
    var geometryType by remember(baseId) { mutableStateOf(initialBlock?.geometryType ?: "full_block") }
    var soundType by remember(baseId) { mutableStateOf(initialBlock?.soundType ?: "stone") }
    var destroyTime by remember(baseId) { mutableDoubleStateOf(initialBlock?.destroyTime ?: 2.5) }
    var explosionResistance by remember(baseId) { mutableDoubleStateOf(initialBlock?.explosionResistance ?: 12.0) }
    var lightEmission by remember(baseId) { mutableIntStateOf(initialBlock?.lightEmission?.toInt() ?: 4) }
    var lightDampening by remember(baseId) { mutableIntStateOf(initialBlock?.lightDampening?.toInt() ?: 15) }
    var friction by remember(baseId) { mutableDoubleStateOf(initialBlock?.friction ?: 0.4) }
    var flammable by remember(baseId) { mutableStateOf(initialBlock?.flammable ?: false) }
    var mapColor by remember(baseId) { mutableStateOf(initialBlock?.mapColor ?: "#2CE574") }
    var textureMode by remember(baseId) { mutableStateOf(initialBlock?.textureMode ?: "all") }
    var textureAllId by remember(baseId) { mutableStateOf(initialBlock?.textureAllId ?: "preset_emerald_ore") }
    var textureTopId by remember(baseId) { mutableStateOf(initialBlock?.textureTopId ?: "preset_emerald_ore") }
    var textureBottomId by remember(baseId) { mutableStateOf(initialBlock?.textureBottomId ?: "preset_emerald_ore") }
    var textureSideId by remember(baseId) { mutableStateOf(initialBlock?.textureSideId ?: "preset_emerald_ore") }
    var customJsonOverride by remember(baseId) { mutableStateOf(initialBlock?.customJsonOverride ?: "") }

    var activeTab by remember { mutableIntStateOf(0) }
    var rotated by remember { mutableStateOf(false) }
    var showWireframe by remember { mutableStateOf(false) }
    var activeTextureSlot by remember { mutableStateOf("all") }

    // Apply texture returned from Texture Studio
    LaunchedEffect(newlyLinkedFace) {
        newlyLinkedFace?.let { (face, texId) ->
            when (face) {
                "top" -> {
                    textureMode = "per_face"
                    textureTopId = texId
                }
                "bottom" -> {
                    textureMode = "per_face"
                    textureBottomId = texId
                }
                "side" -> {
                    textureMode = "per_face"
                    textureSideId = texId
                }
                else -> {
                    textureMode = "all"
                    textureAllId = texId
                    textureTopId = texId
                    textureBottomId = texId
                    textureSideId = texId
                }
            }
            activeTab = 2
            onClearNewlyLinkedFace()
        }
    }

    val cleanKey = StudioRepository.sanitizeKey(blockKey)
    val fullIdentifier = "${project.namespace}:$cleanKey"
    val isIdentifierValid = fullIdentifier.matches(Regex("^[a-z0-9_]+:[a-z0-9_]+$"))
    val canSave = displayName.isNotBlank() && isIdentifierValid

    val draftBlock = remember(
        baseId, project.id, displayName, fullIdentifier, category, geometryType, soundType,
        destroyTime, explosionResistance, lightEmission, lightDampening, friction, flammable,
        mapColor, textureMode, textureAllId, textureTopId, textureBottomId, textureSideId, customJsonOverride
    ) {
        CustomBlock(
            id = baseId,
            projectId = project.id,
            displayName = displayName,
            identifier = fullIdentifier,
            category = category,
            geometryType = geometryType,
            soundType = soundType,
            destroyTime = (destroyTime * 10.0).roundToInt() / 10.0,
            explosionResistance = explosionResistance.roundToInt().toDouble(),
            lightEmission = lightEmission.toLong(),
            lightDampening = lightDampening.toLong(),
            friction = (friction * 100.0).roundToInt() / 100.0,
            flammable = flammable,
            mapColor = mapColor,
            textureMode = textureMode,
            textureAllId = textureAllId,
            textureTopId = textureTopId,
            textureBottomId = textureBottomId,
            textureSideId = textureSideId,
            customJsonOverride = customJsonOverride
        )
    }

    val topPixels = remember(textureMode, textureAllId, textureTopId, projectTextures) {
        PixelTextureUtils.resolveTexturePixels(
            if (textureMode == "per_face") textureTopId else textureAllId,
            projectTextures
        )
    }
    val sidePixels = remember(textureMode, textureAllId, textureSideId, projectTextures) {
        PixelTextureUtils.resolveTexturePixels(
            if (textureMode == "per_face") textureSideId else textureAllId,
            projectTextures
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Editor Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("block_editor_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (baseId.isBlank()) "Tạo khối mới" else "Chỉnh sửa khối",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = fullIdentifier,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isIdentifierValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Button(
                onClick = { onSave(draftBlock) },
                enabled = canSave,
                modifier = Modifier.height(48.dp).testTag("save_block_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Lưu")
            }
        }

        // Pinned 3D Isometric Live Preview Stage
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .padding(horizontal = 16.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                IsometricBlockCanvas(
                    topPixels = topPixels,
                    leftPixels = sidePixels,
                    rightPixels = sidePixels,
                    geometryType = geometryType,
                    lightEmission = lightEmission,
                    glowColorHex = mapColor,
                    rotated = rotated,
                    showWireframe = showWireframe,
                    modifier = Modifier.fillMaxSize().padding(8.dp)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = BlockGeometry.fromKey(geometryType).labelVi,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (lightEmission > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.LightMode, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Sáng $lightEmission/15",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    IconButton(onClick = { rotated = !rotated }) {
                        Icon(
                            Icons.Rounded.Rotate90DegreesCw,
                            contentDescription = "Xoay khối 90 độ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { showWireframe = !showWireframe }) {
                        Icon(
                            Icons.Rounded.GridOn,
                            contentDescription = "Bật/tắt khung lưới",
                            tint = if (showWireframe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = "Xem trước trực tiếp 3D • ${if (textureMode == "per_face") "Từng mặt" else "Toàn khối"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4 Tabs: Cơ bản / Thuộc tính / Texture / JSON
        val tabs = listOf("Cơ bản", "Thuộc tính", "Texture", "JSON 1.26.x")
        PrimaryTabRow(selectedTabIndex = activeTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("block_editor_tab_$idx")
                )
            }
        }

        // Tab content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (activeTab) {
                0 -> {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60) },
                        label = { Text("Tên hiển thị tiếng Việt") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("block_display_name_input")
                    )

                    OutlinedTextField(
                        value = blockKey,
                        onValueChange = {
                            blockKey = it.lowercase().filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }.take(40)
                        },
                        label = { Text("Mã khối (sau dấu :)") },
                        prefix = {
                            Text(
                                text = "${project.namespace}:",
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        supportingText = {
                            Text("Định danh cuối: $fullIdentifier")
                        },
                        isError = !isIdentifierValid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("block_key_input")
                    )

                    Text("Danh mục trong túi đồ", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BlockCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat.key,
                                onClick = { category = cat.key },
                                label = { Text(cat.labelVi) }
                            )
                        }
                    }

                    Text("Hình dạng hình học (Geometry)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BlockGeometry.entries.forEach { geo ->
                            FilterChip(
                                selected = geometryType == geo.key,
                                onClick = { geometryType = geo.key },
                                label = { Text(geo.labelVi) }
                            )
                        }
                    }

                    Text("Âm thanh bước chân & khai thác", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BlockSound.entries.forEach { snd ->
                            FilterChip(
                                selected = soundType == snd.key,
                                onClick = { soundType = snd.key },
                                label = { Text(snd.labelVi) }
                            )
                        }
                    }

                    Text("Màu trên bản đồ (map_color: $mapColor)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MAP_COLOR_SWATCHES.forEach { hex ->
                            val selected = mapColor.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(PixelTextureUtils.parseHexColor(hex)))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color.White else Color.Black.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                                    .clickable { mapColor = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Đã chọn",
                                        tint = Color.Black,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    PropertySliderCard(
                        title = "Thời gian đào (destroy_time)",
                        valueLabel = String.format("%.1f giây", destroyTime),
                        hint = "Đất: 0.5s • Đá: 1.5s • Obsidian: 50s",
                        value = destroyTime.toFloat(),
                        valueRange = 0.0f..50.0f,
                        onValueChange = { destroyTime = it.toDouble() }
                    )
                    PropertySliderCard(
                        title = "Độ kháng nổ (explosion_resistance)",
                        valueLabel = "${explosionResistance.roundToInt()}",
                        hint = "Đá thường: 6 • Sắt: 30 • Obsidian: 1200",
                        value = explosionResistance.toFloat(),
                        valueRange = 0.0f..1200.0f,
                        onValueChange = { explosionResistance = it.toDouble() }
                    )
                    PropertySliderCard(
                        title = "Độ phát sáng (light_emission)",
                        valueLabel = "$lightEmission / 15",
                        hint = "0: Không sáng • 14: Đuốc • 15: Đá phát sáng",
                        value = lightEmission.toFloat(),
                        valueRange = 0f..15f,
                        steps = 14,
                        onValueChange = { lightEmission = it.roundToInt() }
                    )
                    PropertySliderCard(
                        title = "Độ chặn sáng (light_dampening)",
                        valueLabel = "$lightDampening / 15",
                        hint = "0: Trong suốt hoàn toàn • 15: Đặc kín",
                        value = lightDampening.toFloat(),
                        valueRange = 0f..15f,
                        steps = 14,
                        onValueChange = { lightDampening = it.roundToInt() }
                    )
                    PropertySliderCard(
                        title = "Ma sát bề mặt (friction)",
                        valueLabel = String.format("%.2f", friction),
                        hint = "Băng xanh: 0.02 • Thường: 0.40 • Trơn dính: 0.80",
                        value = friction.toFloat(),
                        valueRange = 0.1f..0.9f,
                        onValueChange = { friction = it.toDouble() }
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Khối dễ cháy (flammable)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Cho phép lửa lan và thiêu rụi khối giống gỗ/lá.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = flammable,
                                onCheckedChange = { flammable = it },
                                modifier = Modifier.testTag("block_flammable_switch")
                            )
                        }
                    }
                }

                2 -> {
                    // Texture Mode Switch
                    Text("Chế độ gán Texture", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = textureMode == "all",
                            onClick = {
                                textureMode = "all"
                                activeTextureSlot = "all"
                            },
                            label = { Text("Tất cả 6 mặt giống nhau") }
                        )
                        FilterChip(
                            selected = textureMode == "per_face",
                            onClick = {
                                textureMode = "per_face"
                                if (activeTextureSlot == "all") activeTextureSlot = "top"
                            },
                            label = { Text("Theo từng mặt") }
                        )
                    }

                    if (textureMode == "per_face") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FaceSlotButton(
                                label = "Mặt trên",
                                texId = textureTopId,
                                textures = projectTextures,
                                selected = activeTextureSlot == "top",
                                onClick = { activeTextureSlot = "top" },
                                modifier = Modifier.weight(1f)
                            )
                            FaceSlotButton(
                                label = "Xung quanh",
                                texId = textureSideId,
                                textures = projectTextures,
                                selected = activeTextureSlot == "side",
                                onClick = { activeTextureSlot = "side" },
                                modifier = Modifier.weight(1f)
                            )
                            FaceSlotButton(
                                label = "Mặt dưới",
                                texId = textureBottomId,
                                textures = projectTextures,
                                selected = activeTextureSlot == "bottom",
                                onClick = { activeTextureSlot = "bottom" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val targetFace = if (textureMode == "all") "all" else activeTextureSlot
                    val currentSelectedId = when (targetFace) {
                        "top" -> textureTopId
                        "bottom" -> textureBottomId
                        "side" -> textureSideId
                        else -> textureAllId
                    }

                    OutlinedButton(
                        onClick = { onOpenTexturePainterForFace(targetFace) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("paint_new_texture_for_block")
                    ) {
                        Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vẽ texture 16×16 mới trong Texture Studio")
                    }

                    if (projectTextures.isNotEmpty()) {
                        Text(
                            text = "Texture tự vẽ trong dự án (${projectTextures.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TexturePickerGrid(
                            items = projectTextures.map { tex ->
                                TextureChoice(
                                    id = tex.id,
                                    name = tex.name,
                                    key = tex.textureKey,
                                    pixels = PixelTextureUtils.decodePixels(tex.pixelsData)
                                )
                            },
                            selectedId = currentSelectedId,
                            onSelect = { chosenId ->
                                when (targetFace) {
                                    "top" -> textureTopId = chosenId
                                    "bottom" -> textureBottomId = chosenId
                                    "side" -> textureSideId = chosenId
                                    else -> {
                                        textureAllId = chosenId
                                        textureTopId = chosenId
                                        textureBottomId = chosenId
                                        textureSideId = chosenId
                                    }
                                }
                            }
                        )
                    }

                    Text(
                        text = "Thư viện texture mẫu 16×16",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TexturePickerGrid(
                        items = PixelTextureUtils.BuiltInPresets.map { preset ->
                            TextureChoice(
                                id = preset.id,
                                name = preset.name,
                                key = preset.textureKey,
                                pixels = preset.pixels
                            )
                        },
                        selectedId = currentSelectedId,
                        onSelect = { chosenId ->
                            when (targetFace) {
                                "top" -> textureTopId = chosenId
                                "bottom" -> textureBottomId = chosenId
                                "side" -> textureSideId = chosenId
                                else -> {
                                    textureAllId = chosenId
                                    textureTopId = chosenId
                                    textureBottomId = chosenId
                                    textureSideId = chosenId
                                }
                            }
                        }
                    )
                }

                3 -> {
                    val generatedJson = remember(draftBlock, projectTextures) {
                        BedrockJsonGenerator.generateBlockJson(draftBlock.copy(customJsonOverride = ""), projectTextures)
                    }
                    CodePreviewCard(
                        title = "behavior_pack/blocks/$cleanKey.json",
                        code = if (customJsonOverride.isNotBlank()) customJsonOverride else generatedJson,
                        badge = "Bedrock 1.26.x",
                        maxHeightDp = 280
                    )
                    Text(
                        text = "Ghi đè JSON tùy chỉnh (để trống để tự sinh theo form)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedTextField(
                        value = customJsonOverride,
                        onValueChange = { customJsonOverride = it },
                        placeholder = { Text("Dán JSON minecraft:block tùy chỉnh nếu cần...") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (customJsonOverride.isNotBlank()) {
                        OutlinedButton(onClick = { customJsonOverride = "" }) {
                            Text("Khôi phục JSON tự sinh")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PropertySliderCard(
    title: String,
    valueLabel: String,
    hint: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps
            )
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FaceSlotButton(
    label: String,
    texId: String,
    textures: List<PixelTexture>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pixels = remember(texId, textures) { PixelTextureUtils.resolveTexturePixels(texId, textures) }
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PixelTextureSwatch(
                pixels = pixels,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

private data class TextureChoice(
    val id: String,
    val name: String,
    val key: String,
    val pixels: IntArray
)

@Composable
private fun TexturePickerGrid(
    items: List<TextureChoice>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { item ->
                    val isSelected = item.id == selectedId || item.key == selectedId
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(item.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelTextureSwatch(
                                pixels = item.pixels,
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.key,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
