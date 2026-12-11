package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.ui.usage.AppUsageItem
import app.omkar.lockedin.nativeui.ui.usage.AppProductivityCategory
import app.omkar.lockedin.nativeui.ui.usage.UsageProductivityLogic

class RoomPresenceLogicTest {
    @Test
    fun rosterAlwaysIncludesExactlyOneLocalSelfTile() {
        val self = RoomParticipant("me", "Scholar", "SC", "Maths", "FOCUSING", isSelf = true)
        val remote = RoomParticipant("peer", "Peer", "PE", "Physics", "LOCKED_IN")
        val solo = RoomSessionLogic.roster(emptyList(), self)
        assertEquals(1, solo.size)
        assertTrue(solo.single().isSelf)
        val withPeer = RoomSessionLogic.roster(listOf(self, remote), self)
        assertEquals(2, withPeer.size)
        assertEquals(1, withPeer.count { it.isSelf })
        assertEquals(setOf("me", "peer"), withPeer.map { it.peerId }.toSet())
    }

    @Test
    fun synchronizedTimerUsesEpochAndRoundsUpPartialSecond() {
        assertEquals(10, RoomSessionLogic.remainingSeconds(11_000L, 1_500L))
        assertEquals(0, RoomSessionLogic.remainingSeconds(1_000L, 1_001L))
    }

    @Test
    fun iceRetryBackoffIsThreeSixTwelveSeconds() {
        assertEquals(3_000L, RoomSessionLogic.iceRetryDelayMs(0))
        assertEquals(6_000L, RoomSessionLogic.iceRetryDelayMs(1))
        assertEquals(12_000L, RoomSessionLogic.iceRetryDelayMs(2))
        assertEquals(12_000L, RoomSessionLogic.iceRetryDelayMs(9))
    }

    @Test
    fun pcmBufferConversionNeverOverflows() {
        assertEquals(Short.MAX_VALUE, RoomSessionLogic.boundedPcmSample(1.5f))
        assertEquals((-Short.MAX_VALUE).toShort(), RoomSessionLogic.boundedPcmSample(-1.5f))
        assertEquals(0.toShort(), RoomSessionLogic.boundedPcmSample(0f))
    }

    @Test
    fun statsQualityMapsHealthyAndStalledMediaToStableBands() {
        assertEquals(35, RoomSessionLogic.connectionHealth(receivedFrames = 0, decodedFrames = 0))
        assertEquals(55, RoomSessionLogic.connectionHealth(receivedFrames = 10, decodedFrames = 0))
        assertEquals(100, RoomSessionLogic.connectionHealth(receivedFrames = 10, decodedFrames = 10))
        assertTrue(RoomSessionLogic.isVideoStalled(receivedFrames = 10, decodedFrames = 0))
        assertFalse(RoomSessionLogic.isVideoStalled(receivedFrames = 10, decodedFrames = 10))
    }

    @Test
    fun onlyAllowlistedStudyIntentsAreAccepted() {
        assertTrue(RoomSessionLogic.isValidStudyIntent("Deep Focus"))
        assertTrue(RoomSessionLogic.isValidStudyIntent("On Break"))
        assertFalse(RoomSessionLogic.isValidStudyIntent("Streaming"))
    }

    @Test
    fun timerPresetsAndCustomBoundsAreDeterministic() {
        assertEquals(25, RoomSessionLogic.applyTimerPreset(37, "25/5"))
        assertEquals(50, RoomSessionLogic.applyTimerPreset(37, "50/10"))
        assertEquals(180, RoomSessionLogic.applyTimerPreset(37, "Custom", 220))
        assertEquals(5, RoomSessionLogic.applyTimerPreset(37, "Custom", 1))
        assertEquals(null, RoomSessionLogic.applyTimerPreset(37, "other"))
    }

