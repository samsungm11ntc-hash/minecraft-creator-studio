package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.PixelTextureUtils
import com.example.core.TEXTURE_PIXEL_COUNT
import com.example.core.TEXTURE_SIZE
import com.example.data.AddonProject
import com.example.data.PixelTexture
import com.example.data.StudioRepository
import com.example.ui.components.IsometricBlockCanvas
import com.example.ui.components.PixelTextureSwatch
import java.util.ArrayDeque

private enum class PaintTool(val labelVi: String, val icon: ImageVector) {
    PENCIL("Bút", Icons.Rounded.Brush),
    ERASER("Tẩy", Icons.Rounded.AutoFixHigh),
    FILL("Đổ màu", Icons.Rounded.FormatColorFill),
    PICK("Hút màu", Icons.Rounded.Colorize)
}

private val STUDIO_PALETTES = mapOf(
    "Ngọc & Đá" to listOf(
        "#2CE574", "#15803D", "#86EFAC", "#166534",
        "#475569", "#64748B", "#334155", "#1E293B"
    ),
    "Thạch anh" to listOf(
        "#A78BFA", "#7C3AED", "#DDD6FE", "#4C1D95",
        "#241F32", "#3B2F52", "#F472B6", "#9D174D"
    ),
    "Năng lượng" to listOf(
        "#F59E0B", "#FBBF24", "#FEF08A", "#92400E",
        "#38BDF8", "#0284C7", "#7DD3FC", "#0F172A"
    ),
    "Gỗ & Đất" to listOf(
        "#92400E", "#78350F", "#B45309", "#D97706",
        "#57534E", "#44403C", "#22C55E", "#14532D"
    )
)

