package com.example.ui.studio

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BedrockJsonGenerator
import com.example.data.AddonProject
import com.example.data.AssetType
import com.example.data.CommunityPost
import com.example.data.CustomBlock
import com.example.data.LintIssue
import com.example.data.LintSeverity
import com.example.data.PackStructureCheck
import com.example.data.PixelTexture
import com.example.data.ProjectVersion
import com.example.data.StudioAsset
import com.example.data.UiState
import com.example.ui.auth.signOutFromStudio
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SkyInfo
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun ToolsHubScreen(
    section: String,
    onSelectSection: (String) -> Unit,
    activeProject: AddonProject?,
    blocks: List<CustomBlock>,
    textures: List<PixelTexture>,
    assets: List<StudioAsset>,
    versions: List<ProjectVersion>,
    lintIssues: List<LintIssue>,
    structureChecks: List<PackStructureCheck>,
    communityState: UiState<List<CommunityPost>>,
    currentUserId: String,
    onSaveAsset: (StudioAsset) -> Unit,
    onDeleteAsset: (String) -> Unit,
    onCreateVersion: (String, String) -> Unit,
    onUpdateProject: (projectId: String, name: String, namespace: String, description: String, packVersion: String) -> Unit,
    onDeleteProject: (projectId: String) -> Unit,
    onCloneCommunityPost: (CommunityPost) -> Unit,
    onDeleteCommunityPost: (String) -> Unit,
    onClonePresetToProject: (String, String, String) -> Unit,
    onCloneAssetTemplate: (type: String, name: String, shortKey: String, summary: String) -> Unit,
    onJumpToBlock: (String) -> Unit,
    onRequestAiFix: (LintIssue) -> Unit,
    onAutoFixAchievements: () -> Unit,
    onGenerateAllRecipes: () -> Unit,
    onGenerateAutoScript: () -> Unit,
    onNormalizeNamespaces: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (section != "menu") {
        BackHandler { onSelectSection("menu") }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (section != "menu") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSelectSection("menu") }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại danh mục")
                }
                Text(
                    text = sectionTitle(section),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        when {
            section == "menu" -> ToolsMenuList(
                errorCount = lintIssues.count { it.severity == LintSeverity.ERROR },
                assetCount = assets.size,
                passedChecks = structureChecks.count { it.passed },
                totalChecks = structureChecks.size,
                onSelectSection = onSelectSection
            )
            section.startsWith("assets") -> AssetsStudioSection(
                initialFilter = section.removePrefix("assets_").takeIf { it != "assets" } ?: "all",
                activeProject = activeProject,
                assets = assets,
                onSaveAsset = onSaveAsset,
                onDeleteAsset = onDeleteAsset
            )
            section == "checker" -> ErrorCheckerSection(
                issues = lintIssues,
                structureChecks = structureChecks,
                onJumpToBlock = onJumpToBlock,
                onRequestAiFix = onRequestAiFix,
                onAutoFixAchievements = onAutoFixAchievements
            )
            section == "export" -> ExportStudioSection(
                project = activeProject,
                blocks = blocks,
                textures = textures,
                assets = assets
            )
            section == "library" -> LibrarySection(
                activeProject = activeProject,
                onClonePreset = onClonePresetToProject,
                onCloneAssetTemplate = onCloneAssetTemplate
            )
            section == "versions" -> ProjectManagerSection(
                activeProject = activeProject,
                versions = versions,
                structureChecks = structureChecks,
                blockCount = blocks.size,
                textureCount = textures.size,
                assetCount = assets.size,
                onCreateVersion = onCreateVersion,
                onUpdateProject = onUpdateProject,
                onDeleteProject = onDeleteProject
            )
            section == "automation" -> AutomationSection(
                activeProject = activeProject,
                blockCount = blocks.size,
                onAutoFixAchievements = onAutoFixAchievements,
                onGenerateAllRecipes = onGenerateAllRecipes,
                onGenerateAutoScript = onGenerateAutoScript,
                onNormalizeNamespaces = onNormalizeNamespaces
            )
            section == "community" -> CommunitySection(
                communityState = communityState,
                currentUserId = currentUserId,
                hasActiveProject = activeProject != null,
                onClone = onCloneCommunityPost,
                onDelete = onDeleteCommunityPost
            )
            section == "docs" -> DocumentationSection()
            section == "settings" -> SettingsSection()
        }
    }
}

