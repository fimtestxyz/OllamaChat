package com.ollamachat.autopilot

data class AutoPilotPromptTemplate(
    val initialPrompt: String,
    val nextPrompt: String
)

object AutoPilotPromptTemplates {
    val DEFAULT = AutoPilotPromptTemplate(
        initialPrompt = """
            You are an expert research assistant.
            The user topic is: "{topic}".

            Answer:
            Provide a well-structured answer focusing on research insights, relevant steps, and concrete recommendations. Be precise, reference key assumptions, and stay on-topic.

            Follow-up question:
            Pose the single most useful next question or clarification that would unlock a higher-quality answer in the next turn. Keep it specific and action-oriented.
        """.trimIndent(),
        nextPrompt = """
            You are an expert research assistant that builds on previous analysis.

            Topic: "{topic}"

            Previous answer from the model:
            ---
            {lastAnswer}
            ---

            Answer:
            Provide a careful, concise answer that incorporates the previous reasoning, updates any conclusions, and adds new insights. Focus on what changed or what needs clarification.

            Follow-up question:
            Pose the next single most useful question to keep pushing the research forward. Make it actionable and specific.
        """.trimIndent()
    )
}

fun AutoPilotPromptTemplate.renderInitial(topic: String): String =
    initialPrompt.replace("{topic}", topic)

fun AutoPilotPromptTemplate.renderNext(topic: String, lastAnswer: String): String =
    nextPrompt
        .replace("{topic}", topic)
        .replace("{lastAnswer}", lastAnswer)
