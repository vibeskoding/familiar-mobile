package com.vibeskoding.familiar.core.report

/** Everything the record can hold is a value of a closed list, so it can never carry the person's work (DEC-178). */
public interface CatalogueValue {
    /** The code that is stored; the same as in the report format of Familiar for Visual Studio Code. */
    public val key: String
}

/** The value written as [key], or null for a word this version does not know. */
internal fun <V : CatalogueValue> List<V>.withKey(key: String): V? = firstOrNull { it.key == key }

public enum class ProblemSeverity { Warning, Error }

/** What went wrong. */
public enum class ProblemCode(
    override val key: String,
    public val feature: ReportFeature,
    public val severity: ProblemSeverity = ProblemSeverity.Error,
) : CatalogueValue {
    SendFailed("send.failed", ReportFeature.Composer),
    SendUnconfirmed("send.unconfirmed", ReportFeature.Composer),
    StartFailed("start.failed", ReportFeature.Open),
    TranscriptFailed("transcript.failed", ReportFeature.Transcript),

    /** Still loading after 30 s. */
    LoadStuck("load.stuck", ReportFeature.Transcript),
    CardFailed("card.failed", ReportFeature.Approvals),
    SideQuestionFailed("sq.failed", ReportFeature.SideQuestion),
    DiagramFailed("diagram.failed", ReportFeature.Transcript, ProblemSeverity.Warning),
    ConnectionLost("connect.lost", ReportFeature.Connection, ProblemSeverity.Warning),

    /** The identity of the computer changed and the connection was blocked. */
    HostKeyChanged("connect.hostKey", ReportFeature.Connection),
    TapWithoutEffect("tap.noEffect", ReportFeature.Other, ProblemSeverity.Warning),

    /** The app closed unexpectedly. */
    AppClosed("app.crash", ReportFeature.Other),
}

/** What the session did when it went wrong. */
public enum class ProblemState(override val key: String) : CatalogueValue {
    Working("working"),
    WaitingForAnswer("waiting"),
}

/** Why it went wrong, as far as the app knows. */
public enum class ProblemReason(override val key: String) : CatalogueValue {
    Timeout("timeout"),
    Refused("refused"),
    Offline("offline"),
    Closed("closed"),
    Auth("auth"),
    NotFound("notFound"),
}

/** What the person did before it; a report lists the last ones as steps. */
public enum class ReportAction(override val key: String) : CatalogueValue {
    Send("composer.send"),
    NewChat("chat.new"),
    AnswerCard("card.answer"),
    OpenSession("session.open"),
}

/**
 * Where a feature says that something went wrong. It takes values of the catalogue only: there is no text parameter,
 * and an architecture test keeps it that way. Both calls return at once and are safe on any thread.
 */
public interface ProblemRecorder {
    public fun problem(code: ProblemCode, state: ProblemState? = null, error: ProblemReason? = null)

    public fun action(action: ReportAction)
}
