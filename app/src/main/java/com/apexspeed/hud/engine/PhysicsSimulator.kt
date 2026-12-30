package com.apexspeed.hud.engine

import kotlin.math.abs
import kotlin.math.sin

data class SimStepOutput(
    val speedKmh: Float,
    val rpm: Float,
    val gear: Int,
    val turboBoostBar: Float,
    val gForceLon: Float,
    val powerRatio: Float,
    val isShiftCut: Boolean,
    val upshifted: Boolean,
    val distanceDeltaKm: Float
)

/**
 * 6-speed automotive physics simulator for testing outside the vehicle.
 * Supports Hold-to-Accelerate and smooth Auto Demo cruising waves.
 */
class PhysicsSimulator {

    // Top speeds in km/h for each gear near redline (7600 RPM)
    private val gearMaxSpeeds = floatArrayOf(0f, 54f, 92f, 134f, 178f, 224f, 278f)
    private val maxRpm = 8000f
    private val idleRpm = 850f
    private val shiftRpm = 7450f
    private val downshiftRpm = 3300f

    private var speedKmh = 0f
    private var rpm = idleRpm
    private var gear = 1
    private var boostBar = -0.15f
    private var shiftCutTimer = 0f
    private var demoTime = 0f

    fun reset() {
        speedKmh = 0f
        rpm = idleRpm
        gear = 1
        boostBar = -0.15f
        shiftCutTimer = 0f
        demoTime = 0f
    }

    fun step(
        dtSec: Float,
        throttlePressed: Boolean,
        autoDemo: Boolean
    ): SimStepOutput {
        val dt = dtSec.coerceIn(0.004f, 0.08f)
        val prevSpeed = speedKmh

        val effectiveThrottle: Float
        if (autoDemo) {
            demoTime += dt
            // Smooth cinematic driving wave: launch 0 -> 145 -> cruise -> spirited pull to 215 -> brake
            val wave = sin(demoTime * 0.42f) * 0.5f + 0.5f
            val wave2 = sin(demoTime * 0.19f + 0.8f) * 0.5f + 0.5f
            val targetDemoSpeed = 12f + wave * 135f + wave2 * 85f
            val err = targetDemoSpeed - speedKmh
            effectiveThrottle = (err / 26f).coerceIn(0f, 1f)
        } else {
            effectiveThrottle = if (throttlePressed) 1f else 0f
        }

        var upshifted = false

        if (shiftCutTimer > 0f) {
            shiftCutTimer = (shiftCutTimer - dt).coerceAtLeast(0f)
            // Slight deceleration during crisp DSG/sequential shift cut
            speedKmh = (speedKmh - 1.8f * dt).coerceAtLeast(0f)
        } else if (effectiveThrottle > 0.05f) {
            // Sporty acceleration curve decreasing slightly with speed (aero drag)
            val gearFactor = when (gear) {
                1 -> 39f
                2 -> 31f
                3 -> 24f
                4 -> 18f
                5 -> 13f
                else -> 8.5f
            }
            val aeroDrag = (speedKmh * speedKmh) * 0.00028f
            val accelKmhPerSec = (gearFactor * effectiveThrottle - aeroDrag).coerceAtLeast(0f)
            speedKmh = (speedKmh + accelKmhPerSec * dt).coerceIn(0f, 265f)
        } else {
            // Engine braking + aero drag + mild coasting deceleration
            val drag = 9.5f + speedKmh * 0.085f
            speedKmh = (speedKmh - drag * dt).coerceAtLeast(0f)
        }

        // Compute RPM from current gear ratio
        val gearTop = gearMaxSpeeds[gear]
        val wheelRpm = idleRpm + (speedKmh / gearTop) * (maxRpm - idleRpm)
        val targetRpm = if (speedKmh < 1.5f) {
            idleRpm + effectiveThrottle * 1400f
        } else {
            wheelRpm.coerceIn(idleRpm, maxRpm)
        }

        rpm += (targetRpm - rpm) * (if (shiftCutTimer > 0f) 0.25f else 0.35f)

        // Automatic 6-speed gearbox logic
        if (shiftCutTimer <= 0f) {
            if (rpm >= shiftRpm && gear < 6 && effectiveThrottle > 0.2f) {
                gear += 1
                shiftCutTimer = 0.13f
                upshifted = true
                val newTop = gearMaxSpeeds[gear]
                rpm = (idleRpm + (speedKmh / newTop) * (maxRpm - idleRpm)).coerceIn(2800f, 6200f)
            } else if ((rpm <= downshiftRpm || speedKmh < gearMaxSpeeds[gear - 1] * 0.62f) && gear > 1) {
                if (effectiveThrottle < 0.3f || speedKmh < gearMaxSpeeds[gear - 1] * 0.85f) {
                    gear -= 1
                }
            }
            if (speedKmh < 1f) gear = 1
        }

        // Turbo boost spools with load & RPM, dumps on shift cut
        val targetBoost = if (shiftCutTimer > 0f) {
            -0.1f
        } else if (effectiveThrottle > 0.15f) {
            val rpmFactor = ((rpm - 1800f) / 4800f).coerceIn(0f, 1f)
            (0.15f + effectiveThrottle * rpmFactor * 1.65f).coerceIn(0f, 1.8f)
        } else {
            -0.2f
        }
        boostBar += (targetBoost - boostBar) * (if (targetBoost < boostBar) 0.28f else 0.14f)

        // Longitudinal G-force derived from delta speed (m/s^2 / 9.81)
        val dvMs = (speedKmh - prevSpeed) / 3.6f
        val gLon = (dvMs / dt / 9.80665f).coerceIn(-1.4f, 1.4f)

        val powerRatio = if (effectiveThrottle > 0.05f && shiftCutTimer <= 0f) {
            (effectiveThrottle * (0.35f + (rpm / maxRpm) * 0.65f)).coerceIn(0f, 1f)
        } else if (speedKmh > 3f) {
            (-abs(gLon) * 1.2f).coerceIn(-1f, -0.05f)
        } else {
            0f
        }

        val distanceDeltaKm = (speedKmh / 3600f) * dt

        return SimStepOutput(
            speedKmh = speedKmh,
            rpm = rpm.coerceIn(idleRpm, maxRpm),
            gear = gear,
            turboBoostBar = boostBar,
            gForceLon = gLon,
            powerRatio = powerRatio,
            isShiftCut = shiftCutTimer > 0f || rpm > 7650f,
            upshifted = upshifted,
            distanceDeltaKm = distanceDeltaKm
        )
    }

