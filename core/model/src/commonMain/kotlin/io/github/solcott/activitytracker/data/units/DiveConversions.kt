package io.github.solcott.activitytracker.data.units

/** A dive's tank pressures (bar) and gas volumes (liters) in display units. */
object DiveConversions {
    private const val PSI_PER_BAR = 14.503_773_8
    private const val CUBIC_FEET_PER_LITER = 0.035_314_666_7

    /** A tank pressure in bar, or psi for imperial. */
    fun toPressureUnit(bar: Double, units: UnitSystem): Double =
        when (units) {
            UnitSystem.Metric -> bar
            UnitSystem.Imperial -> bar * PSI_PER_BAR
        }

    /** A volume of gas in liters, or cubic feet for imperial. */
    fun toGasVolumeUnit(liters: Double, units: UnitSystem): Double =
        when (units) {
            UnitSystem.Metric -> liters
            UnitSystem.Imperial -> liters * CUBIC_FEET_PER_LITER
        }

    /** Bar, from bar, or psi for imperial: [toPressureUnit] turned round. */
    fun fromPressureUnit(value: Double, units: UnitSystem): Double =
        when (units) {
            UnitSystem.Metric -> value
            UnitSystem.Imperial -> value / PSI_PER_BAR
        }

    /** Liters, from liters, or cubic feet for imperial: [toGasVolumeUnit] turned round. */
    fun fromGasVolumeUnit(value: Double, units: UnitSystem): Double =
        when (units) {
            UnitSystem.Metric -> value
            UnitSystem.Imperial -> value / CUBIC_FEET_PER_LITER
        }

    /**
     * The liters of water a tank holds that takes [cubicFeet] of gas at [ratedPsi], as US divers name one ("80 cubic feet at 3,000 psi"):
     * the gas's volume at the surface, pressed down from the surface's own pressure to the rated one.
     */
    fun waterVolume(cubicFeet: Double, ratedPsi: Double): Double =
        fromGasVolumeUnit(cubicFeet, UnitSystem.Imperial) * SURFACE_BAR / fromPressureUnit(ratedPsi, UnitSystem.Imperial)

    private const val SURFACE_BAR = 1.013_25
}