    @Test
    fun usageAggregationIgnoresNegativeDurations() {
        val sessions = listOf(
            app.omkar.lockedin.nativeui.data.StudySessionRecord("1", "2026-01-01", 25, "Math", "Deep Focus", 1L),
            app.omkar.lockedin.nativeui.data.StudySessionRecord("2", "2026-01-01", -4, "Math", "Break", 2L)
        )
        assertEquals(25, RoomSessionLogic.aggregateSessionMinutes(sessions))
    }

    @Test
    fun roomSessionSummaryIdentityChangesForNewSession() {
        assertEquals("room:100", RoomSessionLogic.sessionSummaryKey("room", 100L))
        assertFalse(RoomSessionLogic.sessionSummaryKey("room", 100L) == RoomSessionLogic.sessionSummaryKey("room", 200L))
    }

    @Test
    fun canonicalRoomIdAndRestFailuresAreExplicit() {
        assertEquals("MAIN-STUDY-HALL", RoomSessionLogic.canonicalRoomId("  main-study-hall "))
        assertEquals("AB12CD", RoomSessionLogic.canonicalRoomId(" ab-12 cd ").replace("-", ""))
        assertEquals("HTTP 403: PERMISSION_DENIED", RoomSessionLogic.diagnosticError(403, "PERMISSION_DENIED"))
    }

    @Test
    fun twoPeerRosterExcludesOnlyLocalIdentity() {
        assertEquals(setOf("native_uidB"), RoomSessionLogic.parseTwoPeerIds(listOf("native_uidA", "native_uidB"), "native_uidA"))
        val parsed = listOf(
            RoomParticipant("native_uidA", "A", "A", "Maths", "LOCKED_IN"),
            RoomParticipant("native_uidB", "B", "B", "Physics", "LOCKED_IN")
        )
        assertEquals(setOf("native_uidB"), RoomSessionLogic.activeRemotePeerIds(parsed, "native_uidA"))
    }

    @Test
    fun iceCandidatesQueueUntilRemoteDescriptionIsSet() {
        assertTrue(RoomSessionLogic.shouldQueueIce(remoteDescriptionSet = false))
        assertFalse(RoomSessionLogic.shouldQueueIce(remoteDescriptionSet = true))
    }

    @Test
    fun audioRoutingTransitionsBetweenNormalWhenMutedAndCommunicationWhenUnmuted() {
        assertEquals(android.media.AudioManager.MODE_NORMAL, RoomSessionLogic.desiredAudioMode(isMicEnabled = false))
        assertEquals(android.media.AudioManager.MODE_IN_COMMUNICATION, RoomSessionLogic.desiredAudioMode(isMicEnabled = true))
        assertFalse(RoomSessionLogic.shouldUseCommunicationRouting(isMicEnabled = false))
        assertTrue(RoomSessionLogic.shouldUseCommunicationRouting(isMicEnabled = true))
        assertEquals(android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, RoomSessionLogic.preferredBluetoothDeviceType(isMicEnabled = false))
        assertEquals(android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO, RoomSessionLogic.preferredBluetoothDeviceType(isMicEnabled = true))
    }

    @Test
    fun heartbeatIsActiveThroughFortyFiveSecondsAndExpiresAfterward() {
        // R2 Step 4: ghost prune window is 45 s (writers heartbeat every 30 s).
        val now = 1_000_000L
        assertTrue(FirebaseRoomsRepository.isParticipantHeartbeatActive(now - 45_000L, now))
        assertFalse(FirebaseRoomsRepository.isParticipantHeartbeatActive(now - 45_001L, now))
        assertFalse(FirebaseRoomsRepository.isParticipantHeartbeatActive(now - 90_000L, now))
        assertFalse(FirebaseRoomsRepository.isParticipantHeartbeatActive(0L, now))
        assertTrue(FirebaseRoomsRepository.isParticipantHeartbeatActive(now + 60_000L, now))
        assertFalse(FirebaseRoomsRepository.isParticipantHeartbeatActive(now + 6 * 60_000L, now))
        assertEquals(45_000L, RoomSessionLogic.PARTICIPANT_PRUNE_MS)
        assertEquals(30_000L, RoomSessionLogic.ROOM_HEARTBEAT_INTERVAL_MS)
    }

