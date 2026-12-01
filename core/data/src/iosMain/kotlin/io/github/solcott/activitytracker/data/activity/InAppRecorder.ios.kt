package io.github.solcott.activitytracker.data.activity

import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPad

actual val inAppRecorderName: String?
    get() =
        if (UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad) {
            "$IN_APP_RECORDER_PREFIX iPad"
        } else {
            "$IN_APP_RECORDER_PREFIX iPhone"
        }
