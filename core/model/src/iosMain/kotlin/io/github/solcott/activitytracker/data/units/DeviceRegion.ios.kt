package io.github.solcott.activitytracker.data.units

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.preferredLanguages

actual fun deviceRegion(): String? = NSLocale.currentLocale.countryCode

actual fun deviceLanguage(): String? = NSLocale.preferredLanguages.firstOrNull() as? String
