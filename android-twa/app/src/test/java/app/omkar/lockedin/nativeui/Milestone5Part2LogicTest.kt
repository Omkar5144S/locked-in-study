package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer
import app.omkar.lockedin.nativeui.data.MentalMathScoring
import app.omkar.lockedin.nativeui.data.StudyCardData
import app.omkar.lockedin.nativeui.data.StudyCardFormatter
import app.omkar.lockedin.nativeui.data.StudyTodo
import app.omkar.lockedin.nativeui.data.StudyTodoLogic
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardEvent
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.junit.Assert.*
import org.junit.Test

class Milestone5Part2LogicTest {
    @Test fun whiteboardSerializationAndMergeAreIdempotent() {
        val stroke = SharedStroke("stroke-1", 0xFFFFC857, 4f, listOf(NormalizedPoint(.2f, .8f), NormalizedPoint(1f, 0f)))
        val encoded = WhiteboardModel.encode(WhiteboardEvent.Stroke(stroke))
        assertEquals(WhiteboardEvent.Stroke(stroke), WhiteboardModel.decode(encoded))
        val once = WhiteboardModel.merge(emptyList(), listOf(WhiteboardEvent.Stroke(stroke)))
        assertEquals(once, WhiteboardModel.merge(once, listOf(WhiteboardEvent.Stroke(stroke))))
        assertTrue(WhiteboardModel.apply(once, WhiteboardEvent.Undo(stroke.id)).isEmpty())
        assertTrue(WhiteboardModel.apply(once, WhiteboardEvent.Clear).isEmpty())
    }

    @Test fun allFourteenProceduralGeneratorsProduceBoundedNonSilentPcm() {
        assertEquals(14, ProceduralNoisePlayer.Color.entries.size)
        ProceduralNoisePlayer.Color.entries.forEach { color ->
            val pcm = ProceduralNoisePlayer.generateBlock(color, 2048)
            assertEquals(2048, pcm.size)
            assertTrue("$color is silent", pcm.any { it != 0.toShort() })
            assertTrue("$color exceeds PCM bounds", pcm.all { it.toInt() in Short.MIN_VALUE..Short.MAX_VALUE })
        }
    }

    @Test fun mentalMathUsesStreakMultiplierAndResetsAfterMiss() {
        assertEquals(1, MentalMathScoring.score("16", "16", 0).streak)
        assertEquals(3, MentalMathScoring.score("16", "16", 5).coins)
        assertEquals(0, MentalMathScoring.score("15", "16", 5).streak)
        assertEquals(0, MentalMathScoring.score("15", "16", 5).coins)
    }

    @Test fun todoAwardsTenCoinsOnlyOnFirstCompletion() {
        val todo = StudyTodo("t1", "Revise kinematics", "Physics", 2)
        val completed = StudyTodoLogic.complete(todo)
        assertTrue(completed.todo.completed)
        assertEquals(10, completed.rewardCoins)
        assertEquals(0, StudyTodoLogic.complete(completed.todo).rewardCoins)
    }

    @Test fun shareCardFormattingIsStableAndSanitized() {
        val text = StudyCardFormatter.format(StudyCardData(95, 4, "JEE Main", listOf("Physics", "Physics", "Maths"), "ROOM-7"))
        assertTrue(text.contains("1.6 verified focus hours"))
        assertTrue(text.contains("4 day streak"))
        assertTrue(text.contains("Subjects: Physics, Maths"))
        assertTrue(text.contains("Room: ROOM-7"))
    }
}
