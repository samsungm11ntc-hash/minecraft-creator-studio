package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Vui lòng đăng nhập Google trước khi truy cập dữ liệu.")

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, operation, path)
        }
        throw error
    }

    // ---- Projects ----

    fun observeProjects(userId: String): Flow<List<AddonProject>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AddonProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun createProject(
        name: String,
        namespace: String,
        description: String,
        packVersion: String = "0.1.0",
        targetVersion: String = "1.26.0"
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanNs = sanitizeNamespace(namespace)
            require(cleanName.isNotEmpty()) { "Tên dự án không được để trống." }
            require(cleanNs.length in 2..32) { "Namespace phải từ 2–32 ký tự chữ thường/số/gạch dưới." }

            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "namespace" to cleanNs,
                "description" to description.trim().take(300),
                "targetVersion" to targetVersion.trim().take(20).ifEmpty { "1.26.0" },
                "packVersion" to packVersion.trim().take(20).ifEmpty { "0.1.0" },
                "status" to "active",
                "authorName" to auth.currentUser?.displayName?.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        projectId: String,
        name: String,
        namespace: String,
        description: String,
        packVersion: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to name.trim().take(80),
                    "namespace" to sanitizeNamespace(namespace),
                    "description" to description.trim().take(300),
                    "packVersion" to packVersion.trim().take(20).ifEmpty { "0.1.0" },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Blocks (Block Studio) ----

    fun observeBlocks(userId: String, projectId: String): Flow<List<CustomBlock>> = flow {
        val path = "users/$userId/projects/$projectId/blocks"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("blocks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CustomBlock::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveBlock(projectId: String, block: CustomBlock): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/blocks"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Thiếu mã dự án." }
            val cleanName = block.displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Vui lòng nhập tên hiển thị cho khối." }
            val cleanIdentifier = sanitizeIdentifier(block.identifier)
            require(cleanIdentifier.matches(Regex("^[a-z0-9_]+:[a-z0-9_]+$"))) {
                "Định danh phải có dạng namespace:ten_khoi (chữ thường, số, gạch dưới)."
            }

            val colRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("blocks")
            val isNew = block.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(block.id)
            docPath = docRef.path

            val safeMapColor = if (block.mapColor.matches(Regex("^#[0-9A-Fa-f]{6}$"))) {
                block.mapColor.uppercase()
            } else "#2CE574"

            val mutableFields = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "identifier" to cleanIdentifier,
                "category" to BlockCategory.fromKey(block.category).key,
                "geometryType" to BlockGeometry.fromKey(block.geometryType).key,
                "soundType" to BlockSound.fromKey(block.soundType).key,
                "destroyTime" to block.destroyTime.coerceIn(0.0, 100.0),
                "explosionResistance" to block.explosionResistance.coerceIn(0.0, 2000.0),
                "lightEmission" to block.lightEmission.coerceIn(0L, 15L),
                "lightDampening" to block.lightDampening.coerceIn(0L, 15L),
                "friction" to block.friction.coerceIn(0.0, 1.0),
                "flammable" to block.flammable,
                "mapColor" to safeMapColor,
                "textureMode" to (if (block.textureMode == "per_face") "per_face" else "all"),
                "textureAllId" to block.textureAllId.take(128),
                "textureTopId" to block.textureTopId.take(128),
                "textureBottomId" to block.textureBottomId.take(128),
                "textureSideId" to block.textureSideId.take(128),
                "customJsonOverride" to block.customJsonOverride.take(8000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            if (isNew) {
                mutableFields["userId"] = uid
                mutableFields["projectId"] = projectId
                mutableFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(mutableFields).await()
            } else {
                docRef.update(mutableFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (block.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBlock(projectId: String, blockId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/blocks/$blockId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("blocks").document(blockId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Textures (Texture Studio) ----

    fun observeTextures(userId: String, projectId: String): Flow<List<PixelTexture>> = flow {
        val path = "users/$userId/projects/$projectId/textures"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("textures")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PixelTexture::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveTexture(projectId: String, texture: PixelTexture): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/textures"
        return try {
            val uid = requireUserId()
            val cleanName = texture.name.trim().take(60).ifEmpty { "Texture mới" }
            val cleanKey = sanitizeKey(texture.textureKey)
            require(cleanKey.matches(Regex("^[a-z0-9_]+$"))) {
                "Khóa texture chỉ được gồm chữ thường, số và dấu gạch dưới."
            }
            require(texture.pixelsData.isNotEmpty() && texture.pixelsData.length <= 2200) {
                "Dữ liệu ảnh pixel không hợp lệ."
            }

            val colRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("textures")
            val isNew = texture.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(texture.id)
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "textureKey" to cleanKey,
                "pixelsData" to texture.pixelsData,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                payload["userId"] = uid
                payload["projectId"] = projectId
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (texture.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTexture(projectId: String, textureId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/textures/$textureId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("textures").document(textureId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Assets (Item, Mob, Recipe, World, Script, JSON) ----

    fun observeAssets(userId: String, projectId: String): Flow<List<StudioAsset>> = flow {
        val path = "users/$userId/projects/$projectId/assets"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("assets")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudioAsset::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveAsset(projectId: String, asset: StudioAsset): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/assets"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("assets")
            val isNew = asset.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(asset.id)
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "assetType" to AssetType.fromKey(asset.assetType).key,
                "name" to asset.name.trim().take(80).ifEmpty { "Tài nguyên mới" },
                "identifier" to asset.identifier.trim().take(80).ifEmpty { "studio:asset" },
                "summary" to asset.summary.trim().take(240),
                "codeContent" to asset.codeContent.take(12000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                payload["userId"] = uid
                payload["projectId"] = projectId
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (asset.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAsset(projectId: String, assetId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/assets/$assetId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("assets").document(assetId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- Project Versions ----

    fun observeVersions(userId: String, projectId: String): Flow<List<ProjectVersion>> = flow {
        val path = "users/$userId/projects/$projectId/versions"
        emitAll(
            db.collection("users").document(userId)
                .collection("projects").document(projectId)
                .collection("versions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ProjectVersion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun createVersionSnapshot(
        projectId: String,
        versionLabel: String,
        notes: String,
        blockCount: Int,
        textureCount: Int,
        assetCount: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/versions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("versions").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "projectId" to projectId,
                    "versionLabel" to versionLabel.trim().take(30).ifEmpty { "0.1.0" },
                    "notes" to notes.trim().take(400),
                    "blockCount" to blockCount.toLong().coerceIn(0L, 10000L),
                    "textureCount" to textureCount.toLong().coerceIn(0L, 10000L),
                    "assetCount" to assetCount.toLong().coerceIn(0L, 10000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // ---- Community (Public Blueprints) ----

    fun observeCommunityPosts(userId: String): Flow<List<CommunityPost>> = flow {
        val path = "community_posts"
        emitAll(
            db.collection("community_posts")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun publishBlockToCommunity(
        block: CustomBlock,
        pixelsData: String,
        jsonSnippet: String,
        description: String
    ): Result<Unit> {
        var docPath = "community_posts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("community_posts").document()
            docPath = docRef.path
            val authorName = auth.currentUser?.displayName?.trim()?.take(60)
                ?.takeIf { it.isNotEmpty() } ?: "Nhà sáng tạo"
            val safeMapColor = if (block.mapColor.matches(Regex("^#[0-9A-Fa-f]{6}$"))) {
                block.mapColor.uppercase()
            } else "#2CE574"
            docRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to authorName,
                    "visibility" to "public",
                    "title" to block.displayName.trim().take(80).ifEmpty { "Khối tùy chỉnh" },
                    "description" to description.trim().take(300),
                    "identifier" to sanitizeIdentifier(block.identifier),
                    "category" to BlockCategory.fromKey(block.category).key,
                    "destroyTime" to block.destroyTime.coerceIn(0.0, 100.0),
                    "explosionResistance" to block.explosionResistance.coerceIn(0.0, 2000.0),
                    "lightEmission" to block.lightEmission.coerceIn(0L, 15L),
                    "soundType" to BlockSound.fromKey(block.soundType).key,
                    "mapColor" to safeMapColor,
                    "pixelsData" to pixelsData.take(2200),
                    "jsonSnippet" to jsonSnippet.take(8000),
                    "targetVersion" to "1.26.0",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCommunityPost(postId: String): Result<Unit> {
        var docPath = "community_posts/$postId"
        return try {
            requireUserId()
            val docRef = db.collection("community_posts").document(postId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        fun sanitizeNamespace(raw: String): String =
            raw.lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .trim('_')
                .take(32)
                .ifEmpty { "studio" }

        fun sanitizeKey(raw: String): String =
            raw.lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .trim('_')
                .take(64)
                .ifEmpty { "custom_tex" }

        fun sanitizeIdentifier(raw: String): String {
            val parts = raw.split(":")
            val ns = sanitizeNamespace(parts.getOrElse(0) { "studio" })
            val name = sanitizeKey(parts.getOrElse(1) { "custom_block" })
            return "$ns:$name"
        }
    }
}
