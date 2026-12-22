package com.vibeskoding.familiar.app.seed

import java.text.SimpleDateFormat

/** Seeded violation: an Android Lint finding (SimpleDateFormat without a locale). */
fun seededDate(millis: Long): String = SimpleDateFormat("yyyy-MM-dd").format(millis)