    @Test
    fun webChannelFramesSplitOnUtf16LengthsIncludingEmojiPayloads() {
        val first = "[[1,[{\"documentChange\":{\"document\":{\"name\":\"rooms/A\"}}}]]]"
        val second = "[[2,[\"noop\"]]]"
        val emojiPayload = "[[3,[{\"x\":\"⚡fire\"}]]]"
        fun frame(payload: String) = "${payload.length}\n$payload"
        val all = frame(first) + frame(second) + frame(emojiPayload)
        // The ⚡ is one UTF-16 unit pair in Java length terms (String.length == 2 for it),
        // which is exactly the unit the wire length counts.
        val (frames, remainder) = RoomSessionLogic.extractWebChannelFrames(all)
        assertEquals(listOf(first, second, emojiPayload), frames)
        assertEquals("", remainder)
        // Partial frame (split across TCP chunks) stays buffered as remainder.
        val cut = all.length - 3
        val (partialFrames, partialRemainder) = RoomSessionLogic.extractWebChannelFrames(all.substring(0, cut))
        assertEquals(listOf(first, second), partialFrames)
        assertEquals(frame(emojiPayload).dropLast(3), partialRemainder)
    }

    @Test
    fun streamFallbackTriggersAfterTwoConsecutiveDropsWithBackoff() {
        assertFalse(RoomSessionLogic.shouldFallbackToPolling(1))
        assertTrue(RoomSessionLogic.shouldFallbackToPolling(2))
        assertTrue(RoomSessionLogic.shouldFallbackToPolling(5))
        assertEquals(1_000L, RoomSessionLogic.streamRetryDelayMs(1))
        assertEquals(3_000L, RoomSessionLogic.streamRetryDelayMs(2))
        assertEquals(6_000L, RoomSessionLogic.streamRetryDelayMs(3))
        assertEquals(12_000L, RoomSessionLogic.streamRetryDelayMs(9))
    }

    @Test
    fun turnUrlsParseCommaListsAndBlankMeansStunOnly() {
        assertEquals(emptyList<String>(), RoomSessionLogic.parseTurnUrls(""))
        assertEquals(emptyList<String>(), RoomSessionLogic.parseTurnUrls(" , ,"))
        assertEquals(
            listOf("turns:turn.example.com:5349", "turn:turn.example.com:3478"),
            RoomSessionLogic.parseTurnUrls(" turns:turn.example.com:5349 , turn:turn.example.com:3478,turns:turn.example.com:5349 ")
        )
    }

    @Test
    fun listenMessagesClassifyIntoStableKinds() {
        assertEquals(RoomSessionLogic.ListenMessageKind.NOOP, RoomSessionLogic.classifyListenMessage("\"noop\""))
        assertEquals(RoomSessionLogic.ListenMessageKind.DOCUMENT_CHANGE, RoomSessionLogic.classifyListenMessage("{\"documentChange\":{\"document\":{}}}"))
        assertEquals(RoomSessionLogic.ListenMessageKind.DOCUMENT_DELETE, RoomSessionLogic.classifyListenMessage("{\"documentDelete\":{\"document\":\"rooms/A\"}}"))
        assertEquals(RoomSessionLogic.ListenMessageKind.TARGET_CURRENT, RoomSessionLogic.classifyListenMessage("{\"targetChange\":{\"targetChangeType\":\"CURRENT\"}}"))
        assertEquals(RoomSessionLogic.ListenMessageKind.TARGET_RESET, RoomSessionLogic.classifyListenMessage("{\"targetChange\":{\"targetChangeType\":\"RESET\"}}"))
        assertEquals(RoomSessionLogic.ListenMessageKind.EXISTENCE_FILTER, RoomSessionLogic.classifyListenMessage("{\"filter\":{\"targetId\":2}}"))
        assertEquals(RoomSessionLogic.ListenMessageKind.STREAM_ERROR, RoomSessionLogic.classifyListenMessage("{\"error\":{\"message\":\"boom\"}}"))
        assertEquals(RoomSessionLogic.ListenMessageKind.OTHER, RoomSessionLogic.classifyListenMessage("{\"targetChange\":{\"targetChangeType\":\"ADD\"}}"))
    }

