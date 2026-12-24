package com.vibeskoding.familiar.host.data

/** Namespaces of [PhoneState] that a feature other than the owner may look at. */
public object PhoneNamespaces {
    /** The unsent text of every session, one entry for each; the composer writes it. */
    public const val DRAFTS: String = "composer.drafts"
}
