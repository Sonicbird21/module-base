package dev.module.patches

import android.app.Activity
import android.os.Bundle
import dev.module.core.Logger
import dev.module.core.Patch

/** Example that works in every app: logs each screen that opens. Delete it when you have your own patches. */
val logActivities = Patch("Log activities") {
    Activity::class.java.getDeclaredMethod("onCreate", Bundle::class.java).hook { chain ->
        Logger.info("Opened ${chain.thisObject.javaClass.name}")
        chain.proceed()
    }
}
