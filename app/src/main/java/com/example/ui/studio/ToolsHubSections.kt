package com.example.ui.studio

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.BedrockJsonGenerator
import com.example.core.PixelTextureUtils
import com.example.data.AddonProject
import com.example.data.BlockCategory
import com.example.data.CommunityPost
import com.example.data.CustomBlock
import com.example.data.PackStructureCheck
import com.example.data.PixelTexture
import com.example.data.ProjectVersion
import com.example.data.StudioAsset
import com.example.data.UiState
import com.example.ui.components.CodePreviewCard
import com.example.ui.components.IsometricBlockCanvas
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SkyInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ExportStudioSection(
    project: AddonProject?,
    blocks: List<CustomBlock>,
    textures: List<PixelTexture>,
    assets: List<StudioAsset>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewTab by remember { mutableStateOf("bp_manifest") }
    var isExporting by remember { mutableStateOf(false) }
    var showFileTree by remember { mutableStateOf(false) }
    var exportMode by remember { mutableStateOf("mcaddon") }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && project != null) {
            isExporting = true
            val currentMode = exportMode
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    try {
                        val bytes = when (currentMode) {
                            "bp_mcpack" -> PixelTextureUtils.buildMcPackZipBytes(
                                project, blocks, textures, assets, isResourcePack = false
                            )
                            "rp_mcpack" -> PixelTextureUtils.buildMcPackZipBytes(
                                project, blocks, textures, assets, isResourcePack = true
                            )
                            else -> PixelTextureUtils.buildMcAddonZipBytes(project, blocks, textures, assets)
                        }
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                isExporting = false
                val label = when (currentMode) {
                    "bp_mcpack" -> "Behavior Pack (.mcpack)"
                    "rp_mcpack" -> "Resource Pack (.mcpack)"
                    else -> "gói .mcaddon"
                }
                Toast.makeText(
                    context,
                    if (success) "Đã xuất $label thành công!" else "Xuất tệp thất bại.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    if (project == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Hãy tạo dự án trước khi xem trước và xuất gói addon.")
        }
        return
    }

    val scriptEntry = remember(assets) {
        BedrockJsonGenerator.resolvePrimaryScriptEntry(assets)
    }

    val previewCode = remember(previewTab, project, blocks, textures, assets, scriptEntry) {
        when (previewTab) {
            "rp_manifest" -> BedrockJsonGenerator.generateManifestJson(project, true)
            "terrain" -> BedrockJsonGenerator.generateTerrainTextureJson(project, blocks, textures)
            "blocks_cat" -> BedrockJsonGenerator.generateBlocksCatalogJson(blocks, textures)
            "lang" -> BedrockJsonGenerator.generateLangFile(project, blocks, assets)
            "achievement" -> BedrockJsonGenerator.generateAchievementNotes(project)
            else -> BedrockJsonGenerator.generateManifestJson(project, false, scriptEntry = scriptEntry)
        }
    }

    val fileEntries = remember(project, blocks, textures, assets) {
        PixelTextureUtils.listPackEntries(project, blocks, textures, assets)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Thích ứng thành tựu • Không Experiments • product_type: addon",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text("${project.name} (${project.namespace})", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Gồm ${blocks.size} block • ${textures.size} texture PNG 16×16 • ${assets.size} tài nguyên • Chuẩn Bedrock ${project.targetVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Lưu ý: Khi tạo thế giới hãy giữ Sinh tồn, tắt Allow Cheats và tắt toàn bộ Experiments. Trên một số bản Bedrock 1.21.50+/1.26.x, gói Behavior Pack cục bộ (ngoài Marketplace) vẫn có thể bị game giới hạn thành tựu theo chính sách của Mojang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            exportMode = "mcaddon"
                            saveLauncher.launch("${project.namespace}_v${project.packVersion}.mcaddon")
                        },
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_mcaddon_button")
                    ) {
                        if (isExporting && exportMode == "mcaddon") {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Xuất .mcaddon")
                    }
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, previewCode)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ JSON addon"))
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ JSON", modifier = Modifier.size(18.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            exportMode = "bp_mcpack"
                            saveLauncher.launch("${project.namespace}_BP_v${project.packVersion}.mcpack")
                        },
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_bp_mcpack_button")
                    ) {
                        Text("BP .mcpack", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            exportMode = "rp_mcpack"
                            saveLauncher.launch("${project.namespace}_RP_v${project.packVersion}.mcpack")
                        },
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_rp_mcpack_button")
                    ) {
                        Text("RP .mcpack", maxLines = 1)
                    }
                }
            }
        }

        // Expandable Pack File Tree Preview
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .clickable { showFileTree = !showFileTree }
                .testTag("toggle_file_tree_button")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Xem trước cấu trúc tệp (${fileEntries.size} tệp)",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (showFileTree) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showFileTree) "Thu gọn" else "Mở rộng"
                    )
                }
                if (showFileTree) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        fileEntries.forEach { entry ->
                            Text(
                                text = "• $entry",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "bp_manifest" to "BP manifest.json",
                "rp_manifest" to "RP manifest.json",
                "terrain" to "terrain_texture.json",
                "blocks_cat" to "blocks.json",
                "lang" to "vi_VN.lang",
                "achievement" to "Thành tựu"
            ).forEach { (key, label) ->
                FilterChip(selected = previewTab == key, onClick = { previewTab = key }, label = { Text(label) })
            }
        }

        CodePreviewCard(
            title = previewTab,
            code = previewCode,
            badge = when (previewTab) {
                "lang" -> "LANG"
                "achievement" -> "TXT"
                else -> "JSON"
            },
            maxHeightDp = 340
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private data class StarterAssetTemplate(
    val type: String,
    val name: String,
    val shortKey: String,
    val summary: String
)

private val STARTER_ASSET_TEMPLATES = listOf(
    StarterAssetTemplate("item", "Kiếm Ngọc Lục Bảo", "emerald_sword", "Vật phẩm vũ khí cầm tay chuẩn Bedrock 1.26.x"),
    StarterAssetTemplate("item", "Táo Pha Lê Hồi Phục", "crystal_apple", "Vật phẩm thực phẩm mẫu để tùy chỉnh hiệu ứng"),
    StarterAssetTemplate("mob", "Golem Bảo Vệ Mini", "mini_golem", "Sinh vật đồng minh có AI và vật lý cơ bản"),
    StarterAssetTemplate("recipe", "Công thức Đá Quý", "gem_recipe", "Công thức bàn chế tạo 3x3 chuẩn Bedrock"),
    StarterAssetTemplate("world", "Mạch Quặng Dưới Lòng Đất", "custom_ore_feature", "Cấu trúc ore_feature tự sinh dưới lòng đất"),
    StarterAssetTemplate("script", "Script Thông Báo Khai Thác", "mine_notify_script", "Bắt sự kiện playerBreakBlock với @minecraft/server")
)

@Composable
internal fun LibrarySection(
    activeProject: AddonProject?,
    onClonePreset: (name: String, presetId: String, key: String) -> Unit,
    onCloneAssetTemplate: (type: String, name: String, shortKey: String, summary: String) -> Unit
) {
    var tab by remember { mutableStateOf("blocks") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == "blocks",
                    onClick = { tab = "blocks" },
                    label = { Text("Block 3D (${PixelTextureUtils.BuiltInPresets.size})") }
                )
                FilterChip(
                    selected = tab == "assets",
                    onClick = { tab = "assets" },
                    label = { Text("Item / Script mẫu (${STARTER_ASSET_TEMPLATES.size})") }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                if (tab == "blocks") "Chạm \"Thêm\" để nhân bản khối mẫu kèm texture 16×16 vào Block Studio."
                else "Chạm \"Thêm\" để chèn mẫu Item, Mob, Recipe, World hoặc Script JS chuẩn Bedrock 1.26.x.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (tab == "blocks") {
            items(PixelTextureUtils.BuiltInPresets, key = { it.id }) { preset ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            contentAlignment = Alignment.Center
                        ) {
                            IsometricBlockCanvas(
                                topPixels = preset.pixels,
                                leftPixels = preset.pixels,
                                rightPixels = preset.pixels,
                                modifier = Modifier.fillMaxSize().padding(2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.name, style = MaterialTheme.typography.titleMedium)
                            Text(preset.textureKey, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        OutlinedButton(
                            onClick = { onClonePreset(preset.name, preset.id, preset.textureKey) },
                            enabled = activeProject != null,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Thêm")
                        }
                    }
                }
            }
        } else {
            items(STARTER_ASSET_TEMPLATES, key = { "${it.type}_${it.shortKey}" }) { tpl ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (tpl.type == "script") Icons.Rounded.Code else Icons.Rounded.DataObject,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${tpl.type.uppercase()} • ${tpl.summary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { onCloneAssetTemplate(tpl.type, tpl.name, tpl.shortKey, tpl.summary) },
                            enabled = activeProject != null,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Thêm")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProjectManagerSection(
    activeProject: AddonProject?,
    versions: List<ProjectVersion>,
    structureChecks: List<PackStructureCheck>,
    blockCount: Int,
    textureCount: Int,
    assetCount: Int,
    onCreateVersion: (String, String) -> Unit,
    onUpdateProject: (projectId: String, name: String, namespace: String, description: String, packVersion: String) -> Unit,
    onDeleteProject: (projectId: String) -> Unit
) {
    var label by remember(activeProject?.packVersion) { mutableStateOf(activeProject?.packVersion ?: "0.1.0") }
    var notes by remember { mutableStateOf("Cập nhật khối, texture và tài nguyên Bedrock 1.26.x") }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val deviceChecklist = remember {
        mutableStateMapOf(
            "import_mcaddon" to false,
            "enable_bp_rp" to false,
            "no_experiments_cheats" to false,
            "test_creative_menu" to false,
            "check_textures_16x" to false
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeProject != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(activeProject.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Namespace: ${activeProject.namespace} • Phiên bản: v${activeProject.packVersion} • Mục tiêu: ${activeProject.targetVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (activeProject.description.isNotBlank()) {
                            Text(activeProject.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("edit_project_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sửa dự án")
                            }
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.height(48.dp).testTag("delete_project_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa dự án", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lưu mốc phiên bản mới (Snapshot)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Nhãn phiên bản (vd: 1.0.0)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Ghi chú thay đổi") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onCreateVersion(label, notes) },
                        enabled = activeProject != null && label.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_snapshot_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Lưu snapshot ($blockCount block, $textureCount tex, $assetCount asset)")
                    }
                }
            }
        }

        // Phase 7 — Release checklist for Minecraft Bedrock Android v1.0.0
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checklist kiểm thử phát hành v1.0.0", style = MaterialTheme.typography.titleMedium)
                    }
                    structureChecks.forEach { check ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (check.passed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (check.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(check.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Kiểm thử thủ công trên Minecraft Bedrock Android:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(
                        "import_mcaddon" to "Đã mở & nhập thành công tệp .mcaddon vào game",
                        "enable_bp_rp" to "Đã kích hoạt cả Behavior Pack và Resource Pack",
                        "no_experiments_cheats" to "Đã tắt toàn bộ Experiments & Allow Cheats (chế độ Sinh tồn)",
                        "test_creative_menu" to "Đã kiểm tra công thức & khối mới hoạt động bình thường",
                        "check_textures_16x" to "Texture 16×16 hiển thị sắc nét, không bị ô tím đen"
                    ).forEach { (key, text) ->
                        val checked = deviceChecklist[key] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { deviceChecklist[key] = !checked },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { deviceChecklist[key] = it }
                            )
                            Text(text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        items(versions, key = { it.id }) { ver ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("v${ver.versionLabel}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(ver.notes, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Block: ${ver.blockCount} • Texture: ${ver.textureCount} • Tài nguyên: ${ver.assetCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    if (showEditDialog && activeProject != null) {
        var name by remember(activeProject) { mutableStateOf(activeProject.name) }
        var ns by remember(activeProject) { mutableStateOf(activeProject.namespace) }
        var desc by remember(activeProject) { mutableStateOf(activeProject.description) }
        var ver by remember(activeProject) { mutableStateOf(activeProject.packVersion) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Chỉnh sửa dự án addon") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên dự án") }, singleLine = true)
                    OutlinedTextField(value = ns, onValueChange = { ns = it }, label = { Text("Namespace") }, singleLine = true)
                    OutlinedTextField(value = ver, onValueChange = { ver = it }, label = { Text("Phiên bản gói") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Mô tả") }, maxLines = 3)
                }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Hủy") } },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProject(activeProject.id, name, ns, desc, ver)
                        showEditDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Lưu thay đổi") }
            }
        )
    }

    if (showDeleteConfirm && activeProject != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Xóa dự án \"${activeProject.name}\"?") },
            text = { Text("Hành động này sẽ gỡ dự án khỏi danh sách làm việc hiện tại. Bạn có chắc muốn tiếp tục?") },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Hủy") } },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteProject(activeProject.id)
                        showDeleteConfirm = false
                    }
                ) { Text("Xóa") }
            }
        )
    }
}

@Composable
internal fun CommunitySection(
    communityState: UiState<List<CommunityPost>>,
    currentUserId: String,
    hasActiveProject: Boolean,
    onClone: (CommunityPost) -> Unit,
    onDelete: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("all") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_community_addon) else null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_community_addon,
                    contentDescription = "Cộng đồng Minecraft Creator Studio",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B120E))))
                )
                Column(modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                    Text("Cộng đồng Nhà Sáng Tạo", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text("Tìm kiếm & nhân bản các khối Bedrock 1.26.x về dự án của bạn", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD1FAE5))
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm theo tên khối, tác giả hoặc ID…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("community_search_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == "all",
                    onClick = { categoryFilter = "all" },
                    label = { Text("Tất cả") }
                )
                BlockCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat.key,
                        onClick = { categoryFilter = cat.key },
                        label = { Text(cat.labelVi) }
                    )
                }
            }
        }

        when (communityState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(communityState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val query = searchQuery.trim().lowercase()
                val posts = communityState.data.filter { post ->
                    val matchesCat = categoryFilter == "all" || post.category == categoryFilter
                    val matchesText = query.isEmpty() ||
                        post.title.lowercase().contains(query) ||
                        post.authorName.lowercase().contains(query) ||
                        post.identifier.lowercase().contains(query) ||
                        post.description.lowercase().contains(query)
                    matchesCat && matchesText
                }
                if (posts.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (communityState.data.isEmpty())
                                    "Chưa có bài chia sẻ công khai nào. Hãy mở Block Studio và nhấn biểu tượng Quả cầu để đăng khối đầu tiên của bạn!"
                                else "Không tìm thấy bài chia sẻ nào khớp bộ lọc.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(posts, key = { it.id }) { post ->
                        val pixels = remember(post.pixelsData) { PixelTextureUtils.decodePixels(post.pixelsData) }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        IsometricBlockCanvas(
                                            topPixels = pixels,
                                            leftPixels = pixels,
                                            rightPixels = pixels,
                                            lightEmission = post.lightEmission.toInt(),
                                            glowColorHex = post.mapColor,
                                            modifier = Modifier.fillMaxSize().padding(3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text("Bởi ${post.authorName} • ${post.identifier}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(post.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (post.authorId == currentUserId) {
                                        IconButton(onClick = { onDelete(post.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Gỡ bài", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onClone(post) },
                                        enabled = hasActiveProject,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Nhân bản")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AutomationSection(
    activeProject: AddonProject?,
    blockCount: Int,
    onAutoFixAchievements: () -> Unit,
    onGenerateAllRecipes: () -> Unit,
    onGenerateAutoScript: () -> Unit,
    onNormalizeNamespaces: () -> Unit
) {
    val enabled = activeProject != null
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                if (activeProject != null) "Tăng tốc quy trình sản xuất addon cho \"${activeProject.name}\" ($blockCount khối)."
                else "Hãy tạo dự án trước khi chạy công cụ tự động hóa.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            AutomationActionCard(
                title = "Chuẩn hóa thích ứng thành tựu (1 chạm)",
                description = "Tự động nâng format_version cũ lên 1.26.0, gỡ component thử nghiệm (on_interact, unit_cube, creative_category), bỏ hậu tố '-beta' và vô hiệu lệnh cheat trong script.",
                buttonLabel = "Chuẩn hóa thành tựu ngay",
                enabled = enabled,
                testTag = "auto_fix_achievements_button",
                onClick = onAutoFixAchievements
            )
        }
        item {
            AutomationActionCard(
                title = "Sinh công thức hàng loạt",
                description = "Tự động tạo JSON minecraft:recipe_shaped cho mọi khối trong dự án chưa có công thức chế tạo.",
                buttonLabel = "Chạy tạo công thức",
                enabled = enabled && blockCount > 0,
                testTag = "auto_recipes_button",
                onClick = onGenerateAllRecipes
            )
        }
        item {
            AutomationActionCard(
                title = "Tạo Script sự kiện tự động",
                description = "Sinh mã @minecraft/server bản ổn định bắt sự kiện đặt khối phát sáng và khai thác khối theo đúng namespace dự án.",
                buttonLabel = "Tạo Script JS",
                enabled = enabled,
                testTag = "auto_script_button",
                onClick = onGenerateAutoScript
            )
        }
        item {
            AutomationActionCard(
                title = "Chuẩn hóa toàn bộ Namespace",
                description = "Đồng bộ lại tiền tố định danh của tất cả khối về '${activeProject?.namespace ?: "studio"}:' để tránh xung đột.",
                buttonLabel = "Chuẩn hóa ngay",
                enabled = enabled && blockCount > 0,
                testTag = "auto_normalize_ns_button",
                onClick = onNormalizeNamespaces
            )
        }
    }
}

@Composable
private fun AutomationActionCard(
    title: String,
    description: String,
    buttonLabel: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag(testTag)
            ) {
                Text(buttonLabel)
            }
        }
    }
}
