package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.PeerPodDao
import app.omkar.lockedin.data.db.PeerPodEntity
import app.omkar.lockedin.data.db.PodCheckInEntity
import app.omkar.lockedin.data.db.PodMembershipEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PodRepositoryTest {

    private class FakePodDao : PeerPodDao {
        val pods = linkedMapOf<String, PeerPodEntity>()
        val memberships = mutableListOf<PodMembershipEntity>()
        val checkIns = linkedMapOf<String, PodCheckInEntity>()

        override suspend fun upsertPod(pod: PeerPodEntity) {
            pods[pod.id] = pod
        }

        override suspend fun listActivePods(): List<PeerPodEntity> =
            pods.values.filter { it.active }.sortedByDescending { it.createdAt }

        override suspend fun findByCode(code: String): PeerPodEntity? =
            pods.values.firstOrNull { it.code == code && it.active }

        override suspend fun findById(id: String): PeerPodEntity? = pods[id]

        override suspend fun upsertMembership(membership: PodMembershipEntity) {
            memberships.removeAll { it.podId == membership.podId && it.userId == membership.userId }
            memberships.add(membership)
        }

        override suspend fun listMembers(podId: String): List<PodMembershipEntity> =
            memberships.filter { it.podId == podId }

        override suspend fun listMembershipsForUser(userId: String): List<PodMembershipEntity> =
            memberships.filter { it.userId == userId }

        override suspend fun removeMembership(podId: String, userId: String) {
            memberships.removeAll { it.podId == podId && it.userId == userId }
        }

        override suspend fun upsertCheckIn(checkIn: PodCheckInEntity) {
            checkIns[checkIn.id] = checkIn
        }

        override suspend fun getRecentCheckIns(podId: String, sinceMs: Long): List<PodCheckInEntity> =
            checkIns.values.filter { it.podId == podId && it.timestampMs >= sinceMs }

        override suspend fun findCheckIn(podId: String, userId: String, dateKey: String): PodCheckInEntity? =
            checkIns.values.firstOrNull { it.podId == podId && it.userId == userId && it.dateKey == dateKey }

        override suspend fun listAllPods(): List<PeerPodEntity> = pods.values.toList()
        override suspend fun upsertPods(pods: List<PeerPodEntity>) { pods.forEach { this.pods[it.id] = it } }
        override suspend fun clearPods() { pods.clear() }
        override suspend fun listAllMemberships(): List<PodMembershipEntity> = memberships.toList()
        override suspend fun upsertMemberships(memberships: List<PodMembershipEntity>) {
            memberships.forEach { upsertMembership(it) }
        }
        override suspend fun clearMemberships() { memberships.clear() }
        override suspend fun listAllCheckIns(): List<PodCheckInEntity> = checkIns.values.toList()
        override suspend fun upsertCheckIns(checkIns: List<PodCheckInEntity>) {
            checkIns.forEach { this.checkIns[it.id] = it }
        }
        override suspend fun clearCheckIns() { checkIns.clear() }
        override suspend fun softDeletePodById(id: String, deletedAtHlc: String) {
            pods[id]?.let { pods[id] = it.copy(deletedAtHlc = deletedAtHlc) }
        }
        override suspend fun purgePodTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int {
            val keys = pods.values.filter { it.deletedAtHlc != null && it.deletedAtHlc!! < cutoffHlc && it.deletedAtHlc!! <= confirmedSyncHlc }.map { it.id }
            keys.forEach { pods.remove(it) }
            return keys.size
        }
        override suspend fun softDeleteCheckInById(id: String, deletedAtHlc: String) {
            checkIns[id]?.let { checkIns[id] = it.copy(deletedAtHlc = deletedAtHlc) }
        }
        override suspend fun purgeCheckInTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int {
            val keys = checkIns.values.filter { it.deletedAtHlc != null && it.deletedAtHlc!! < cutoffHlc && it.deletedAtHlc!! <= confirmedSyncHlc }.map { it.id }
            keys.forEach { checkIns.remove(it) }
            return keys.size
        }
    }

    @Test
    fun createJoinLeaveAndCheckInDedup() = runBlocking {
        val dao = FakePodDao()
        var syncedCount = 0
        val repo = PodRepository(dao, nowMs = { 1_700_000_000_000L }) { syncedCount++ }

        val pod = repo.createPod("JEE Warriors", "u1", "Omkar")
        assertEquals(6, pod.code.length)
        assertEquals(1, repo.listMyPods("u1").size)

        val joinRes = repo.joinPodByCode(pod.code.lowercase(), "u2", "Aarav")
        assertTrue(joinRes.isSuccess)
        assertEquals(2, repo.getPodSummary(pod.id)?.members?.size)

        repo.addCheckIn(pod.id, "u1", "2026-12-20", minutes = 90, questionsCount = 20)
        repo.addCheckIn(pod.id, "u1", "2026-12-20", minutes = 120, questionsCount = 30)
        val recent = repo.getRecentCheckIns(pod.id, days = 7)
        assertEquals(1, recent.size)
        assertEquals(120, recent.first().minutes)
        assertEquals(2, syncedCount)

        repo.leavePod(pod.id, "u2")
        assertEquals(1, repo.getPodSummary(pod.id)?.members?.size)
    }

    @Test
    fun joinRejectsWhenCodeUnknown() = runBlocking {
        val repo = PodRepository(FakePodDao())
        assertTrue(repo.joinPodByCode("ZZZZZZ", "u1", "A").isFailure)
    }
}
