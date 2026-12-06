package dev.missioncontrol.app.history

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingJson
import dev.missioncontrol.app.briefing.BriefingValidation
import dev.missioncontrol.app.briefing.BriefingValidator
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.Base64

/** One History row: enough to list a Briefing without opening it. */
data class BriefingSummary(val id: String, val question: String, val createdAt: String, val isSample: Boolean)

/** Saved Briefings (History). Implementations are blocking; call them off the main thread. */
interface BriefingStore {
    @Throws(IOException::class)
    fun save(briefing: Briefing)

    /** Newest first. */
    fun list(): List<BriefingSummary>

    fun load(id: String): Briefing?

    @Throws(IOException::class)
    fun delete(id: String)
}

/**
 * One JSON file per Briefing in [directory], in the contract's shape. Files are read back through
 * [BriefingValidator], so a damaged or outdated file is skipped instead of breaking History.
 */
class FileBriefingStore(private val directory: File) : BriefingStore {

    override fun save(briefing: Briefing) {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Can't create $directory")
        val target = fileFor(briefing.id)
        val temp = File(directory, "${target.name}.tmp")
        temp.writeText(BriefingJson.encode(briefing))
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("Can't write ${target.name}")
        }
    }

    override fun list(): List<BriefingSummary> =
        (directory.listFiles { f -> f.isFile && f.name.endsWith(SUFFIX) } ?: emptyArray())
            .mapNotNull(::read)
            .sortedByDescending { instantOf(it.createdAt) }
            .map { BriefingSummary(it.id, it.question, it.createdAt, it.isSample) }

    override fun load(id: String): Briefing? = read(fileFor(id))?.takeIf { it.id == id }

    override fun delete(id: String) {
        val file = fileFor(id)
        if (file.exists() && !file.delete()) throw IOException("Can't delete ${file.name}")
    }

    private fun read(file: File): Briefing? {
        if (!file.isFile) return null
        val text = try { file.readText() } catch (e: IOException) { return null }
        return (BriefingValidator.validate(text) as? BriefingValidation.Valid)?.briefing
    }

    /** File names are the id in URL-safe Base64, so no id can contain a path separator. */
    private fun fileFor(id: String): File =
        File(directory, Base64.getUrlEncoder().withoutPadding().encodeToString(id.toByteArray()) + SUFFIX)

    private fun instantOf(text: String): Instant = try { Instant.parse(text) } catch (e: Exception) { Instant.EPOCH }

    private companion object {
        const val SUFFIX = ".json"
    }
}
