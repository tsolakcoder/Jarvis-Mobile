package com.jarvis.mobile.core.agents

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.jarvis.mobile.JarvisApplication
import com.jarvis.mobile.core.model.AgentConfig
import com.jarvis.mobile.core.model.WorkflowConfig
import com.jarvis.mobile.core.model.WorkflowStep
import com.jarvis.mobile.core.notifications.NotificationHelper
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker for scheduled agent runs.
 * Subject to Android Doze & battery optimization constraints — never promises exact real-time execution offline.
 */
class ScheduledAgentWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val agentName = inputData.getString("agent_name") ?: "Scheduled Agent"
        val prompt = inputData.getString("agent_prompt") ?: "Run scheduled briefing."
        val app = applicationContext as? JarvisApplication ?: return Result.failure()

        val result = app.container.orchestrator.process(
            userInput = prompt,
            localCommandMode = true,
            online = app.container.isNetworkAvailable(),
            model = "gemini-2.5-flash",
            language = "en",
            responseLength = "concise",
            memoryContext = emptyList()
        )

        app.container.notificationHelper.show(
            NotificationHelper.CHANNEL_AGENTS,
            "$agentName completed",
            result.reply.take(180)
        )
        return Result.success()
    }
}

object AgentScheduler {
    fun scheduleDaily(context: Context, agent: AgentConfig) {
        val req = PeriodicWorkRequestBuilder<ScheduledAgentWorker>(24, TimeUnit.HOURS)
            .setInputData(
                workDataOf(
                    "agent_name" to agent.name,
                    "agent_prompt" to agent.systemInstructions
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "jarvis_agent_${agent.id}",
            ExistingPeriodicWorkPolicy.UPDATE,
            req
        )
    }

    fun cancel(context: Context, agentId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("jarvis_agent_$agentId")
    }

    val starterAgents: List<AgentConfig> = listOf(
        AgentConfig("agent-research", "Research Agent", "Finds factual summaries with real sources via Wikipedia & arXiv.", "research", "Summarize verified sources cleanly.", listOf("search_wikipedia", "search_arxiv", "search_github"), "On demand"),
        AgentConfig("agent-study", "Study Agent", "Organizes study plans and Pomodoro focus blocks.", "study", "Plan a focused 25-minute study session.", listOf("start_focus_mode", "create_reminder", "create_task"), "Weekdays 16:00"),
        AgentConfig("agent-email", "Email Agent", "Prepares drafts for explicit approval. Never sends silently.", "email", "Draft concise replies requiring approval.", listOf("prepare_message_draft"), "On demand"),
        AgentConfig("agent-calendar", "Calendar Agent", "Drafts calendar entries using CalendarContract intents.", "calendar", "Organize upcoming events.", listOf("create_reminder"), "Daily 08:00"),
        AgentConfig("agent-productivity", "Productivity Agent", "Manages local tasks, reminders, and timers.", "productivity", "Prioritize today's local tasks.", listOf("create_task", "create_reminder", "set_timer"), "Daily 09:00"),
        AgentConfig("agent-music", "Music Agent", "Opens music apps and adjusts device media volume.", "music", "Launch Spotify or YouTube Music.", listOf("open_app_or_url", "adjust_volume"), "On demand"),
        AgentConfig("agent-tech", "Technology Scout", "Searches public GitHub repositories and arXiv papers.", "tech_scout", "Find trending open-source robotics and AI tools.", listOf("search_github", "search_arxiv"), "Weekly"),
        AgentConfig("agent-briefing", "Daily Briefing Agent", "Combines weather and local tasks into a quick briefing.", "daily_briefing", "Check battery status and weather summary.", listOf("get_weather", "get_battery_status"), "Daily 07:30")
    )

    val starterWorkflows: List<WorkflowConfig> = listOf(
        WorkflowConfig(
            id = "wf-study-1600",
            name = "Weekday Study Plan",
            description = "Organize saved study tasks and start a focus session.",
            triggerLabel = "Weekdays at 16:00 (WorkManager)",
            steps = listOf(
                WorkflowStep("s1", "TRIGGER", "Schedule Trigger", "Weekdays at 16:00 (subject to Android Doze)"),
                WorkflowStep("s2", "CONDITION", "Check Local Tasks", "Read pending study tasks from Room DB"),
                WorkflowStep("s3", "ACTION", "Start Focus Session", "Launch 25-minute Pomodoro timer"),
                WorkflowStep("s4", "RESULT", "Post Notification", "Notify user with session summary")
            )
        ),
        WorkflowConfig(
            id = "wf-morning-brief",
            name = "Morning Readiness",
            description = "Check battery and live weather from Open-Meteo.",
            triggerLabel = "Manual or Daily 07:30",
            steps = listOf(
                WorkflowStep("m1", "TRIGGER", "Daily Trigger", "07:30 local time"),
                WorkflowStep("m2", "ACTION", "Read Battery Status", "Query Android BatteryManager"),
                WorkflowStep("m3", "ACTION", "Fetch Live Weather", "Open-Meteo public API"),
                WorkflowStep("m4", "RESULT", "Deliver Briefing", "Show notification & log activity")
            )
        )
    )
}