private fun sectionTitle(section: String): String = when {
    section.startsWith("assets") -> "Item / Mob / Recipe / Script / JSON"
    section == "checker" -> "Kiểm tra cấu trúc & Lỗi"
    section == "export" -> "Preview & Export .MCADDON / .MCPACK"
    section == "library" -> "Thư viện mẫu Bedrock 1.26.x"
    section == "versions" -> "Project Manager & Phát hành v1.0"
    section == "automation" -> "Công cụ Tự động hóa"
    section == "community" -> "Cộng đồng chia sẻ"
    section == "docs" -> "Tài liệu hướng dẫn 1.26.x"
    section == "settings" -> "Cài đặt ứng dụng"
    else -> "Công cụ & Mở rộng"
}

private data class ToolEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
private fun ToolsMenuList(
    errorCount: Int,
    assetCount: Int,
    passedChecks: Int,
    totalChecks: Int,
    onSelectSection: (String) -> Unit
) {
    val readinessSubtitle = if (totalChecks > 0) {
        if (errorCount > 0) "Phát hiện $errorCount lỗi • Cấu trúc $passedChecks/$totalChecks"
        else "Cấu trúc đạt $passedChecks/$totalChecks mục • Sẵn sàng đóng gói"
    } else "Chưa có dữ liệu kiểm tra"

    val entries = listOf(
        ToolEntry("assets", "Item, Mob, Recipe, World, Script & JSON", "$assetCount tài nguyên đã tạo • Trình sửa mã JetBrains Mono", Icons.Rounded.Code, Color(0xFFFBBF24)),
        ToolEntry("checker", "Error Checker & Kiểm tra cấu trúc", readinessSubtitle, Icons.Rounded.BugReport, if (errorCount > 0) Color(0xFFF87171) else Color(0xFF2CE574)),
        ToolEntry("export", "Export Studio (.mcaddon & .mcpack)", "Xuất gói đầy đủ, BP/RP riêng lẻ & xem cây thư mục", Icons.Rounded.Download, Color(0xFF2CE574)),
        ToolEntry("automation", "Công cụ Tự động hóa (Batch)", "Tạo công thức hàng loạt, Script sự kiện & chuẩn hóa ID", Icons.Rounded.AutoFixHigh, Color(0xFF34D399)),
        ToolEntry("library", "Thư viện mẫu tài nguyên", "Kho Block 3D, Item, Mob, Recipe & Script mẫu", Icons.Rounded.FolderOpen, Color(0xFFF59E0B)),
        ToolEntry("versions", "Project Manager & Checklist v1.0", "Sửa/xóa dự án, lưu snapshot & kiểm thử Bedrock Android", Icons.Rounded.History, SkyInfo),
        ToolEntry("community", "Community (Cộng đồng chia sẻ)", "Tìm kiếm, lọc & nhân bản khối từ nhà sáng tạo khác", Icons.Rounded.Groups, Color(0xFFA78BFA)),
        ToolEntry("docs", "Documentation (Tài liệu tiếng Việt)", "Cẩm nang Minecraft Bedrock 1.26.x & Script API", Icons.AutoMirrored.Rounded.MenuBook, Color(0xFFA3B8AA)),
        ToolEntry("settings", "Settings (Cài đặt & Tài khoản)", "Quản lý tài khoản Google & thông tin phiên bản 1.0.0", Icons.Rounded.Settings, Color(0xFFA3B8AA)),
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Công cụ & Hệ thống", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Đầy đủ các module Giai đoạn 1–8 cho Minecraft Bedrock 1.26.x",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        items(entries) { entry ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectSection(entry.key) }
                    .testTag("tool_menu_${entry.key}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(entry.tint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(entry.icon, contentDescription = null, tint = entry.tint, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium)
                        Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetsStudioSection(
    initialFilter: String,
    activeProject: AddonProject?,
    assets: List<StudioAsset>,
    onSaveAsset: (StudioAsset) -> Unit,
    onDeleteAsset: (String) -> Unit
) {
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var editingAsset by remember { mutableStateOf<StudioAsset?>(null) }
    val filtered = assets.filter { filter == "all" || it.assetType == filter }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text("Tất cả") })
            AssetType.entries.forEach { t ->
                FilterChip(
                    selected = filter == t.key,
                    onClick = { filter = t.key },
                    label = { Text(t.shortVi) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                val chosenType = if (filter == "all") "item" else filter
                val ns = activeProject?.namespace ?: "studio"
                val shortKey = "${chosenType}_sample"
                editingAsset = StudioAsset(
                    assetType = chosenType,
                    name = "${AssetType.fromKey(chosenType).shortVi} mới",
                    identifier = "$ns:$shortKey",
                    summary = "Mẫu chuẩn Bedrock 1.26.x",
                    codeContent = BedrockJsonGenerator.defaultAssetTemplate(chosenType, ns, shortKey)
                )
            },
            enabled = activeProject != null,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tạo ${if (filter == "all") "tài nguyên" else AssetType.fromKey(filter).shortVi} mới")
        }
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Chưa có tài nguyên nào trong mục này. Nhấn nút tạo phía trên để khởi tạo từ mẫu JSON / Script 1.26.x.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            items(filtered, key = { it.id }) { asset ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { editingAsset = asset }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (asset.assetType == "script") Icons.Rounded.Code else Icons.Rounded.DataObject,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(asset.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${AssetType.fromKey(asset.assetType).shortVi} • ${asset.identifier}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeleteAsset(asset.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    editingAsset?.let { current ->
        var name by remember(current) { mutableStateOf(current.name) }
        var identifier by remember(current) { mutableStateOf(current.identifier) }
        var summary by remember(current) { mutableStateOf(current.summary) }
        var code by remember(current) { mutableStateOf(current.codeContent) }

        AlertDialog(
            onDismissRequest = { editingAsset = null },
            title = { Text(AssetType.fromKey(current.assetType).labelVi) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên") }, singleLine = true)
                    OutlinedTextField(value = identifier, onValueChange = { identifier = it }, label = { Text("Định danh") }, singleLine = true)
                    OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Mô tả") }, maxLines = 2)
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Nội dung JSON / JS") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        minLines = 7,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = { TextButton(onClick = { editingAsset = null }) { Text("Đóng") } },
            confirmButton = {
                Button(onClick = {
                    onSaveAsset(current.copy(name = name, identifier = identifier, summary = summary, codeContent = code))
                    editingAsset = null
                }) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lưu")
                }
            }
        )
    }
}

@Composable
private fun ErrorCheckerSection(
    issues: List<LintIssue>,
    structureChecks: List<PackStructureCheck>,
    onJumpToBlock: (String) -> Unit,
    onRequestAiFix: (LintIssue) -> Unit,
    onAutoFixAchievements: () -> Unit
) {
    val passed = structureChecks.count { it.passed }
    val total = structureChecks.size.coerceAtLeast(1)
    val scorePercent = (passed * 100) / total
    val needsAchievementFix = structureChecks.any {
        (it.id == "achievement_no_experiments" || it.id == "achievement_stable_scripts") && !it.passed
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Điểm sẵn sàng cấu trúc gói",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "$scorePercent%",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (scorePercent == 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { passed.toFloat() / total.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                    structureChecks.forEach { check ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                if (check.passed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (check.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp).padding(top = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(check.label, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    check.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (needsAchievementFix) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onAutoFixAchievements,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("checker_autofix_achievements")
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Chuẩn hóa thích ứng thành tựu (1 chạm)")
                        }
                    }
                }
            }
        }

        if (issues.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Không phát hiện lỗi cú pháp!", style = MaterialTheme.typography.titleMedium)
                            Text("Tất cả block, texture và mã nguồn đã sẵn sàng xuất .mcaddon / .mcpack 1.26.x.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else {
            items(issues, key = { it.id }) { issue ->
                val (icon, tint) = when (issue.severity) {
                    LintSeverity.ERROR -> Icons.Rounded.ErrorOutline to MaterialTheme.colorScheme.error
                    LintSeverity.WARNING -> Icons.Rounded.WarningAmber to MaterialTheme.colorScheme.secondary
                    LintSeverity.INFO -> Icons.Rounded.Info to SkyInfo
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = issue.targetBlockId != null) {
                            issue.targetBlockId?.let(onJumpToBlock)
                        }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(issue.title, style = MaterialTheme.typography.titleSmall, color = tint)
                                Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (issue.targetBlockId != null) {
                                OutlinedButton(
                                    onClick = { onJumpToBlock(issue.targetBlockId) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Mở Block Studio")
                                }
                            }
                            Button(
                                onClick = { onRequestAiFix(issue) },
                                modifier = Modifier.height(48.dp).testTag("ai_fix_issue_${issue.id}")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sửa bằng AI")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentationSection() {
    val guides = listOf(
        "1. Cấu trúc Addon Bedrock 1.26.x" to "Một gói .mcaddon gồm Behavior Pack (BP: manifest.json, blocks/*.json, items/*.json, scripts/*.js) và Resource Pack (RP: manifest.json, blocks.json, textures/terrain_texture.json, textures/blocks/*.png, texts/vi_VN.lang). Bạn cũng có thể xuất riêng từng .mcpack.",
        "2. Định danh khối & vật phẩm (Identifier)" to "Luôn sử dụng chữ thường, số và dấu gạch dưới dạng namespace:ten_tai_nguyen (ví dụ: emerald_pack:crystal_stone). Tránh dùng khoảng trắng hoặc namespace 'minecraft:'.",
        "3. Liên kết Texture theo từng mặt" to "Trong minecraft:material_instances, dùng '*' cho tất cả mặt, hoặc tách 'up' (trên), 'down' (dưới), '*' (xung quanh). Mỗi tên khóa texture cần khai báo tương ứng trong terrain_texture.json.",
        "4. AI Sửa lỗi & Tự động hóa" to "Từ Error Checker, chạm \"Sửa bằng AI\" để gửi thẳng mô tả lỗi sang AI Creator. Dùng mục \"Công cụ Tự động hóa\" để sinh công thức chế tạo cho toàn bộ khối hoặc chuẩn hóa namespace chỉ với 1 chạm.",
        "5. Xuất & Kiểm thử trên Minecraft Bedrock Android" to "Vào Export Studio → Xuất .mcaddon → mở tệp bằng Minecraft Bedrock trên điện thoại để tự động nhập cả BP & RP. Hoàn thành checklist phát hành v1.0.0 trong Project Manager.",
        "6. Chuẩn thích ứng thành tựu (Achievement-Friendly)" to "Mọi gói xuất ra đều tự động thêm metadata.product_type='addon', dùng @minecraft/server 1.18.0 ổn định (không -beta), và loại bỏ component cũ. Khi tạo thế giới, giữ Sinh tồn, tắt Cheats và tắt toàn bộ Experiments. Lưu ý một số bản Bedrock 1.21.50+/1.26.x vẫn có thể giới hạn thành tựu với Behavior Pack cục bộ ngoài Marketplace."
    )
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(guides) { (title, body) ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = Firebase.auth.currentUser

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tài khoản sáng tạo", style = MaterialTheme.typography.titleMedium)
                Text(user?.displayName ?: "Nhà sáng tạo Google", style = MaterialTheme.typography.bodyLarge)
                Text(user?.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Minecraft Creator Studio", style = MaterialTheme.typography.titleMedium)
                Text("Phiên bản: 1.0.0 • Mục tiêu: Minecraft Bedrock 1.26.x", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Đầy đủ hệ thống Block/Texture/AI/Kiểm tra cấu trúc/Tự động hóa và xuất .mcaddon, BP/RP .mcpack thật.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        OutlinedButton(
            onClick = { signOutFromStudio(context = context, scope = scope) },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Đăng xuất khỏi Google")
        }
    }
}
