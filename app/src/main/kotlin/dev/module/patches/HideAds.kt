package dev.module.patches

import dev.module.core.Patch
import dev.module.core.classFingerprint
import dev.module.core.fieldFingerprint
import dev.module.core.methodFingerprint

/** Example for fingerprints, with made up texts. */
private val adConfig by classFingerprint {
    usingStrings("ads_enabled", "ads_interval")
}

private val shouldShowAds by methodFingerprint {
    declaredClass(adConfig)
    returnType = "boolean"
    paramCount = 0
    usingStrings("ads_enabled")
}

private val adInterval by fieldFingerprint {
    declaredClass(adConfig)
    type = "int"
}

val hideAds = Patch("Hide ads") {
    val interval = adInterval
    shouldShowAds.hook { chain ->
        interval.setInt(chain.thisObject, Int.MAX_VALUE)
        false
    }
}
