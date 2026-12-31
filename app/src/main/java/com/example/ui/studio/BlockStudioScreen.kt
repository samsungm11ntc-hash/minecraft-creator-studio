package com.example.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PixelTextureUtils
import com.example.data.AddonProject
import com.example.data.BlockCategory
import com.example.data.BlockGeometry
import com.example.data.CustomBlock
import com.example.data.PixelTexture
import com.example.data.UiState
import com.example.ui.components.IsometricBlockCanvas
import com.example.ui.theme.SkyInfo

@Composable
fun BlockStudioScreen(
    activeProject: AddonProject?,
    blocksState: UiState<List<CustomBlock>>,
    textures: List<PixelTexture>,
    onCreateBlock: () -> Unit,
    onEditBlock: (CustomBlock) -> Unit,
    onDuplicateBlock: (CustomBlock) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onPublishBlock: (CustomBlock, String) -> Unit,
    onOpenAiCreator: () -> Unit,
    onCreateProjectRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") }
    var publishTarget by remember { mutableStateOf<CustomBlock?>(null) }
    var deleteTarget by remember { mutableStateOf<CustomBlock?>(null) }

    if (activeProject == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.ViewInAr,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Block Studio cần một dự án", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Tạo dự án addon Bedrock 1.26.x để bắt đầu thiết kế khối và liên kết texture.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onCreateProjectRequest,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Về Trang chủ tạo dự án")
                    }
                }
            }
        }
        return
    }

    val allBlocks = (blocksState as? UiState.Success)?.data.orEmpty()
    val filteredBlocks = remember(allBlocks, searchQuery, selectedCategory) {
        allBlocks.filter { block ->
            val matchCat = selectedCategory == "all" || block.category == selectedCategory
            val matchQuery = searchQuery.isBlank() ||
                block.displayName.contains(searchQuery, ignoreCase = true) ||
                block.identifier.contains(searchQuery, ignoreCase = true)
            matchCat && matchQuery
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Search + Actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Block Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${activeProject.name} • ${allBlocks.size} khối • Bedrock 1.26.x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenAiCreator,
                    modifier = Modifier.height(48.dp).testTag("block_studio_ai_button")
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tạo AI")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm tên khối hoặc định danh...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("block_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == "all",
                    onClick = { selectedCategory = "all" },
                    label = { Text("Tất cả (${allBlocks.size})") }
                )
                BlockCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.key,
                        onClick = { selectedCategory = cat.key },
                        label = { Text(cat.labelVi) }
                    )
                }
            }
        }

        when (blocksState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = blocksState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            is UiState.Success -> {
                if (filteredBlocks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.ViewInAr,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (allBlocks.isEmpty()) "Chưa có khối nào trong dự án"
                                else "Không tìm thấy khối phù hợp",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tạo khối mới với trình chỉnh sửa thuộc tính và liên kết texture 16×16.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onCreateBlock,
                                modifier = Modifier.height(48.dp).testTag("empty_create_block_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tạo khối đầu tiên")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredBlocks, key = { it.id }) { block ->
                            BlockCardItem(
                                block = block,
                                textures = textures,
                                onEdit = { onEditBlock(block) },
                                onDuplicate = { onDuplicateBlock(block) },
                                onPublish = { publishTarget = block },
                                onDelete = { deleteTarget = block }
                            )
                        }
                    }
                }
            }
        }
    }

    publishTarget?.let { block ->
        var description by remember(block.id) {
            mutableStateOf("Khối ${block.displayName} cho Minecraft Bedrock 1.26.x, độ cứng ${block.destroyTime}s.")
        }
        AlertDialog(
            onDismissRequest = { publishTarget = null },
            title = { Text("Chia sẻ lên Cộng đồng") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Người dùng khác có thể xem thông số JSON và nhân bản khối \"${block.displayName}\" về dự án của họ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Mô tả giới thiệu") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { publishTarget = null }) { Text("Hủy") }
            },
            confirmButton = {
                Button(onClick = {
                    onPublishBlock(block, description)
                    publishTarget = null
                }) { Text("Đăng chia sẻ") }
            }
        )
    }

    deleteTarget?.let { block ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Xóa khối?") },
            text = { Text("Bạn chắc chắn muốn xóa \"${block.displayName}\" (${block.identifier}) khỏi dự án?") },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Hủy") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBlock(block.id)
                        deleteTarget = null
                    }
                ) { Text("Xóa") }
            }
        )
    }
}

@Composable
private fun BlockCardItem(
    block: CustomBlock,
    textures: List<PixelTexture>,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onPublish: () -> Unit,
    onDelete: () -> Unit
) {
    val topPixels = remember(block.textureMode, block.textureAllId, block.textureTopId, textures) {
        val id = if (block.textureMode == "per_face") block.textureTopId else block.textureAllId
        PixelTextureUtils.resolveTexturePixels(id, textures)
    }
    val sidePixels = remember(block.textureMode, block.textureAllId, block.textureSideId, textures) {
        val id = if (block.textureMode == "per_face") block.textureSideId else block.textureAllId
        PixelTextureUtils.resolveTexturePixels(id, textures)
    }
    val catLabel = BlockCategory.fromKey(block.category).labelVi
    val geoLabel = BlockGeometry.fromKey(block.geometryType).labelVi
    val texName = remember(block.textureMode, block.textureAllId, block.textureSideId, textures) {
        if (block.textureMode == "per_face") "Từng mặt (Trên/Dưới/Bên)"
        else PixelTextureUtils.resolveTextureName(block.textureAllId, textures)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
            .testTag("block_card_${block.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Live 3D Isometric Thumbnail
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    IsometricBlockCanvas(
                        topPixels = topPixels,
                        leftPixels = sidePixels,
                        rightPixels = sidePixels,
                        geometryType = block.geometryType,
                        lightEmission = block.lightEmission.toInt(),
                        glowColorHex = block.mapColor,
                        modifier = Modifier.fillMaxSize().padding(4.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = block.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = block.identifier,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$catLabel • $geoLabel • Tex: $texName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        MiniStatChip(
                            icon = Icons.Rounded.Shield,
                            text = "${block.destroyTime}s / ${block.explosionResistance.toInt()}",
                            tint = SkyInfo
                        )
                        if (block.lightEmission > 0L) {
                            MiniStatChip(
                                icon = Icons.Rounded.LightMode,
                                text = "Sáng ${block.lightEmission}",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPublish) {
                    Icon(
                        Icons.Rounded.Public,
                        contentDescription = "Chia sẻ lên cộng đồng",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDuplicate) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Nhân bản khối",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Chỉnh sửa khối",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa khối",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
