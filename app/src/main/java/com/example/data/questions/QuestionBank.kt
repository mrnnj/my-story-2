package com.example.data.questions

import com.example.data.model.Question
import com.example.data.model.StoryCategory
import java.util.Calendar
import kotlin.random.Random

object QuestionBank {
    val allQuestions: List<Question> = buildList {
        addAll(GamingQuestions)
        addAll(GamingQuestionsExtra)
        addAll(MusicQuestions)
        addAll(MusicQuestionsExtra)
        addAll(TheatreQuestions)
        addAll(TheatreQuestionsExtra)
        addAll(BooksQuestions)
        addAll(BooksQuestionsExtra)
        addAll(FilmTvQuestions)
        addAll(FilmTvQuestionsExtra)
        addAll(PersonalLifeQuestions)
        addAll(PersonalLifeQuestionsExtra)
        addAll(PhilosophyQuestions)
        addAll(PhilosophyQuestionsExtra)
        addAll(QuickfireQuestions)
        addAll(QuickfireQuestionsExtra)
    }

    val totalCount: Int = allQuestions.size

    fun countByCategory(category: StoryCategory): Int =
        allQuestions.count { it.category == category }

    fun byId(id: String): Question? =
        allQuestions.firstOrNull { it.id == id }

    fun dailyQuestion(dayOffset: Int = 0): Question {
        val cal = Calendar.getInstance()
        val seed = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR) + dayOffset
        val idx = ((seed * 37) % allQuestions.size + allQuestions.size) % allQuestions.size
        return allQuestions[idx]
    }

    fun randomQuestion(excludingId: String? = null, category: StoryCategory? = null): Question {
        val pool = allQuestions.filter { q ->
            (category == null || q.category == category) && q.id != excludingId
        }.ifEmpty { allQuestions }
        return pool[Random.nextInt(pool.size)]
    }

    fun filter(query: String, category: StoryCategory?): List<Question> {
        val normalized = query.trim().lowercase()
        return allQuestions.filter { q ->
            val catOk = category == null || q.category == category
            val queryOk = normalized.isEmpty() ||
                q.text.lowercase().contains(normalized) ||
                q.category.displayName.lowercase().contains(normalized)
            catOk && queryOk
        }
    }
}