    @Test
    fun heartbeatParserAcceptsEpochAndFirestoreIsoTimestamp() {
        val now = 1_000_000L
        assertEquals(now, FirebaseRoomsRepository.parseHeartbeatValue(now.toString(), ""))
        assertEquals(java.time.Instant.parse("2026-12-05T12:30:45.123Z").toEpochMilli(),
            FirebaseRoomsRepository.parseHeartbeatValue("", "2026-12-05T12:30:45.123Z"))
        assertEquals(null, FirebaseRoomsRepository.parseHeartbeatValue("n/a", "bad"))
    }

    @Test
    fun sixSchemaParticipantPayloadKeepsFreshPeers() {
        val now = java.time.Instant.parse("2026-12-06T12:00:00Z").toEpochMilli()
        val payload = listOf(
            mapOf("lastHeartbeatAt" to FirestoreTimestampWire(integerValue = now.toString())),
            mapOf("lastHeartbeat" to FirestoreTimestampWire(doubleValue = now.toDouble().toString())),
            mapOf("lastSeen" to FirestoreTimestampWire(stringValue = java.time.Instant.ofEpochMilli(now).toString())),
            mapOf("updatedAt" to FirestoreTimestampWire(timestampValue = java.time.Instant.ofEpochMilli(now).toString())),
            mapOf("heartbeat" to FirestoreTimestampWire(integerValue = (now / 1000).toString())),
            mapOf("timestamp" to FirestoreTimestampWire(stringValue = (now / 1000).toString()))
        )
        val activePeers = payload.count {
            FirebaseRoomsRepository.isParticipantHeartbeatActive(
                FirebaseRoomsRepository.parseHeartbeatTimestamp(it), now
            )
        }
        assertEquals(6, payload.size) // raw=6
        assertEquals(6, activePeers) // filtered remains positive for all current schemas
    }

    @Test
    fun lobbyHidesPrivateRoomsAndSignalParserAcceptsWebWireFormat() {
        assertTrue(FirebaseRoomsRepository.isPublicRoom(false, true, "public"))
        assertFalse(FirebaseRoomsRepository.isPublicRoom(false, false, "private"))
        val rooms = listOf(
            StudyRoom("PUBLIC1", "PUBLIC1", "Open", "JEE 2027", false, "host", 2),
            StudyRoom("PRIVATE", "ABC123", "Invite only", "General", true, "host", 1)
        )
        assertEquals(listOf("PUBLIC1"), FirebaseRoomsRepository.visiblePublicRooms(rooms).map { it.id })
        val webSignal = mapOf("callerId" to "web-peer", "calleeId" to "native-peer", "offer.sdp" to "v=0")
        val parsed = FirebaseRoomsRepository.parseSignalFields("native_peer-web_peer", webSignal)
        assertEquals("web-peer", parsed?.fromUid)
        assertEquals("native-peer", parsed?.toUid)
        assertEquals("v=0", parsed?.offerSdp)
        assertEquals("native-peer_web-peer", FirebaseRoomsRepository.connectionDocumentId("web-peer", "native-peer"))
    }

    @Test
    fun productivityPercentagesAggregateUsedTimeAcrossCategories() {
        val common = AppUsageItem(packageName = "p", appName = "App", icon = null, usageMinutes = 2, usageMs = 120_000L,
            isProductive = true, isBlocked = false, isProtected = false, dailyLimitMinutes = 0)
        val items = listOf(
            common.copy(packageName = "study", category = AppProductivityCategory.PRODUCTIVE),
            common.copy(packageName = "social", category = AppProductivityCategory.DISTRACTING),
            common.copy(packageName = "other", category = AppProductivityCategory.NEUTRAL),
            common.copy(packageName = "system", isSystem = true, category = AppProductivityCategory.NEUTRAL)
        )
        assertEquals(33 to 33, UsageProductivityLogic.percentages(items))
        assertTrue(UsageProductivityLogic.isValidCustomLimit(90))
        assertFalse(UsageProductivityLogic.isValidCustomLimit(0))
        assertFalse(UsageProductivityLogic.isValidCustomLimit(1441))
        assertFalse(UsageProductivityLogic.isValidCustomLimit(null))
    }

