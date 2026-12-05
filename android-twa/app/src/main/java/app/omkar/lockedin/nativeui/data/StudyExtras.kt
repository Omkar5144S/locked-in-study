package app.omkar.lockedin.nativeui.data

import java.util.Locale

data class MentalMathResult(val correct: Boolean, val streak: Int, val coins: Int)
object MentalMathScoring {
    fun score(answer: String, expected: String, streak: Int): MentalMathResult {
        val correct = answer.trim().equals(expected.trim(), ignoreCase = true)
        val next = if (correct) streak + 1 else 0
        return MentalMathResult(correct, next, if (correct) 2 + (next / 5).coerceAtMost(5) else 0)
    }
}

data class StudyTodo(val id: String, val title: String, val subject: String, val priority: Int, val completed: Boolean = false)
data class TodoCompletion(val todo: StudyTodo, val rewardCoins: Int)
object StudyTodoLogic {
    fun complete(todo: StudyTodo): TodoCompletion = if (todo.completed) TodoCompletion(todo, 0)
    else TodoCompletion(todo.copy(completed = true), 10)
}

data class StudyCardData(val focusMinutes: Int, val streakDays: Int, val target: String, val subjects: List<String>, val roomCode: String?)
object StudyCardFormatter {
    fun format(data: StudyCardData): String = buildString {
        append("LOCKED-IN • PROOF OF WORK\n")
        append(String.format(Locale.ROOT, "%.1f verified focus hours\n", data.focusMinutes.coerceAtLeast(0) / 60.0))
        append("🔥 ${data.streakDays.coerceAtLeast(0)} day streak\n")
        if (data.target.isNotBlank()) append("Target: ${data.target.trim()}\n")
        if (data.subjects.isNotEmpty()) append("Subjects: ${data.subjects.map(String::trim).filter(String::isNotBlank).distinct().joinToString(", ")}\n")
        data.roomCode?.trim()?.takeIf(String::isNotBlank)?.let { append("Room: $it\n") }
    }.trim()
}