@Composable
fun TextureStudioScreen(
    activeProject: AddonProject?,
    projectTextures: List<PixelTexture>,
    pendingLinkFace: String?,
    onSaveTexture: (PixelTexture, Boolean) -> Unit,
    onDeleteTexture: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingId by remember { mutableStateOf("") }
    var textureName by remember { mutableStateOf("Texture Khối Mới") }
    var textureKey by remember { mutableStateOf("custom_block_tex") }
    var activeTool by remember { mutableStateOf(PaintTool.PENCIL) }
    var mirrorX by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var activePaletteName by remember { mutableStateOf("Ngọc & Đá") }
    var selectedColor by remember { mutableIntStateOf(0xFF2CE574.toInt()) }

    val initialPixels = remember {
        PixelTextureUtils.generateProceduralTexture("#37443D", "#2CE574", "ore")
    }
    var pixels by remember { mutableStateOf(initialPixels.copyOf()) }
    var revision by remember { mutableIntStateOf(0) }
    val undoStack = remember { mutableStateListOf<IntArray>() }

    fun pushUndo() {
        if (undoStack.size >= 16) undoStack.removeAt(0)
        undoStack.add(pixels.copyOf())
    }

    fun applyPaint(px: Int, py: Int, saveUndo: Boolean) {
        if (px !in 0 until TEXTURE_SIZE || py !in 0 until TEXTURE_SIZE) return
        val idx = py * TEXTURE_SIZE + px
        when (activeTool) {
            PaintTool.PICK -> {
                selectedColor = pixels[idx]
                activeTool = PaintTool.PENCIL
            }
            PaintTool.FILL -> {
                val targetColor = pixels[idx]
                if (targetColor == selectedColor) return
                if (saveUndo) pushUndo()
                val next = pixels.copyOf()
                floodFill(next, px, py, targetColor, selectedColor)
                pixels = next
                revision++
            }
            PaintTool.ERASER -> {
                if (saveUndo) pushUndo()
                val next = pixels.copyOf()
                next[idx] = 0x00000000
                if (mirrorX) {
                    next[py * TEXTURE_SIZE + (TEXTURE_SIZE - 1 - px)] = 0x00000000
                }
                pixels = next
                revision++
            }
            PaintTool.PENCIL -> {
                if (saveUndo) pushUndo()
                val next = pixels.copyOf()
                next[idx] = selectedColor
                if (mirrorX) {
                    next[py * TEXTURE_SIZE + (TEXTURE_SIZE - 1 - px)] = selectedColor
                }
                pixels = next
                revision++
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Texture Studio 16×16", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (pendingLinkFace != null) "Lưu xong sẽ tự gắn vào Block đang sửa"
                    else "Chạm hoặc kéo trên lưới để vẽ pixel",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pendingLinkFace != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = {
                    val tex = PixelTexture(
                        id = editingId,
                        name = textureName.trim().ifBlank { "Texture mới" },
                        textureKey = StudioRepository.sanitizeKey(textureKey),
                        pixelsData = PixelTextureUtils.encodePixels(pixels)
                    )
                    onSaveTexture(tex, pendingLinkFace != null)
                },
                enabled = activeProject != null,
                modifier = Modifier.height(48.dp).testTag("save_texture_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (pendingLinkFace != null) "Lưu & gắn" else "Lưu")
            }
        }

        // Top metadata + live 3D block preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = textureName,
                    onValueChange = { textureName = it.take(60) },
                    label = { Text("Tên texture") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = textureKey,
                    onValueChange = {
                        textureKey = it.lowercase().filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }.take(40)
                    },
                    label = { Text("Khóa (vd: emerald_top)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                IsometricBlockCanvas(
                    topPixels = pixels,
                    leftPixels = pixels,
                    rightPixels = pixels,
                    modifier = Modifier.fillMaxSize().padding(6.dp)
                )
            }
        }

        // 16x16 Interactive Canvas
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
        ) {
            // revision triggers redraw cleanly when IntArray mutates
            val renderKey = revision
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .pointerInput(activeTool, mirrorX, selectedColor) {
                        detectTapGestures { offset ->
                            val px = ((offset.x / size.width) * TEXTURE_SIZE).toInt()
                            val py = ((offset.y / size.height) * TEXTURE_SIZE).toInt()
                            applyPaint(px, py, saveUndo = true)
                        }
                    }
                    .pointerInput(activeTool, mirrorX, selectedColor) {
                        var firstStroke = true
                        detectDragGestures(
                            onDragStart = { start ->
                                firstStroke = true
                                val px = ((start.x / size.width) * TEXTURE_SIZE).toInt()
                                val py = ((start.y / size.height) * TEXTURE_SIZE).toInt()
                                applyPaint(px, py, saveUndo = true)
                                firstStroke = false
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val px = ((change.position.x / size.width) * TEXTURE_SIZE).toInt()
                                val py = ((change.position.y / size.height) * TEXTURE_SIZE).toInt()
                                applyPaint(px, py, saveUndo = firstStroke)
                                firstStroke = false
                            }
                        )
                    }
            ) {
                if (renderKey < 0) return@Canvas
                val cellW = size.width / TEXTURE_SIZE
                val cellH = size.height / TEXTURE_SIZE
                for (y in 0 until TEXTURE_SIZE) {
                    for (x in 0 until TEXTURE_SIZE) {
                        val isLight = (x + y) % 2 == 0
                        drawRect(
                            color = if (isLight) Color(0xFF1F2D25) else Color(0xFF141E18),
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                        val c = pixels[y * TEXTURE_SIZE + x]
                        if (((c ushr 24) and 0xFF) > 0) {
                            drawRect(
                                color = Color(c),
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(cellW + 0.5f, cellH + 0.5f)
                            )
                        }
                    }
                }
                if (showGrid) {
                    val gridColor = Color.White.copy(alpha = 0.12f)
                    for (i in 1 until TEXTURE_SIZE) {
                        drawLine(gridColor, Offset(i * cellW, 0f), Offset(i * cellW, size.height), strokeWidth = 1f)
                        drawLine(gridColor, Offset(0f, i * cellH), Offset(size.width, i * cellH), strokeWidth = 1f)
                    }
                }
                if (mirrorX) {
                    drawLine(
                        color = Color(0xFF2CE574).copy(alpha = 0.7f),
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 2.5f
                    )
                }
            }
        }

        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PaintTool.entries.forEach { tool ->
                    val selected = activeTool == tool
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        IconButton(onClick = { activeTool = tool }) {
                            Icon(
                                tool.icon,
                                contentDescription = tool.labelVi,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            Row {
                IconButton(onClick = { mirrorX = !mirrorX }) {
                    Icon(
                        Icons.Rounded.Flip,
                        contentDescription = "Đối xứng dọc",
                        tint = if (mirrorX) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showGrid = !showGrid }) {
                    Icon(
                        Icons.Rounded.GridOn,
                        contentDescription = "Bật/tắt lưới",
                        tint = if (showGrid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            pixels = undoStack.removeAt(undoStack.lastIndex)
                            revision++
                        }
                    },
                    enabled = undoStack.isNotEmpty()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Hoàn tác")
                }
                IconButton(onClick = {
                    pushUndo()
                    pixels = IntArray(TEXTURE_PIXEL_COUNT) { 0xFF334155.toInt() }
                    revision++
                }) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Tô nền lại")
                }
            }
        }

        // Color Palettes
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            STUDIO_PALETTES.keys.forEach { palName ->
                FilterChip(
                    selected = activePaletteName == palName,
                    onClick = { activePaletteName = palName },
                    label = { Text(palName) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            STUDIO_PALETTES[activePaletteName].orEmpty().forEach { hex ->
                val colorInt = PixelTextureUtils.parseHexColor(hex)
                val selected = selectedColor == colorInt
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(colorInt))
                        .border(
                            if (selected) 3.dp else 1.dp,
                            if (selected) Color.White else MaterialTheme.colorScheme.outline,
                            CircleShape
                        )
                        .clickable {
                            selectedColor = colorInt
                            if (activeTool == PaintTool.ERASER) activeTool = PaintTool.PENCIL
                        }
                )
            }
        }

        // Saved Project Textures strip
        if (projectTextures.isNotEmpty()) {
            Text("Texture đã lưu (${projectTextures.size}) — chạm để sửa", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                projectTextures.forEach { tex ->
                    val decoded = remember(tex.pixelsData) { PixelTextureUtils.decodePixels(tex.pixelsData) }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(96.dp)
                            .border(
                                if (editingId == tex.id) 2.dp else 1.dp,
                                if (editingId == tex.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                pushUndo()
                                editingId = tex.id
                                textureName = tex.name
                                textureKey = tex.textureKey
                                pixels = decoded.copyOf()
                                revision++
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PixelTextureSwatch(
                                pixels = decoded,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(tex.name, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Presets to load as base
        Text("Nạp mẫu nền nhanh", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PixelTextureUtils.BuiltInPresets.forEach { preset ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            pushUndo()
                            editingId = ""
                            textureName = preset.name
                            textureKey = "${preset.textureKey}_edit"
                            pixels = preset.pixels.copyOf()
                            revision++
                        }
                ) {
                    PixelTextureSwatch(
                        pixels = preset.pixels,
                        modifier = Modifier.padding(6.dp).size(48.dp).clip(RoundedCornerShape(6.dp))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

private fun floodFill(
    pixels: IntArray,
    startX: Int,
    startY: Int,
    targetColor: Int,
    replacementColor: Int
) {
    if (targetColor == replacementColor) return
    val queue: ArrayDeque<Int> = ArrayDeque()
    queue.add(startY * TEXTURE_SIZE + startX)
    while (queue.isNotEmpty()) {
        val idx = queue.removeFirst()
        if (pixels[idx] != targetColor) continue
        pixels[idx] = replacementColor
        val x = idx % TEXTURE_SIZE
        val y = idx / TEXTURE_SIZE
        if (x > 0) queue.add(idx - 1)
        if (x < TEXTURE_SIZE - 1) queue.add(idx + 1)
        if (y > 0) queue.add(idx - TEXTURE_SIZE)
        if (y < TEXTURE_SIZE - 1) queue.add(idx + TEXTURE_SIZE)
    }
}
