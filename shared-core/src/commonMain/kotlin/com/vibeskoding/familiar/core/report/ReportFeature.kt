package com.vibeskoding.familiar.core.report

/** The parts of the app a report can be about; [key] is shared with Familiar for Visual Studio Code. */
public enum class ReportFeature(public val key: String) {
    Sessions("sessions"),
    Search("search"),
    Open("open"),
    Composer("composer"),
    Transcript("transcript"),
    Approvals("approvals"),
    Agents("agents"),
    Decisions("decisions"),
    SideQuestion("side-question"),
    Bookmarks("bookmarks"),
    History("history"),
    Diffs("diffs"),
    Background("background"),
    Manage("manage"),
    Settings("settings"),
    Connection("connection"),
    Files("files"),
    Terminal("terminal"),
    Notifications("notifications"),
    Updates("updates"),
    Other("other"),
}
