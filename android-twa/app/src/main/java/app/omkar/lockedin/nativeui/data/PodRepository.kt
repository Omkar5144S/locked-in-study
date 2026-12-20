package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PeerPodDao
import app.omkar.lockedin.data.db.PeerPodEntity
import app.omkar.lockedin.data.db.PodCheckInEntity
import app.omkar.lockedin.data.db.PodMembershipEntity
import java.util.UUID
import kotlin.random.Random

/**
 * Milestone F1: Peer Study Pods 2.0 repository.
 * Local-first async check-in groups (3-5 members). Dedupes one check-in per (pod, user, dateKey).
 */
class PodRepository(
    private val dao: PeerPodDao,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val onSyncCheckIn: suspend (PodCheckInEntity) -> Unit = {}
) {
    data class PodSummary(
        val pod: PeerPodEntity,
        val members: List<PodMembershipEntity>,
        val recentCheckIns: List<PodCheckInEntity>
    )

    suspend fun createPod(
        name: String,
        creatorUserId: String,
        creatorDisplayName: String
    ): PeerPodEntity {
        val cleanName = name.trim().ifBlank { "Study Pod" }.take(40)
        val ts = nowMs()
        val pod = PeerPodEntity(
            id = "pod_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            code = generateCode(),
            createdByUserId = creatorUserId,
            createdAt = ts,
            active = true
        )
        dao.upsertPod(pod)
        dao.upsertMembership(
            PodMembershipEntity(
                podId = pod.id,
                userId = creatorUserId,
                displayName = creatorDisplayName.ifBlank { "You" }.take(28),
                joinedAt = ts
            )
        )
        return pod
    }

    suspend fun joinPodByCode(
        code: String,
        userId: String,
        displayName: String
    ): Result<PeerPodEntity> {
        val cleanCode = code.trim().uppercase()
        val pod = dao.findByCode(cleanCode)
            ?: return Result.failure(IllegalArgumentException("Pod code not found"))
        val members = dao.listMembers(pod.id)
        if (members.none { it.userId == userId } && members.size >= MAX_MEMBERS) {
            return Result.failure(IllegalStateException("Pod is full (max $MAX_MEMBERS members)"))
        }
        dao.upsertMembership(
            PodMembershipEntity(
                podId = pod.id,
                userId = userId,
                displayName = displayName.ifBlank { "Student" }.take(28),
                joinedAt = nowMs()
            )
        )
        return Result.success(pod)
    }

    suspend fun listMyPods(userId: String): List<PeerPodEntity> {
        val myPodIds = dao.listMembershipsForUser(userId).map { it.podId }.toSet()
        return dao.listActivePods().filter { it.id in myPodIds }
    }

    suspend fun getPodSummary(podId: String, days: Int = 7): PodSummary? {
        val pod = dao.findById(podId) ?: return null
        val members = dao.listMembers(podId)
        val checkIns = getRecentCheckIns(podId, days)
        return PodSummary(pod, members, checkIns)
    }

    suspend fun addCheckIn(
        podId: String,
        userId: String,
        dateKey: String,
        minutes: Int,
        questionsCount: Int
    ): PodCheckInEntity {
        val existing = dao.findCheckIn(podId, userId, dateKey)
        val entity = if (existing != null) {
            existing.copy(
                minutes = minutes.coerceAtLeast(0),
                questionsCount = questionsCount.coerceAtLeast(0),
                timestampMs = nowMs()
            )
        } else {
            PodCheckInEntity(
                id = "${podId}_${userId}_$dateKey",
                podId = podId,
                userId = userId,
                dateKey = dateKey,
                minutes = minutes.coerceAtLeast(0),
                questionsCount = questionsCount.coerceAtLeast(0),
                timestampMs = nowMs()
            )
        }
        dao.upsertCheckIn(entity)
        runCatching { onSyncCheckIn(entity) }
        return entity
    }

    suspend fun getRecentCheckIns(podId: String, days: Int = 7): List<PodCheckInEntity> {
        val sinceMs = nowMs() - days.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
        return dao.getRecentCheckIns(podId, sinceMs)
    }

    suspend fun leavePod(podId: String, userId: String) {
        dao.removeMembership(podId, userId)
    }

    companion object {
        const val MAX_MEMBERS = 5
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateCode(random: Random = Random.Default): String =
            (1..6).map { CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)] }.joinToString("")
    }
}