    /**
     * Derives realistic virtual RPM, gear, and turbo boost from real GPS speed
     * so every tachometer and boost gauge looks alive in GPS mode too.
     */
    fun deriveTelemetryFromRealSpeed(
        realSpeedKmh: Float,
        lonG: Float
    ): SimStepOutput {
        val sp = realSpeedKmh.coerceAtLeast(0f)
        val derivedGear = when {
            sp < 38f -> 1
            sp < 66f -> 2
            sp < 98f -> 3
            sp < 134f -> 4
            sp < 176f -> 5
            else -> 6
        }
        val top = gearMaxSpeeds[derivedGear]
        val baseRpm = if (sp < 1.5f) idleRpm else (idleRpm + (sp / top) * 5600f).coerceIn(idleRpm, 7700f)
        val accelBonus = (lonG.coerceAtLeast(0f) * 900f)
        val boost = if (sp < 2f) -0.1f else (lonG.coerceIn(0f, 0.8f) * 1.8f + (sp / 240f) * 0.45f).coerceIn(0f, 1.8f)
        val power = if (sp < 2f) 0f else (lonG * 1.6f + (sp / 220f) * 0.25f).coerceIn(-0.85f, 1f)

        return SimStepOutput(
            speedKmh = sp,
            rpm = (baseRpm + accelBonus).coerceIn(idleRpm, maxRpm),
            gear = derivedGear,
            turboBoostBar = boost,
            gForceLon = lonG,
            powerRatio = power,
            isShiftCut = baseRpm > 7400f,
            upshifted = false,
            distanceDeltaKm = 0f
        )
    }
}
