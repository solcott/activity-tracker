package io.github.solcott.activitytracker.activityfile

// The dive XML formats write depths in feet and temperatures in Fahrenheit.

internal const val METERS_PER_FOOT = 0.3048

private const val FAHRENHEIT_OFFSET = 32.0
private const val FAHRENHEIT_PER_CELSIUS = 1.8

internal fun fahrenheitToCelsius(fahrenheit: Double): Double = (fahrenheit - FAHRENHEIT_OFFSET) / FAHRENHEIT_PER_CELSIUS
