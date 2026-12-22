package com.vibeskoding.familiar.core.seed

/** Seeded violation: an object that holds mutable state is a service locator in disguise (TE-121). */
public object SeededRegistry {
    public var current: String = ""
}
