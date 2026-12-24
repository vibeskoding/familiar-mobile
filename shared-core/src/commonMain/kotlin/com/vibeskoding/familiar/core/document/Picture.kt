package com.vibeskoding.familiar.core.document

/** A picture that is ready to draw. The platform holds the pixels; only the wiring knows how to draw them. */
public interface Picture {
    public val size: PixelSize
}

/** Why a picture cannot be shown. */
public enum class PictureProblem {
    /** More pixels or bytes than the app decodes. */
    TooLarge,

    /** The file is damaged, or it ended the decoder. */
    Broken,

    /** This phone has no decoder for the format. */
    Unsupported,

    TookTooLong,
}
