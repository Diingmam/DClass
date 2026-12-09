package com.diing.helper.data.repo

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.diing.helper.data.db.AlbumSectionEntity
import com.diing.helper.data.db.AppDatabase
import com.diing.helper.data.db.DocFileEntity
import com.diing.helper.data.db.FileSectionEntity
import com.diing.helper.data.db.PhotoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MaterialRepo(private val context: Context, private val db: AppDatabase) {

    private val dao = db.materialDao()
    private val mediaRoot = File(context.filesDir, "media")
    private val photosDir = File(mediaRoot, "photos")
    private val docsDir = File(mediaRoot, "files")

    init {
        photosDir.mkdirs()
        docsDir.mkdirs()
    }

    fun photoFile(fileName: String): File = File(photosDir, fileName)

    fun docFile(fileName: String): File = File(docsDir, fileName)

    val mediaDir: File get() = mediaRoot

    // ---------------- 相册 ----------------

    fun albumSections(): Flow<List<AlbumSectionEntity>> = dao.observeAlbumSections()

    fun photos(sectionId: String): Flow<List<PhotoEntity>> = dao.observePhotos(sectionId)

    fun allPhotos(): Flow<List<PhotoEntity>> = dao.observeAllPhotos()

    suspend fun getAlbumSectionsNow(): List<AlbumSectionEntity> = dao.getAlbumSections()

    suspend fun getPhotosNow(sectionId: String): List<PhotoEntity> = dao.getPhotos(sectionId)

    suspend fun getPhoto(id: String): PhotoEntity? = dao.getPhoto(id)

    suspend fun createAlbumSection(name: String): AlbumSectionEntity {
        val sections = dao.getAlbumSections()
        val section = AlbumSectionEntity(
            id = UUID.randomUUID().toString(),
            name = name,
            coverFile = null,
            orderIndex = (sections.maxOfOrNull { it.orderIndex } ?: -1) + 1
        )
        dao.upsertAlbumSection(section)
        return section
    }

    suspend fun renameAlbumSection(id: String, name: String) {
        val s = dao.getAlbumSection(id) ?: return
        dao.upsertAlbumSection(s.copy(name = name))
    }

    suspend fun deleteAlbumSection(id: String, moveToSectionId: String?) {
        val photos = dao.getPhotos(id)
        if (moveToSectionId != null) {
            val target = dao.getAlbumSection(moveToSectionId)
            photos.forEach { dao.upsertPhoto(it.copy(sectionId = moveToSectionId)) }
            if (target != null && target.coverFile == null && photos.isNotEmpty()) {
                dao.upsertAlbumSection(target.copy(coverFile = photos.first().fileName))
            }
        } else {
            photos.forEach {
                photoFile(it.fileName).delete()
                dao.deletePhoto(it.id)
            }
        }
        dao.deleteAlbumSection(id)
    }

    suspend fun addPhoto(sectionId: String, uri: Uri): PhotoEntity = withContext(Dispatchers.IO) {
        val fileName = "${UUID.randomUUID()}.jpg"
        val target = photoFile(fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("无法读取所选图片")
        val photo = PhotoEntity(
            id = UUID.randomUUID().toString(),
            sectionId = sectionId,
            fileName = fileName,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertPhoto(photo)
        val section = dao.getAlbumSection(sectionId)
        if (section != null && section.coverFile == null) {
            dao.upsertAlbumSection(section.copy(coverFile = fileName))
        }
        photo
    }

    suspend fun addPhotoFromFile(sectionId: String, file: File): PhotoEntity = withContext(Dispatchers.IO) {
        val fileName = "${UUID.randomUUID()}.jpg"
        val target = photoFile(fileName)
        file.copyTo(target, overwrite = true)
        file.delete()
        val photo = PhotoEntity(
            id = UUID.randomUUID().toString(),
            sectionId = sectionId,
            fileName = fileName,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertPhoto(photo)
        val section = dao.getAlbumSection(sectionId)
        if (section != null && section.coverFile == null) {
            dao.upsertAlbumSection(section.copy(coverFile = fileName))
        }
        photo
    }

    suspend fun deletePhoto(id: String) {
        val photo = dao.getPhoto(id) ?: return
        photoFile(photo.fileName).delete()
        dao.deletePhoto(id)
    }

    suspend fun movePhoto(id: String, targetSectionId: String) {
        val photo = dao.getPhoto(id) ?: return
        dao.upsertPhoto(photo.copy(sectionId = targetSectionId))
    }

    // ---------------- 文件 ----------------

    fun fileSections(): Flow<List<FileSectionEntity>> = dao.observeFileSections()

    fun docs(sectionId: String): Flow<List<DocFileEntity>> = dao.observeDocs(sectionId)

    fun allDocs(): Flow<List<DocFileEntity>> = dao.observeAllDocs()

    suspend fun getFileSectionsNow(): List<FileSectionEntity> = dao.getFileSections()

    suspend fun getDocsNow(sectionId: String): List<DocFileEntity> = dao.getDocs(sectionId)

    suspend fun getDoc(id: String): DocFileEntity? = dao.getDoc(id)

    suspend fun createFileSection(name: String): FileSectionEntity {
        val sections = dao.getFileSections()
        val section = FileSectionEntity(
            id = UUID.randomUUID().toString(),
            name = name,
            orderIndex = (sections.maxOfOrNull { it.orderIndex } ?: -1) + 1
        )
        dao.upsertFileSection(section)
        return section
    }

    suspend fun renameFileSection(id: String, name: String) {
        val s = dao.getFileSection(id) ?: return
        dao.upsertFileSection(s.copy(name = name))
    }

    suspend fun deleteFileSection(id: String, moveToSectionId: String?) {
        val docs = dao.getDocs(id)
        if (moveToSectionId != null) {
            docs.forEach { dao.upsertDoc(it.copy(sectionId = moveToSectionId)) }
        } else {
            docs.forEach {
                docFile(it.fileName).delete()
                dao.deleteDoc(it.id)
            }
        }
        dao.deleteFileSection(id)
    }

    suspend fun importDoc(uri: Uri, sectionId: String, displayName: String?): DocFileEntity =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val originalName = queryDisplayName(uri) ?: "未命名文件"
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            val ext = originalName.substringAfterLast('.', "")
            val fileName = if (ext.isNotEmpty()) "${UUID.randomUUID()}.$ext" else UUID.randomUUID().toString()
            val target = docFile(fileName)
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("无法读取所选文件")
            val doc = DocFileEntity(
                id = UUID.randomUUID().toString(),
                sectionId = sectionId,
                originalName = originalName,
                displayName = displayName?.takeIf { it.isNotBlank() } ?: originalName,
                fileName = fileName,
                sizeBytes = target.length(),
                mimeType = mime,
                source = "local",
                createdAt = System.currentTimeMillis()
            )
            dao.upsertDoc(doc)
            doc
        }

    suspend fun renameDoc(id: String, displayName: String) {
        val doc = dao.getDoc(id) ?: return
        dao.upsertDoc(doc.copy(displayName = displayName))
    }

    suspend fun moveDoc(id: String, targetSectionId: String) {
        val doc = dao.getDoc(id) ?: return
        dao.upsertDoc(doc.copy(sectionId = targetSectionId))
    }

    suspend fun deleteDoc(id: String) {
        val doc = dao.getDoc(id) ?: return
        docFile(doc.fileName).delete()
        dao.deleteDoc(id)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()
    }

    suspend fun clearAll() {
        dao.clearPhotos()
        dao.clearDocs()
        dao.clearAlbumSections()
        dao.clearFileSections()
    }
}
