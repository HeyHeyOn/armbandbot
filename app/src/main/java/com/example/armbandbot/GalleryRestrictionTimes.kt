package com.heyheyon.armbandbot

/** Minute values verified against laboratory1's management controls on 2026-11-14. */
internal val galleryMobileRestrictionTimes = linkedMapOf(
    10 to "10분", 30 to "30분", 60 to "1시간", 180 to "3시간", 720 to "12시간",
    1440 to "24시간", 2880 to "48시간", 10080 to "7일"
)
internal val galleryMobileIpRangeRestrictionTimes = linkedMapOf(
    60 to "1시간", 180 to "3시간", 360 to "6시간", 720 to "12시간",
    1440 to "24시간", 2880 to "48시간", 10080 to "7일"
)

internal fun galleryMobileRestrictionMinutes(value: Int): Int =
    value.takeIf { it in galleryMobileRestrictionTimes } ?: 720

internal fun galleryMobileIpRangeRestrictionMinutes(value: Int): Int =
    value.takeIf { it in galleryMobileIpRangeRestrictionTimes } ?: 1440
