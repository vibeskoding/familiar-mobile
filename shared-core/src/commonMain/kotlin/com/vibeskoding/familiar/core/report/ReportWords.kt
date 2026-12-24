package com.vibeskoding.familiar.core.report

/*
 * The words of an issue. They are English in every language of the app, because the issue is read on GitHub, and those
 * that Familiar for Visual Studio Code has too are the same there. The name of the agent comes from its adapter.
 */

/** The name of a feature in the issue form; `.github/ISSUE_TEMPLATE/bug_report.yml` lists the same ones. */
public fun ReportFeature.label(agent: String): String = words(agent).label

/** What the feature does when it works. */
internal fun ReportFeature.expected(agent: String): String = words(agent).expected

/** What the person did when it went wrong, with what the session was doing. */
public val Problem.cause: String get() = listOfNotNull(code.words().cause, state?.words()).joinToString(" ")

/** What happened instead, with the reason when the app knows it. */
public val Problem.effect: String get() = code.words().effect + error?.let { " (${it.key})" }.orEmpty()

private class FeatureWords(val label: String, val expected: String)

private class ProblemWords(val cause: String, val effect: String)

private fun ReportFeature.words(agent: String): FeatureWords = when (this) {
    ReportFeature.Sessions ->
        FeatureWords("Session list and sidebar", "The sidebar lists every session with its current state.")

    ReportFeature.Search -> FeatureWords("Search", "Search finds the sessions that hold the words.")

    ReportFeature.Open -> FeatureWords(
        "Opening a session or starting a chat",
        "The session opens in a chat tab, or a new chat starts.",
    )

    ReportFeature.Composer -> FeatureWords(
        "Message box and sending",
        "The message is delivered to the session, or the reason it cannot be is shown.",
    )

    ReportFeature.Transcript ->
        FeatureWords("Chat transcript", "The conversation is shown completely and stays up to date.")

    ReportFeature.Approvals ->
        FeatureWords("Approvals, questions and plans", "The answer chosen on a card reaches the session.")

    ReportFeature.Agents -> FeatureWords("Agents pane", "The pane shows the background agents and their state.")

    ReportFeature.Decisions -> FeatureWords(
        "Decisions",
        "The questions and decisions of a session are listed and can be answered.",
    )

    ReportFeature.SideQuestion ->
        FeatureWords("Side question (/btw)", "The side question is answered without touching the session.")

    ReportFeature.Bookmarks -> FeatureWords("Bookmarks", "A bookmark is kept and opens its place in the conversation.")

    ReportFeature.History -> FeatureWords("History", "The History list shows the sessions and opens the chosen one.")

    ReportFeature.Diffs -> FeatureWords("Diffs and file changes", "The changes of the session open as a diff.")

    ReportFeature.Background -> FeatureWords(
        "Background sessions and terminal",
        "A background session keeps running and can be stopped, opened or dismissed.",
    )

    ReportFeature.Manage -> FeatureWords(
        "Move, rename, delete and restore",
        "The session is changed as asked, or nothing changes and the reason is shown.",
    )

    ReportFeature.Settings ->
        FeatureWords("Settings, startup and $agent CLI", "Familiar starts and the $agent CLI answers.")

    ReportFeature.Connection ->
        FeatureWords("Connection to a computer", "The phone connects to the computer and stays connected.")

    ReportFeature.Files -> FeatureWords("Files and previews", "The file opens and shows its content.")

    ReportFeature.Terminal -> FeatureWords("Terminal", "The terminal shows the session and takes input.")

    ReportFeature.Notifications -> FeatureWords("Notifications", "A session that needs you notifies the phone.")

    ReportFeature.Updates -> FeatureWords("App updates", "A newer version is found and installed.")

    ReportFeature.Other -> FeatureWords("Something else", "The action does what its label says.")
}

private fun ProblemCode.words(): ProblemWords = when (this) {
    ProblemCode.SendFailed -> ProblemWords("Send clicked", "The message was not delivered")

    ProblemCode.SendUnconfirmed -> ProblemWords("Send clicked", "Delivery was not confirmed in time")

    ProblemCode.StartFailed -> ProblemWords("A new chat was started", "The session did not start")

    ProblemCode.TranscriptFailed -> ProblemWords("The transcript was read", "It could not be shown")

    ProblemCode.LoadStuck -> ProblemWords("A session was opened", "Still loading after 30 s")

    ProblemCode.CardFailed -> ProblemWords("A card was answered", "The answer was not sent or not confirmed")

    ProblemCode.SideQuestionFailed -> ProblemWords("A side question was asked", "No answer came back")

    ProblemCode.DiagramFailed -> ProblemWords("A diagram was drawn", "It could not be drawn")

    ProblemCode.ConnectionLost -> ProblemWords("Connected to a computer", "The connection was lost")

    ProblemCode.HostKeyChanged -> ProblemWords(
        "Connect to a computer",
        "The identity of the computer changed and the connection was blocked",
    )

    ProblemCode.TapWithoutEffect -> ProblemWords("A button was tapped", "Nothing happened")

    ProblemCode.AppClosed -> ProblemWords("Familiar was running", "It closed unexpectedly")
}

private fun ProblemState.words(): String = when (this) {
    ProblemState.Working -> "while the session was working"
    ProblemState.WaitingForAnswer -> "while the session was waiting for an answer"
}

internal fun ReportAction.words(): String = when (this) {
    ReportAction.Send -> "Clicked Send"
    ReportAction.NewChat -> "Started a new chat"
    ReportAction.AnswerCard -> "Answered a card"
    ReportAction.OpenSession -> "Opened a session"
}
