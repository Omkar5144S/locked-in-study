package app.omkar.lockedin.nativeui.ui.rooms

import app.omkar.lockedin.nativeui.data.PetAccessory
import app.omkar.lockedin.nativeui.data.StudyPetId

/**
 * Companion presence shared with study-room peers (R5).
 *
 * Peers render the same procedural pet they own, so nothing but the enum names travels over the
 * wire — no image uploads, no Firebase Storage, no per-peer assets.
 */
internal object RoomPetPresence {
    const val MAX_ACCESSORY_FIELD_LENGTH = 200

    fun encodePetId(petId: StudyPetId): String = petId.name

    fun encodeAccessories(accessories: Set<PetAccessory>): String = accessories
        .map { it.name }
        .sorted()
        .joinToString(",")
        .take(MAX_ACCESSORY_FIELD_LENGTH)

    /** Unknown or missing values degrade to the starter fox so a peer card always renders. */
    fun decodePetId(raw: String): StudyPetId {
        val clean = raw.trim()
        if (clean.isEmpty()) return StudyPetId.EMBER_FOX
        return StudyPetId.entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            ?: StudyPetId.EMBER_FOX
    }

    fun decodeAccessories(raw: String): Set<PetAccessory> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { name ->
                PetAccessory.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            }
            .toSet()
    }
}

internal fun decodePetId(raw: String): StudyPetId = RoomPetPresence.decodePetId(raw)

internal fun decodePetAccessories(raw: String): Set<PetAccessory> =
    RoomPetPresence.decodeAccessories(raw)
