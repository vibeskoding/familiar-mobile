package com.vibeskoding.familiar.app.feature

/**
 * What the application object offers to the parts that Android starts without a screen: a background job, a receiver or
 * a service. They read it from their application context.
 */
interface AppServicesOwner {
    val services: AppServices
}
