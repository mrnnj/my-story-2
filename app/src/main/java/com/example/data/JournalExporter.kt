package com.example.data

import com.example.data.model.CustomQuestion
import com.example.data.model.Milestone
import com.example.data.model.Reflection
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class JournalExportPayload(
    val profile: UserProfile?,
    val stories: List<Story>,
    val reflectionsByStory: Map<String, List<Reflection>>,
    val milestones: List<Milestone>,
    val customQuestions: List<CustomQuestion>
)

object JournalExporter {

    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun readableDate(ts: Timestamp?): String {
        if (ts == null) return "Date unavailable"
        return SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(ts.toDate())
    }

    private fun isoDate(ts: Timestamp?): String =
        if (ts == null) "" else isoFormat().format(ts.toDate())

    fun toJsonString(payload: JournalExportPayload): String {
        val root = JSONObject()
        root.put("app", "My Story")
        root.put("exportedAt", isoFormat().format(Date()))

        payload.profile?.let { p ->
            root.put(
                "profile",
                JSONObject().apply {
                    put("identityMode", p.identityMode)
                    put("realName", p.realName)
                    put("penName", p.penName)
                    put("bio", p.bio)
                    put("themeId", p.themeId)
                }
            )
        }

        val storiesArr = JSONArray()
        payload.stories.forEach { s ->
            val reflectionsArr = JSONArray()
            payload.reflectionsByStory[s.id].orEmpty().forEach { r ->
                reflectionsArr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("body", r.body)
                        put("perspectiveTag", r.perspectiveTag)
                        put("mood", r.mood)
                        put("createdAt", isoDate(r.createdAt))
                    }
                )
            }
            storiesArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("questionId", s.questionId)
                    put("questionText", s.questionText)
                    put("category", s.category)
                    put("title", s.title)
                    put("body", s.body)
                    put("mood", s.mood)
                    put("lifeStage", s.lifeStage)
                    put("visibility", s.visibility)
                    put("commentPolicy", s.commentPolicy)
                    put("authorDisplayName", s.authorDisplayName)
                    put("shareMedia", s.shareMedia)
                    put("createdAt", isoDate(s.createdAt))
                    put("updatedAt", isoDate(s.updatedAt))
                    put("reflections", reflectionsArr)
                }
            )
        }
        root.put("stories", storiesArr)

        val milestonesArr = JSONArray()
        payload.milestones.forEach { m ->
            milestonesArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("note", m.note)
                    put("year", m.year)
                    put("month", m.month)
                    put("category", m.category)
                }
            )
        }
        root.put("milestones", milestonesArr)

        val promptsArr = JSONArray()
        payload.customQuestions.forEach { q ->
            promptsArr.put(
                JSONObject().apply {
                    put("id", q.id)
                    put("category", q.category)
                    put("text", q.text)
                    put("createdAt", isoDate(q.createdAt))
                }
            )
        }
        root.put("customQuestions", promptsArr)

        return root.toString(2)
    }

    fun toMarkdownString(payload: JournalExportPayload): String = buildString {
        appendLine("# My Story — Personal Journal Export")
        appendLine()
        appendLine("_Exported ${SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())}_")
        appendLine()
        payload.profile?.let { p ->
            appendLine("- **Identity Mode:** ${p.identityMode}")
            if (p.realName.isNotBlank()) appendLine("- **Name:** ${p.realName}")
            if (p.penName.isNotBlank()) appendLine("- **Pen Name:** ${p.penName}")
            if (p.bio.isNotBlank()) appendLine("- **Bio:** ${p.bio}")
            appendLine()
        }

        appendLine("## Stories (${payload.stories.size})")
        appendLine()
        if (payload.stories.isEmpty()) {
            appendLine("_No stories saved yet._")
            appendLine()
        } else {
            payload.stories.forEach { s ->
                val heading = s.title.ifBlank { "Untitled Story" }
                appendLine("### $heading")
                appendLine()
                appendLine("> ${s.questionText}")
                appendLine()
                val meta = buildList {
                    add(readableDate(s.createdAt))
                    add(s.category)
                    if (s.mood.isNotBlank()) add("Mood: ${s.mood}")
                    if (s.lifeStage.isNotBlank()) add("Season: ${s.lifeStage}")
                    add(if (s.visibility == "PUBLIC") "Published" else "Private")
                }.joinToString(" · ")
                appendLine("*$meta*")
                appendLine()
                appendLine(s.body)
                appendLine()

                val reflections = payload.reflectionsByStory[s.id].orEmpty()
                if (reflections.isNotEmpty()) {
                    appendLine("#### Reflections (${reflections.size})")
                    appendLine()
                    reflections.forEach { r ->
                        val rMeta = buildList {
                            add(readableDate(r.createdAt))
                            if (r.perspectiveTag.isNotBlank()) add(r.perspectiveTag)
                            if (r.mood.isNotBlank()) add(r.mood)
                        }.joinToString(" · ")
                        appendLine("- **$rMeta:** ${r.body}")
                    }
                    appendLine()
                }
                appendLine("---")
                appendLine()
            }
        }

        appendLine("## Life Milestones (${payload.milestones.size})")
        appendLine()
        if (payload.milestones.isEmpty()) {
            appendLine("_No milestones saved yet._")
            appendLine()
        } else {
            payload.milestones.forEach { m ->
                val dateLabel = "${m.year}-${m.month.toString().padStart(2, '0')}"
                appendLine("- **$dateLabel — ${m.title}** (${m.category})")
                if (m.note.isNotBlank()) appendLine("  ${m.note}")
            }
            appendLine()
        }

        if (payload.customQuestions.isNotEmpty()) {
            appendLine("## Custom Prompts (${payload.customQuestions.size})")
            appendLine()
            payload.customQuestions.forEach { q ->
                appendLine("- [${q.category}] ${q.text}")
            }
            appendLine()
        }
    }
}
