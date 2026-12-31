package com.example.ui.studio

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.BedrockJsonGenerator
import com.example.core.PixelTextureUtils
import com.example.data.AddonProject
import com.example.data.AiCreatorRepository
import com.example.data.CommunityPost
import com.example.data.CustomBlock
import com.example.data.GeneratedBlockDraft
import com.example.data.GeneratedItemDraft
import com.example.data.LintIssue
import com.example.data.PackStructureCheck
import com.example.data.PixelTexture
import com.example.data.ProjectVersion
import com.example.data.StudioAsset
import com.example.data.StudioRepository
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class BlockReady(val draft: GeneratedBlockDraft) : AiUiState
    data class ItemReady(val draft: GeneratedItemDraft) : AiUiState
    data class TextReady(val text: String, val modeLabel: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(
    private val repository: StudioRepository,
    private val aiRepository: AiCreatorRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    // For jumping from Block Editor -> Texture Studio and linking back automatically
    private val _pendingTextureTargetFace = MutableStateFlow<String?>(null)
    val pendingTextureTargetFace: StateFlow<String?> = _pendingTextureTargetFace.asStateFlow()

    // For jumping from Error Checker -> AI Creator with prefilled mode & prompt
    private val _pendingAiPrompt = MutableStateFlow<Pair<String, String>?>(null)
    val pendingAiPrompt: StateFlow<Pair<String, String>?> = _pendingAiPrompt.asStateFlow()

    val projectsState: StateFlow<UiState<List<AddonProject>>> =
        repository.observeProjects(currentUserId)
            .map<List<AddonProject>, UiState<List<AddonProject>>> { list ->
                if (_selectedProjectId.value == null || list.none { it.id == _selectedProjectId.value }) {
                    _selectedProjectId.value = list.firstOrNull()?.id
                }
                UiState.Success(list)
            }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "observeProjects failed", root)
                emit(UiState.Error(root.message ?: "Không thể tải danh sách dự án."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeProject: StateFlow<AddonProject?> = combine(
        projectsState,
        selectedProjectId
    ) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val blocksState: StateFlow<UiState<List<CustomBlock>>> =
        activeProject.flatMapLatest { project ->
            if (project == null) {
                flowOf<UiState<List<CustomBlock>>>(UiState.Success(emptyList()))
            } else {
                repository.observeBlocks(currentUserId, project.id)
                    .map<List<CustomBlock>, UiState<List<CustomBlock>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(TAG, "observeBlocks failed", root)
                        emit(UiState.Error(root.message ?: "Không thể tải danh sách khối."))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val texturesState: StateFlow<UiState<List<PixelTexture>>> =
        activeProject.flatMapLatest { project ->
            if (project == null) {
                flowOf<UiState<List<PixelTexture>>>(UiState.Success(emptyList()))
            } else {
                repository.observeTextures(currentUserId, project.id)
                    .map<List<PixelTexture>, UiState<List<PixelTexture>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(TAG, "observeTextures failed", root)
                        emit(UiState.Error(root.message ?: "Không thể tải thư viện texture."))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val assetsState: StateFlow<UiState<List<StudioAsset>>> =
        activeProject.flatMapLatest { project ->
            if (project == null) {
                flowOf<UiState<List<StudioAsset>>>(UiState.Success(emptyList()))
            } else {
                repository.observeAssets(currentUserId, project.id)
                    .map<List<StudioAsset>, UiState<List<StudioAsset>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(TAG, "observeAssets failed", root)
                        emit(UiState.Error(root.message ?: "Không thể tải tài nguyên addon."))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val versionsState: StateFlow<UiState<List<ProjectVersion>>> =
        activeProject.flatMapLatest { project ->
            if (project == null) {
                flowOf<UiState<List<ProjectVersion>>>(UiState.Success(emptyList()))
            } else {
                repository.observeVersions(currentUserId, project.id)
                    .map<List<ProjectVersion>, UiState<List<ProjectVersion>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(TAG, "observeVersions failed", root)
                        emit(UiState.Error(root.message ?: "Không thể tải lịch sử phiên bản."))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val communityState: StateFlow<UiState<List<CommunityPost>>> =
        repository.observeCommunityPosts(currentUserId)
            .map<List<CommunityPost>, UiState<List<CommunityPost>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "observeCommunityPosts failed", root)
                emit(UiState.Error(root.message ?: "Không thể tải bài chia sẻ cộng đồng."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val lintIssues: StateFlow<List<LintIssue>> = combine(
        activeProject,
        blocksState,
        texturesState,
        assetsState
    ) { project, blocksUi, texturesUi, assetsUi ->
        val blocks = (blocksUi as? UiState.Success)?.data.orEmpty()
        val textures = (texturesUi as? UiState.Success)?.data.orEmpty()
        val assets = (assetsUi as? UiState.Success)?.data.orEmpty()
        BedrockJsonGenerator.runErrorChecker(project, blocks, textures, assets)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val structureChecks: StateFlow<List<PackStructureCheck>> = combine(
        activeProject,
        blocksState,
        texturesState,
        assetsState,
        versionsState
    ) { project, blocksUi, texturesUi, assetsUi, versionsUi ->
        val blocks = (blocksUi as? UiState.Success)?.data.orEmpty()
        val textures = (texturesUi as? UiState.Success)?.data.orEmpty()
        val assets = (assetsUi as? UiState.Success)?.data.orEmpty()
        val versions = (versionsUi as? UiState.Success)?.data.orEmpty()
        BedrockJsonGenerator.runStructureChecks(project, blocks, textures, assets, versions)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun setPendingTextureFace(face: String?) {
        _pendingTextureTargetFace.value = face
    }

    fun requestAiFix(modeKey: String, prompt: String) {
        _pendingAiPrompt.value = modeKey to prompt
    }

    fun consumePendingAiPrompt() {
        _pendingAiPrompt.value = null
    }

    fun createProject(
        name: String,
        namespace: String,
        description: String,
        packVersion: String = "0.1.0",
        seedStarterBlocks: Boolean = false
    ) {
        viewModelScope.launch {
            val result = repository.createProject(name, namespace, description, packVersion)
            result.onSuccess { newProjectId ->
                _selectedProjectId.value = newProjectId
                val cleanNs = StudioRepository.sanitizeNamespace(namespace)
                if (seedStarterBlocks) {
                    val starterBlock = CustomBlock(
                        displayName = "Đá Ngọc Lục Bảo Cổ",
                        identifier = "$cleanNs:ancient_emerald_stone",
                        category = "construction",
                        geometryType = "full_block",
                        soundType = "stone",
                        destroyTime = 2.8,
                        explosionResistance = 15.0,
                        lightEmission = 6L,
                        lightDampening = 15L,
                        friction = 0.4,
                        flammable = false,
                        mapColor = "#2CE574",
                        textureMode = "all",
                        textureAllId = "preset_emerald_ore",
                        textureTopId = "preset_emerald_ore",
                        textureBottomId = "preset_emerald_ore",
                        textureSideId = "preset_emerald_ore"
                    )
                    repository.saveBlock(newProjectId, starterBlock)
                }
                _statusMessage.value = "Đã tạo dự án \"$name\""
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Không thể tạo dự án."
            }
        }
    }

    fun updateProject(projectId: String, name: String, namespace: String, description: String, packVersion: String) {
        viewModelScope.launch {
            repository.updateProject(projectId, name, namespace, description, packVersion)
                .onSuccess { _statusMessage.value = "Đã cập nhật thông tin dự án." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Cập nhật dự án thất bại." }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onSuccess {
                    if (_selectedProjectId.value == projectId) _selectedProjectId.value = null
                    _statusMessage.value = "Đã xóa dự án."
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Không thể xóa dự án." }
        }
    }

    fun saveBlock(block: CustomBlock, onSaved: (String) -> Unit = {}) {
        val projectId = activeProject.value?.id ?: run {
            _errorMessage.value = "Vui lòng tạo dự án trước khi lưu khối."
            return
        }
        viewModelScope.launch {
            repository.saveBlock(projectId, block)
                .onSuccess { id ->
                    _statusMessage.value = "Đã lưu khối \"${block.displayName}\""
                    onSaved(id)
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Lưu khối thất bại." }
        }
    }

    fun duplicateBlock(block: CustomBlock) {
        val copy = block.copy(
            id = "",
            displayName = "${block.displayName} (Bản sao)".take(60),
            identifier = "${block.identifier}_copy"
        )
        saveBlock(copy)
    }

    fun deleteBlock(blockId: String) {
        val projectId = activeProject.value?.id ?: return
        viewModelScope.launch {
            repository.deleteBlock(projectId, blockId)
                .onSuccess { _statusMessage.value = "Đã xóa khối." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Không thể xóa khối." }
        }
    }

    fun saveTexture(texture: PixelTexture, onSaved: (String) -> Unit = {}) {
        val projectId = activeProject.value?.id ?: run {
            _errorMessage.value = "Vui lòng tạo dự án trước khi lưu texture."
            return
        }
        viewModelScope.launch {
            repository.saveTexture(projectId, texture)
                .onSuccess { id ->
                    _statusMessage.value = "Đã lưu texture \"${texture.name}\""
                    onSaved(id)
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Lưu texture thất bại." }
        }
    }

    fun deleteTexture(textureId: String) {
        val projectId = activeProject.value?.id ?: return
        viewModelScope.launch {
            repository.deleteTexture(projectId, textureId)
                .onSuccess { _statusMessage.value = "Đã xóa texture." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Không thể xóa texture." }
        }
    }

    fun saveAsset(asset: StudioAsset, onSaved: (String) -> Unit = {}) {
        val projectId = activeProject.value?.id ?: run {
            _errorMessage.value = "Vui lòng tạo dự án trước khi lưu tài nguyên."
            return
        }
        viewModelScope.launch {
            repository.saveAsset(projectId, asset)
                .onSuccess { id ->
                    _statusMessage.value = "Đã lưu \"${asset.name}\""
                    onSaved(id)
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Lưu tài nguyên thất bại." }
        }
    }

    fun deleteAsset(assetId: String) {
        val projectId = activeProject.value?.id ?: return
        viewModelScope.launch {
            repository.deleteAsset(projectId, assetId)
                .onSuccess { _statusMessage.value = "Đã xóa tài nguyên." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Không thể xóa tài nguyên." }
        }
    }

    fun createVersionSnapshot(versionLabel: String, notes: String) {
        val project = activeProject.value ?: return
        val blockCount = (blocksState.value as? UiState.Success)?.data?.size ?: 0
        val textureCount = (texturesState.value as? UiState.Success)?.data?.size ?: 0
        val assetCount = (assetsState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            repository.createVersionSnapshot(
                projectId = project.id,
                versionLabel = versionLabel,
                notes = notes,
                blockCount = blockCount,
                textureCount = textureCount,
                assetCount = assetCount
            ).onSuccess {
                _statusMessage.value = "Đã lưu mốc phiên bản $versionLabel"
            }.onFailure {
                _errorMessage.value = it.localizedMessage ?: "Không thể tạo phiên bản."
            }
        }
    }

    fun publishBlockToCommunity(block: CustomBlock, description: String) {
        val textures = (texturesState.value as? UiState.Success)?.data.orEmpty()
        val mainTexId = if (block.textureMode == "per_face") block.textureSideId else block.textureAllId
        val pixels = PixelTextureUtils.resolveTexturePixels(mainTexId, textures)
        val pixelsData = PixelTextureUtils.encodePixels(pixels)
        val jsonSnippet = BedrockJsonGenerator.generateBlockJson(block, textures)
        viewModelScope.launch {
            repository.publishBlockToCommunity(block, pixelsData, jsonSnippet, description)
                .onSuccess { _statusMessage.value = "Đã chia sẻ \"${block.displayName}\" lên Cộng đồng!" }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Không thể chia sẻ lên cộng đồng." }
        }
    }

    fun cloneCommunityPost(post: CommunityPost) {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Hãy tạo một dự án trước khi nhân bản khối."
            return
        }
        viewModelScope.launch {
            val shortKey = StudioRepository.sanitizeKey(post.identifier.substringAfter(":", "shared_block"))
            val texResult = repository.saveTexture(
                project.id,
                PixelTexture(
                    name = "Tex ${post.title}".take(60),
                    textureKey = "${shortKey}_tex",
                    pixelsData = post.pixelsData
                )
            )
            val texId = texResult.getOrNull().orEmpty().ifBlank { "preset_emerald_ore" }
            val block = CustomBlock(
                displayName = post.title.take(60),
                identifier = "${project.namespace}:$shortKey",
                category = post.category,
                geometryType = "full_block",
                soundType = post.soundType,
                destroyTime = post.destroyTime,
                explosionResistance = post.explosionResistance,
                lightEmission = post.lightEmission,
                lightDampening = if (post.lightEmission > 6L) 0L else 15L,
                friction = 0.4,
                flammable = false,
                mapColor = post.mapColor,
                textureMode = "all",
                textureAllId = texId,
                textureTopId = texId,
                textureBottomId = texId,
                textureSideId = texId
            )
            repository.saveBlock(project.id, block)
                .onSuccess { _statusMessage.value = "Đã nhân bản \"${post.title}\" vào dự án!" }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Nhân bản thất bại." }
        }
    }

    fun deleteCommunityPost(postId: String) {
        viewModelScope.launch {
            repository.deleteCommunityPost(postId)
                .onSuccess { _statusMessage.value = "Đã gỡ bài chia sẻ." }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Không thể xóa bài chia sẻ." }
        }
    }

    // ---- AI Creator ----

    fun generateBlockWithAi(prompt: String) {
        val ns = activeProject.value?.namespace ?: "studio"
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            aiRepository.generateBlockDraft(prompt, ns)
                .onSuccess { draft -> _aiState.value = AiUiState.BlockReady(draft) }
                .onFailure { err -> _aiState.value = AiUiState.Error(err.localizedMessage ?: "Lỗi gọi AI.") }
        }
    }

    fun generateItemWithAi(prompt: String) {
        val ns = activeProject.value?.namespace ?: "studio"
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            aiRepository.generateItemDraft(prompt, ns)
                .onSuccess { draft -> _aiState.value = AiUiState.ItemReady(draft) }
                .onFailure { err -> _aiState.value = AiUiState.Error(err.localizedMessage ?: "Lỗi tạo item bằng AI.") }
        }
    }

    fun fixErrorWithAi(errorOrCode: String) {
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            aiRepository.fixErrorStream(errorOrCode) { partial ->
                _aiState.value = AiUiState.Streaming(partial)
            }.onSuccess { full ->
                _aiState.value = AiUiState.TextReady(full, "AI Sửa Lỗi")
            }.onFailure { err ->
                _aiState.value = AiUiState.Error(err.localizedMessage ?: "Lỗi phân tích từ AI.")
            }
        }
    }

    fun generateTextWithAi(prompt: String, modeLabel: String) {
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            aiRepository.generateAddonContentStream(prompt, modeLabel) { partial ->
                _aiState.value = AiUiState.Streaming(partial)
            }.onSuccess { full ->
                _aiState.value = AiUiState.TextReady(full, modeLabel)
            }.onFailure { err ->
                _aiState.value = AiUiState.Error(err.localizedMessage ?: "Lỗi gọi AI.")
            }
        }
    }

    fun saveAiDraftToBlockStudio(draft: GeneratedBlockDraft, onComplete: () -> Unit = {}) {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Hãy tạo một dự án trước khi lưu khối từ AI."
            return
        }
        viewModelScope.launch {
            val pixels = PixelTextureUtils.generateProceduralTexture(
                baseHex = draft.textureBaseColor,
                accentHex = draft.textureAccentColor,
                pattern = draft.texturePattern
            )
            val texKey = StudioRepository.sanitizeKey("${draft.blockKey}_tex")
            val texResult = repository.saveTexture(
                project.id,
                PixelTexture(
                    name = "AI ${draft.displayName}".take(60),
                    textureKey = texKey,
                    pixelsData = PixelTextureUtils.encodePixels(pixels)
                )
            )
            val texId = texResult.getOrNull().orEmpty().ifBlank { "preset_emerald_ore" }
            val block = CustomBlock(
                displayName = draft.displayName,
                identifier = "${project.namespace}:${draft.blockKey}",
                category = draft.category,
                geometryType = draft.geometryType,
                soundType = draft.soundType,
                destroyTime = draft.destroyTime,
                explosionResistance = draft.explosionResistance,
                lightEmission = draft.lightEmission.toLong(),
                lightDampening = draft.lightDampening.toLong(),
                friction = draft.friction,
                flammable = draft.flammable,
                mapColor = draft.mapColor,
                textureMode = "all",
                textureAllId = texId,
                textureTopId = texId,
                textureBottomId = texId,
                textureSideId = texId
            )
            repository.saveBlock(project.id, block)
                .onSuccess {
                    _statusMessage.value = "Đã lưu khối AI \"${draft.displayName}\" kèm texture 16×16!"
                    onComplete()
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Không thể lưu khối AI." }
        }
    }

    fun saveAiItemToStudio(draft: GeneratedItemDraft, onComplete: () -> Unit = {}) {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Hãy tạo một dự án trước khi lưu vật phẩm từ AI."
            return
        }
        val asset = StudioAsset(
            assetType = "item",
            name = draft.displayName.take(60),
            identifier = "${project.namespace}:${draft.itemKey}",
            summary = draft.explanation.take(160),
            codeContent = draft.jsonContent
        )
        saveAsset(asset) {
            _statusMessage.value = "Đã lưu vật phẩm AI \"${draft.displayName}\" vào Item Studio!"
            onComplete()
        }
    }

    fun saveAiCodeAsAsset(name: String, assetType: String, rawContent: String, onComplete: () -> Unit = {}) {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Hãy tạo một dự án trước khi lưu mã AI."
            return
        }
        val cleanCode = extractCodeBlock(rawContent)
        val safeKey = StudioRepository.sanitizeKey(name)
        val asset = StudioAsset(
            assetType = assetType,
            name = name.take(60),
            identifier = "${project.namespace}:$safeKey",
            summary = "Tạo bởi AI Creator (Bedrock 1.26.x)",
            codeContent = cleanCode
        )
        saveAsset(asset) {
            _statusMessage.value = "Đã lưu mã AI vào mục ${com.example.data.AssetType.fromKey(assetType).shortVi}!"
            onComplete()
        }
    }

    fun cloneAssetTemplateToProject(type: String, name: String, shortKey: String, summary: String) {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Hãy tạo dự án trước khi thêm mẫu."
            return
        }
        val safeKey = StudioRepository.sanitizeKey(shortKey)
        val asset = StudioAsset(
            assetType = type,
            name = name.take(60),
            identifier = "${project.namespace}:$safeKey",
            summary = summary.take(160),
            codeContent = BedrockJsonGenerator.defaultAssetTemplate(type, project.namespace, safeKey)
        )
        saveAsset(asset) {
            _statusMessage.value = "Đã thêm mẫu \"$name\" vào dự án!"
        }
    }

    // ---- Phase 8 Automation Tools ----

    fun generateRecipesForAllBlocks() {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Chưa có dự án đang mở."
            return
        }
        val blocks = (blocksState.value as? UiState.Success)?.data.orEmpty()
        if (blocks.isEmpty()) {
            _errorMessage.value = "Dự án chưa có khối nào để sinh công thức."
            return
        }
        val existingIds = (assetsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.assetType == "recipe" }
            .map { it.identifier }
            .toSet()

        val targets = blocks.filter { b ->
            val shortKey = b.identifier.substringAfter(":", "block")
            "${project.namespace}:${shortKey}_recipe" !in existingIds
        }
        if (targets.isEmpty()) {
            _statusMessage.value = "Tất cả ${blocks.size} khối đã có công thức chế tạo!"
            return
        }

        viewModelScope.launch {
            var created = 0
            targets.forEach { block ->
                val shortKey = block.identifier.substringAfter(":", "block")
                val recipe = StudioAsset(
                    assetType = "recipe",
                    name = "CT ${block.displayName}".take(60),
                    identifier = "${project.namespace}:${shortKey}_recipe",
                    summary = "Công thức tự động cho ${block.identifier}",
                    codeContent = BedrockJsonGenerator.generateShapedRecipeForBlock(block, project.namespace)
                )
                repository.saveAsset(project.id, recipe).onSuccess { created++ }
            }
            _statusMessage.value = "Đã tạo tự động $created công thức chế tạo!"
        }
    }

    fun generateAutoEventScriptAsset() {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Chưa có dự án đang mở."
            return
        }
        val blocks = (blocksState.value as? UiState.Success)?.data.orEmpty()
        val script = StudioAsset(
            assetType = "script",
            name = "Script sự kiện ${project.namespace}".take(60),
            identifier = "${project.namespace}:studio_events",
            summary = "Bắt sự kiện đặt/phá block tự động (@minecraft/server)",
            codeContent = BedrockJsonGenerator.generateAutoEventScript(project, blocks)
        )
        saveAsset(script) {
            _statusMessage.value = "Đã tạo script sự kiện tự động cho ${blocks.size} khối!"
        }
    }

    fun normalizeAllBlockNamespaces() {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Chưa có dự án đang mở."
            return
        }
        val blocks = (blocksState.value as? UiState.Success)?.data.orEmpty()
        val mismatches = blocks.filter { !it.identifier.startsWith("${project.namespace}:") }
        if (mismatches.isEmpty()) {
            _statusMessage.value = "Tất cả khối đều đã chuẩn namespace '${project.namespace}'."
            return
        }
        viewModelScope.launch {
            var updated = 0
            mismatches.forEach { block ->
                val shortKey = StudioRepository.sanitizeKey(block.identifier.substringAfter(":", block.identifier))
                repository.saveBlock(project.id, block.copy(identifier = "${project.namespace}:$shortKey"))
                    .onSuccess { updated++ }
            }
            _statusMessage.value = "Đã chuẩn hóa namespace cho $updated khối!"
        }
    }

    fun autoFixAchievementCompatibility() {
        val project = activeProject.value ?: run {
            _errorMessage.value = "Chưa có dự án đang mở."
            return
        }
        val blocks = (blocksState.value as? UiState.Success)?.data.orEmpty()
        val assets = (assetsState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            var fixedCount = 0
            blocks.filter { it.customJsonOverride.isNotBlank() }.forEach { block ->
                val cleaned = BedrockJsonGenerator.sanitizeForAchievements(block.customJsonOverride, isScript = false)
                if (cleaned != block.customJsonOverride) {
                    repository.saveBlock(project.id, block.copy(customJsonOverride = cleaned))
                        .onSuccess { fixedCount++ }
                }
            }
            assets.forEach { asset ->
                val cleaned = BedrockJsonGenerator.sanitizeForAchievements(
                    asset.codeContent,
                    isScript = asset.assetType == "script"
                )
                if (cleaned != asset.codeContent) {
                    repository.saveAsset(project.id, asset.copy(codeContent = cleaned))
                        .onSuccess { fixedCount++ }
                }
            }
            _statusMessage.value = if (fixedCount > 0) {
                "Đã chuẩn hóa thích ứng thành tựu cho $fixedCount tệp JSON/Script!"
            } else {
                "Toàn bộ mod đã đạt chuẩn thích ứng thành tựu (không Experiments / Beta APIs)!"
            }
        }
    }

    private fun extractCodeBlock(raw: String): String {
        val regex = Regex("```[a-zA-Z]*\\s*\\n([\\s\\S]*?)```")
        val match = regex.find(raw)
        return (match?.groupValues?.getOrNull(1) ?: raw).trim()
    }

    fun resetAiState() {
        _aiState.value = AiUiState.Idle
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "StudioViewModel"
    }
}