    @Test
    fun onlyEmptyNonPermanentRoomsArePrunedAfterFiveMinutes() {
        val now = 1_000_000L
        assertFalse(FirebaseRoomsRepository.shouldPruneEmptyRoom("MAIN-STUDY-HALL", 0, now - 600_000L, now))
        assertFalse(FirebaseRoomsRepository.shouldPruneEmptyRoom("STUDY-123", 1, now - 600_000L, now))
        assertFalse(FirebaseRoomsRepository.shouldPruneEmptyRoom("STUDY-123", 0, now - 299_999L, now))
        assertTrue(FirebaseRoomsRepository.shouldPruneEmptyRoom("STUDY-123", 0, now - 300_000L, now))
    }

    @Test
    fun anonymousSignUpAndRefreshResponsesUseFirebaseLocalIdAndBearerToken() {
        val now = 1_000L
        val signedUp = PresenceAuth.parseSessionValues("signup-id-token", "signup-refresh", "firebase-local-uid", "3600", now)!!
        assertEquals("firebase-local-uid", signedUp.localId)
        assertEquals("Bearer signup-id-token", PresenceAuth.authorizationHeader(signedUp.idToken))
        assertEquals(now + 3_600_000L, signedUp.expiresAtMs)

        val refreshed = PresenceAuth.parseSessionValues("refreshed-id-token", "rotated-refresh", "firebase-local-uid", "3600", now)!!
        assertEquals("firebase-local-uid", refreshed.localId)
        assertEquals("Bearer refreshed-id-token", PresenceAuth.authorizationHeader(refreshed.idToken))
        assertNull(PresenceAuth.authorizationHeader(null))
    }

    @Test
    fun sessionReadRepairsUidClearedByConcurrentInvalidate() {
        // Same-reader regression: invalidateToken() (401 retry / sign-out) can clear the uid
        // between the token read and the uid read. The pair must still come back consistent.
        val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        val payload = encoder.encodeToString("""{"user_id":"uid-from-token"}""".toByteArray())
        val token = "header.$payload.sig"
        var storedUid = ""
        var savedUid: String? = null
        val store = object : PresenceAuth.SessionStore {
            override fun token(): String = token
            override fun uid(): String = storedUid
            override fun saveUid(uid: String) {
                savedUid = uid
                storedUid = uid
            }
        }
        val session = PresenceAuth.readSession(store)
        assertEquals(token, session[0])
        assertEquals("uid-from-token", session[1])
        assertEquals("uid-from-token", savedUid)
    }

    @Test
    fun sessionReadKeepsStoredUidAndDoesNotFabricateOne() {
        val stored = object : PresenceAuth.SessionStore {
            override fun token(): String = "header.payload.sig"
            override fun uid(): String = "stored-uid"
            override fun saveUid(uid: String) = throw AssertionError("must not rewrite a present uid")
        }
        assertEquals("stored-uid", PresenceAuth.readSession(stored)[1])

        val noToken = object : PresenceAuth.SessionStore {
            override fun token(): String? = null
            override fun uid(): String = ""
            override fun saveUid(uid: String) = throw AssertionError("nothing to save without a token")
        }
        val empty = PresenceAuth.readSession(noToken)
        assertNull(empty[0])
        assertEquals("", empty[1])
    }

