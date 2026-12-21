package pl.termo.s040

/** A valid image is a prerequisite for measurement, calibration, range and image output. */
object ControlPolicy {
    fun enabled(key: String, hasFrame: Boolean, recording: Boolean): Boolean =
        key == "log" || hasFrame || (key == "record" && recording)
}
