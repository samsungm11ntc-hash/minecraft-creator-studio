package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.AiCreatorRepository
import com.example.data.CustomBlock
import com.example.data.StudioRepository
import com.example.data.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.studio.AiCreatorScreen
import com.example.ui.studio.BlockEditorScreen
import com.example.ui.studio.BlockStudioScreen
import com.example.ui.studio.HomeScreen
import com.example.ui.studio.StudioViewModel
import com.example.ui.studio.TextureStudioScreen
import com.example.ui.studio.ToolsHubScreen
import com.example.ui.theme.MinecraftStudioTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // MUST run before setContent, ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            MinecraftStudioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot()
                }
            }
        }
    }
}

private enum class StudioTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Trang chủ", Icons.Rounded.Home, Icons.Outlined.Home),
    BLOCKS("blocks", "Block", Icons.Rounded.ViewInAr, Icons.Outlined.ViewInAr),
    TEXTURES("textures", "Texture", Icons.Rounded.Palette, Icons.Outlined.Palette),
    AI("ai", "AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    TOOLS("tools", "Công cụ", Icons.Rounded.Build, Icons.Outlined.Build),
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedStudioShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(currentUserId: String) {
    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                StudioViewModel(
                    repository = StudioRepository(db),
                    aiRepository = AiCreatorRepository(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val blocksState by viewModel.blocksState.collectAsStateWithLifecycle()
    val texturesState by viewModel.texturesState.collectAsStateWithLifecycle()
    val assetsState by viewModel.assetsState.collectAsStateWithLifecycle()
    val versionsState by viewModel.versionsState.collectAsStateWithLifecycle()
    val communityState by viewModel.communityState.collectAsStateWithLifecycle()
    val lintIssues by viewModel.lintIssues.collectAsStateWithLifecycle()
    val structureChecks by viewModel.structureChecks.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val pendingAiPrompt by viewModel.pendingAiPrompt.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val pendingFace by viewModel.pendingTextureTargetFace.collectAsStateWithLifecycle()

    val blocks = (blocksState as? UiState.Success)?.data.orEmpty()
    val textures = (texturesState as? UiState.Success)?.data.orEmpty()
    val assets = (assetsState as? UiState.Success)?.data.orEmpty()
    val versions = (versionsState as? UiState.Success)?.data.orEmpty()

    var currentTab by remember { mutableStateOf(StudioTab.HOME) }
    var toolsSection by remember { mutableStateOf("menu") }
    var showBlockEditor by remember { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf<CustomBlock?>(null) }
    var newlyLinkedFace by remember { mutableStateOf<Pair<String, String>?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatus()
        }
    }
    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (!useRail && !showBlockEditor) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        StudioTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    if (tab == StudioTab.TOOLS) toolsSection = "menu"
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!showBlockEditor && currentTab == StudioTab.BLOCKS && activeProject != null) {
                    FloatingActionButton(
                        onClick = {
                            editingBlock = null
                            showBlockEditor = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_create_block")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tạo khối mới")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !showBlockEditor) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        StudioTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    if (tab == StudioTab.TOOLS) toolsSection = "menu"
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (showBlockEditor && activeProject != null) {
                        BlockEditorScreen(
                            project = activeProject!!,
                            initialBlock = editingBlock,
                            projectTextures = textures,
                            newlyLinkedFace = newlyLinkedFace,
                            onClearNewlyLinkedFace = { newlyLinkedFace = null },
                            onSave = { block ->
                                viewModel.saveBlock(block) {
                                    showBlockEditor = false
                                    editingBlock = null
                                }
                            },
                            onBack = {
                                showBlockEditor = false
                                editingBlock = null
                            },
                            onOpenTexturePainterForFace = { face ->
                                viewModel.setPendingTextureFace(face)
                                showBlockEditor = false
                                currentTab = StudioTab.TEXTURES
                            }
                        )
                    } else {
                        when (currentTab) {
                            StudioTab.HOME -> HomeScreen(
                                projectsState = projectsState,
                                activeProject = activeProject,
                                blocks = blocks,
                                textures = textures,
                                assets = assets,
                                lintIssues = lintIssues,
                                onSelectProject = viewModel::selectProject,
                                onCreateProject = { name, ns, desc, ver, seed ->
                                    viewModel.createProject(name, ns, desc, ver, seed)
                                },
                                onOpenTab = { route ->
                                    currentTab = StudioTab.entries.firstOrNull { it.route == route } ?: StudioTab.HOME
                                },
                                onOpenTool = { section ->
                                    toolsSection = section
                                    currentTab = StudioTab.TOOLS
                                }
                            )
                            StudioTab.BLOCKS -> BlockStudioScreen(
                                activeProject = activeProject,
                                blocksState = blocksState,
                                textures = textures,
                                onCreateBlock = {
                                    editingBlock = null
                                    showBlockEditor = true
                                },
                                onEditBlock = { block ->
                                    editingBlock = block
                                    showBlockEditor = true
                                },
                                onDuplicateBlock = viewModel::duplicateBlock,
                                onDeleteBlock = viewModel::deleteBlock,
                                onPublishBlock = viewModel::publishBlockToCommunity,
                                onOpenAiCreator = { currentTab = StudioTab.AI },
                                onCreateProjectRequest = { currentTab = StudioTab.HOME }
                            )
                            StudioTab.TEXTURES -> TextureStudioScreen(
                                activeProject = activeProject,
                                projectTextures = textures,
                                pendingLinkFace = pendingFace,
                                onSaveTexture = { texture, returnToBlock ->
                                    viewModel.saveTexture(texture) { savedTexId ->
                                        val face = pendingFace
                                        if (returnToBlock && face != null && activeProject != null) {
                                            newlyLinkedFace = face to savedTexId
                                            viewModel.setPendingTextureFace(null)
                                            currentTab = StudioTab.BLOCKS
                                            showBlockEditor = true
                                        }
                                    }
                                },
                                onDeleteTexture = viewModel::deleteTexture
                            )
                            StudioTab.AI -> AiCreatorScreen(
                                activeProject = activeProject,
                                aiState = aiState,
                                pendingAiPrompt = pendingAiPrompt,
                                onConsumePendingAiPrompt = viewModel::consumePendingAiPrompt,
                                onGenerateBlock = viewModel::generateBlockWithAi,
                                onGenerateItem = viewModel::generateItemWithAi,
                                onFixError = viewModel::fixErrorWithAi,
                                onGenerateText = viewModel::generateTextWithAi,
                                onSaveAiBlock = { draft ->
                                    viewModel.saveAiDraftToBlockStudio(draft) {
                                        currentTab = StudioTab.BLOCKS
                                    }
                                },
                                onSaveAiItem = { draft ->
                                    viewModel.saveAiItemToStudio(draft) {
                                        toolsSection = "assets_item"
                                        currentTab = StudioTab.TOOLS
                                    }
                                },
                                onSaveAiAsset = { name, assetType, content ->
                                    viewModel.saveAiCodeAsAsset(name, assetType, content) {
                                        toolsSection = "assets_$assetType"
                                        currentTab = StudioTab.TOOLS
                                    }
                                },
                                onResetAi = viewModel::resetAiState
                            )
                            StudioTab.TOOLS -> ToolsHubScreen(
                                section = toolsSection,
                                onSelectSection = { toolsSection = it },
                                activeProject = activeProject,
                                blocks = blocks,
                                textures = textures,
                                assets = assets,
                                versions = versions,
                                lintIssues = lintIssues,
                                structureChecks = structureChecks,
                                communityState = communityState,
                                currentUserId = currentUserId,
                                onSaveAsset = { asset -> viewModel.saveAsset(asset) },
                                onDeleteAsset = viewModel::deleteAsset,
                                onCreateVersion = viewModel::createVersionSnapshot,
                                onUpdateProject = viewModel::updateProject,
                                onDeleteProject = viewModel::deleteProject,
                                onCloneCommunityPost = viewModel::cloneCommunityPost,
                                onDeleteCommunityPost = viewModel::deleteCommunityPost,
                                onClonePresetToProject = { name, presetId, key ->
                                    val project = activeProject ?: return@ToolsHubScreen
                                    viewModel.saveBlock(
                                        CustomBlock(
                                            displayName = name,
                                            identifier = "${project.namespace}:$key",
                                            category = "construction",
                                            geometryType = "full_block",
                                            soundType = "stone",
                                            destroyTime = 2.0,
                                            explosionResistance = 10.0,
                                            lightEmission = if (presetId.contains("lantern") || presetId.contains("core")) 12L else 0L,
                                            lightDampening = 15L,
                                            friction = 0.4,
                                            flammable = presetId.contains("planks"),
                                            mapColor = "#2CE574",
                                            textureMode = "all",
                                            textureAllId = presetId,
                                            textureTopId = presetId,
                                            textureBottomId = presetId,
                                            textureSideId = presetId
                                        )
                                    )
                                },
                                onCloneAssetTemplate = viewModel::cloneAssetTemplateToProject,
                                onJumpToBlock = { blockId ->
                                    val target = blocks.firstOrNull { it.id == blockId }
                                    if (target != null) {
                                        editingBlock = target
                                        currentTab = StudioTab.BLOCKS
                                        showBlockEditor = true
                                    }
                                },
                                onRequestAiFix = { issue ->
                                    val extraSnippet = when {
                                        issue.targetAssetId != null -> assets.firstOrNull { it.id == issue.targetAssetId }?.codeContent.orEmpty()
                                        issue.targetBlockId != null -> blocks.firstOrNull { it.id == issue.targetBlockId }?.customJsonOverride.orEmpty()
                                        else -> ""
                                    }
                                    val fixPrompt = buildString {
                                        append("Lỗi: ${issue.title}\n")
                                        append("Chi tiết: ${issue.detail}")
                                        if (extraSnippet.isNotBlank()) {
                                            append("\n\nMã hiện tại:\n$extraSnippet")
                                        }
                                    }
                                    viewModel.requestAiFix("fix", fixPrompt)
                                    currentTab = StudioTab.AI
                                },
                                onAutoFixAchievements = viewModel::autoFixAchievementCompatibility,
                                onGenerateAllRecipes = viewModel::generateRecipesForAllBlocks,
                                onGenerateAutoScript = viewModel::generateAutoEventScriptAsset,
                                onNormalizeNamespaces = viewModel::normalizeAllBlockNamespaces
                            )
                        }
                    }
                }
            }
        }
    }
}