    @Test
    fun authBackoffGivesRateLimitsMinutesAndNetworkSeconds() {
        assertEquals(300_000L, PresenceAuth.backoffBaseMs("Auth HTTP 400: TOO_MANY_ATTEMPTS_TRY_LATER", 400))
        assertEquals(10_000L, PresenceAuth.backoffBaseMs("Auth SocketTimeoutException: timeout", 0))
        assertEquals(30_000L, PresenceAuth.backoffBaseMs("Auth HTTP 500: INTERNAL", 500))
        assertEquals(30_000L, PresenceAuth.backoffBaseMs(null, 403))
    }

    @Test
    fun uidIsRecoveredFromIdTokenPayloadWhenPrefsLostIt() {
        // Regression (v1.7.0.1 crash): a 401 retry/sign-out could clear the stored uid while a
        // valid ID token was still cached, so resolveAuthOrGuest() threw "no localId" and took
        // the room sync job (and the app) down. The uid is now derived from the token itself.
        val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"none","typ":"JWT"}""".toByteArray())
        val payload = encoder.encodeToString("""{"iss":"https://securetoken.google.com/x","sub":"firebase-uid-123","user_id":"firebase-uid-123","aud":"x"}""".toByteArray())
        assertEquals("firebase-uid-123", PresenceAuth.uidFromIdToken("$header.$payload.sig"))

        val subOnly = encoder.encodeToString("""{"sub":"uid-sub-only"}""".toByteArray())
        assertEquals("uid-sub-only", PresenceAuth.uidFromIdToken("$header.$subOnly.sig"))
    }

    @Test
    fun uidFromMalformedIdTokenIsEmptyNotAnException() {
        assertEquals("", PresenceAuth.uidFromIdToken(null))
        assertEquals("", PresenceAuth.uidFromIdToken(""))
        assertEquals("", PresenceAuth.uidFromIdToken("not-a-jwt"))
        assertEquals("", PresenceAuth.uidFromIdToken("header.@@not-base64@@.sig"))
        assertEquals("", PresenceAuth.uidFromIdToken("header.e30.sig"))
    }

    @Test
    fun seededCommunityHallsAreJoinableWhenEmpty() {
        // Regression (v1.7.0.1): JEE-01 & co. are listed in the directory while empty,
        // so joining one must not hit "No active room found".
        for (code in listOf(
            "JEE-01", "jee-04", "NEET-02", "neet-03", "NIGHT-OWLS-01", "night-owls-04",
            "MAIN-STUDY-HALL-01", "main-study-hall-04", "COMMERCE-01", "commerce-02",
            "HUMANITIES-01", "humanities-02", "JEE-ASPIRANTS", "NEET-GRIND", "NIGHT-OWLS"
        )) {
            assertTrue("$code should be joinable when empty", FirebaseRoomsRepository.mayInitializeMissingRoom(code))
            assertTrue(FirebaseRoomsRepository.isJoinableWhenEmpty(code))
            assertTrue(FirebaseRoomsRepository.roomCanBeJoined(true, FirebaseRoomsRepository.isJoinableWhenEmpty(code), 0))
        }
        assertFalse(FirebaseRoomsRepository.isJoinableWhenEmpty("JEE-05"))
        assertFalse(FirebaseRoomsRepository.isJoinableWhenEmpty("COMMERCE-03"))
        assertFalse(FirebaseRoomsRepository.isJoinableWhenEmpty("XYZ999"))
    }

    @Test
    fun joinByCodeNeverInitializesMissingNonPinnedRooms() {
        assertFalse(FirebaseRoomsRepository.mayInitializeMissingRoom("STUDY-404"))
        assertTrue(FirebaseRoomsRepository.mayInitializeMissingRoom("main-study-hall"))
        assertFalse(FirebaseRoomsRepository.roomCanBeJoined(true, false, 0))
        assertTrue(FirebaseRoomsRepository.roomCanBeJoined(true, false, 1))
        assertTrue(FirebaseRoomsRepository.roomCanBeJoined(true, true, 0))
        assertFalse(FirebaseRoomsRepository.roomCanBeJoined(false, true, 4))
        assertEquals("No active room found for code AB12. Check the code or create a new room.",
            FirebaseRoomsRepository.noActiveRoomMessage("AB12"))
    }
}
