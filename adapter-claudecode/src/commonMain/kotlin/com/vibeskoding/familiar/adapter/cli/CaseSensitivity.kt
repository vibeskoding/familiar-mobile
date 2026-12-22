package com.vibeskoding.familiar.adapter.cli

/** Whether two project folder names that differ only in letter case denote the same folder. */
public enum class CaseSensitivity {
    /** Names match only when equal (POSIX file systems). */
    Sensitive,

    /** Names match when equal after lower-casing (Windows drive letters and paths). */
    Insensitive,
}
