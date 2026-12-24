// reason: this file is a token table; every literal is a named colour from the accepted prototype.
@file:Suppress("MagicNumber")

package com.vibeskoding.familiar.core.files

import com.vibeskoding.familiar.core.design.Argb

/** Colours of the git marks, the values of the Visual Studio Code registry for a light and a dark theme (US-141.1). */
public enum class GitColours(
    private val untracked: Argb,
    private val added: Argb,
    private val modified: Argb,
    private val deleted: Argb,
    private val conflict: Argb,
    private val ignored: Argb,
) {
    Light(
        untracked = Argb.rgb(0x007100),
        added = Argb.rgb(0x587C0C),
        modified = Argb.rgb(0x895503),
        deleted = Argb.rgb(0xAD0707),
        conflict = Argb.rgb(0xAD0707),
        ignored = Argb.rgb(0x8E8E90),
    ),
    Dark(
        untracked = Argb.rgb(0x73C991),
        added = Argb.rgb(0x81B88B),
        modified = Argb.rgb(0xE2C08D),
        deleted = Argb.rgb(0xC74E39),
        conflict = Argb.rgb(0xE4676B),
        ignored = Argb.rgb(0x8C8C8C),
    ),
    ;

    public fun of(mark: GitMark): Argb = when (mark) {
        GitMark.Conflict -> conflict
        GitMark.Deleted -> deleted
        GitMark.Modified -> modified
        GitMark.Added -> added
        GitMark.Renamed, GitMark.Untracked -> untracked
        GitMark.Ignored -> ignored
    }
}
