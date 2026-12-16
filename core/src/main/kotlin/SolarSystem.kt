// Port of PlanetModel.swift, Leo Liu, CelestialSystem 1.0.3 (GPLv3).
package chinendar

import java.time.*
import kotlin.math.*

internal data class Equatorial(val ra: Double, val declination: Double, val diameter: Double)
internal data class SkyFrame(val bodies: List<Equatorial>, val sidereal: Double)

internal fun normalized(radians: Double): Double {
    val turns = radians/PI
    return (turns-2*floor((turns+1)/2))*PI
}

// Orbital elements ordered Sun, Moon, Mercury, Venus, Mars, Jupiter, Saturn.
internal object SolarSystem {
    private val N0 = doubleArrayOf(0.0, 125.1228, 48.3313, 76.6799, 49.5574, 100.4542, 113.6634)
    private val Ndot = doubleArrayOf(0.0, -0.0529538083, 3.24587e-05, 2.4659e-05, 2.11081e-05, 2.76854e-05, 2.3898e-05)
    private val i0 = doubleArrayOf(0.0, 5.1454, 7.0047, 3.3946, 1.8497, 1.303, 2.4886)
    private val idot = doubleArrayOf(0.0, 0.0, 5e-08, 2.75e-08, -1.78e-08, -1.557e-07, -1.081e-07)
    private val w0 = doubleArrayOf(282.9404, 318.0634, 29.1241, 54.891, 286.5016, 273.8777, 339.3939)
    private val wdot = doubleArrayOf(4.70935e-05, 0.1643573223, 1.01444e-05, 1.38374e-05, 2.92961e-05, 1.64505e-05, 2.97661e-05)
    private val a = doubleArrayOf(1.0, 60.2666, 0.387098, 0.72333, 1.523688, 5.20256, 9.55475)
    private val e0 = doubleArrayOf(0.016709, 0.0549, 0.205635, 0.006773, 0.093405, 0.048498, 0.055546)
    private val edot = doubleArrayOf(-1.151e-09, 0.0, 5.59e-10, -1.302e-09, 2.516e-09, 4.469e-09, -9.499e-09)
    private val M0 = doubleArrayOf(356.047, 115.3654, 168.6562, 48.0052, 18.6021, 19.895, 316.967)
    private val Mdot = doubleArrayOf(0.9856002585, 13.0649929509, 4.0923344368, 1.6021302244, 0.5240207766, 0.0830853001, 0.0334442282)
    private val d0 = doubleArrayOf(0.533128, 32.228, 0.00187, 0.0047, 0.00259, 0.05306, 0.0439)

    // Geocentric phase angle. Recover distances from the angular diameters in frame().
    fun illumination(time: Instant): Double {
        val (sun,moon) = frame(time,null,2).bodies
        val separationCos = sin(sun.declination)*sin(moon.declination) +
            cos(sun.declination)*cos(moon.declination)*cos(sun.ra-moon.ra)
        val c = separationCos.coerceIn(-1.0,1.0)
        val ratio = (d0[1]/moon.diameter * 6378.137) / (d0[0]/sun.diameter * 149597870.7)
        val phaseCos = (ratio-c) / sqrt(1+ratio*ratio-2*ratio*c)
        return ((1+phaseCos)/2).coerceIn(0.0,1.0)
    }

    fun frame(time: Instant, site: Location?, count: Int = 7): SkyFrame {
        val t = orbitalDays(time)
        val tilt = (23.4393-3.563e-7*t)*PI/180
        val node = DoubleArray(count)
        val perihelion = DoubleArray(count)
        val mean = DoubleArray(count)
        val radius = DoubleArray(count)
        val lon = DoubleArray(count)
        val lat = DoubleArray(count)
        for (i in 0 until count) {
            val n = (N0[i]+t*Ndot[i])*PI/180
            node[i] = n
            val inclination = (i0[i]+t*idot[i])*PI/180
            perihelion[i] = (w0[i]+t*wdot[i])*PI/180
            val e = e0[i]+t*edot[i]
            val m = (M0[i]+t*Mdot[i])*PI/180
            mean[i] = m
            var anomaly = m + e*sin(m)*(1+e*cos(m))
            for (step in 1..10) {
                val correction = (anomaly-e*sin(anomaly)-m)/(1-e*cos(anomaly))
                if (abs(correction)<=1e-5) break
                anomaly -= correction
            }
            val xv = a[i]*(cos(anomaly)-e)
            val yv = a[i]*sqrt(1-e*e)*sin(anomaly)
            val angle = atan2(yv,xv)+perihelion[i]
            radius[i] = sqrt(xv*xv+yv*yv)
            val x = cos(n)*cos(angle)-sin(n)*sin(angle)*cos(inclination)
            val y = sin(n)*cos(angle)+cos(n)*sin(angle)*cos(inclination)
            val z = sin(angle)*sin(inclination)
            lon[i] = atan2(y,x)
            lat[i] = atan2(z,sqrt(x*x+y*y))
        }
        val solarLongitude = mean[0]+perihelion[0]
        if (count>=2) {
            val lunarLongitude = mean[1]+perihelion[1]+node[1]
            val elongation = lunarLongitude-solarLongitude
            val argument = lunarLongitude-node[1]
            // The two evection terms cancel in the pinned Swift implementation.
            var lonAdj = 0.658 * sin(2 * elongation) // the Variation
            lonAdj -= 0.186 * sin(mean[0]) // the Yearly Equation
            lonAdj -= 0.059 * sin(2 * mean[1] - 2 * elongation)
            lonAdj -= 0.057 * sin(mean[1] - 2 * elongation + mean[0])
            lonAdj += 0.053 * sin(mean[1] + 2 * elongation)
            lonAdj += 0.046 * sin(2 * elongation - mean[0])
            lonAdj += 0.041 * sin(mean[1] - mean[0])
            lonAdj -= 0.035 * sin(elongation) // the Parallactic Equation
            lonAdj -= 0.031 * sin(mean[1] + mean[0])
            lonAdj -= 0.015 * sin(2 * argument - 2 * elongation)
            lonAdj += 0.011 * sin(mean[1] - 4 * elongation)
            var latAdj = -0.173 * sin(argument - 2 * elongation)
            latAdj -= 0.055 * sin(mean[1] - argument - 2 * elongation)
            latAdj -= 0.046 * sin(mean[1] + argument - 2 * elongation)
            latAdj += 0.033 * sin(argument + 2 * elongation)
            latAdj += 0.017 * sin(2 * mean[1] + argument)
            lon[1] += lonAdj * PI / 180
            lat[1] += latAdj * PI / 180
            radius[1] -= 0.58 * cos(mean[1] - 2 * elongation)
            radius[1] -= 0.46 * cos(2 * elongation)
        }
        if (count==7) {
            var lonAdjJ = -0.332 * sin(2 * mean[5] - 5 * mean[6] - 67.6 / 180 * PI)
            lonAdjJ -= 0.056 * sin(2 * mean[5] - 2 * mean[6] + 21.0 / 180 * PI)
            lonAdjJ += 0.042 * sin(3 * mean[5] - 5 * mean[6] + 21.0 / 180 * PI)
            lonAdjJ -= 0.036 * sin(mean[5] - 2 * mean[6])
            lonAdjJ += 0.022 * cos(mean[5] - mean[6])
            lonAdjJ += 0.023 * sin(2 * mean[5] - 3 * mean[6] + 52.0 / 180 * PI)
            lonAdjJ -= 0.016 * sin(mean[5] - 5 * mean[6] - 69.0 / 180 * PI)
            var lonAdjS = 0.812 * sin(2 * mean[5] - 5 * mean[6] - 67.6 / 180 * PI)
            lonAdjS -= 0.229 * cos(2 * mean[5] - 4 * mean[6] - 2.0 / 180 * PI)
            lonAdjS += 0.119 * sin(mean[5] - 2 * mean[6] - 3.0 / 180 * PI)
            lonAdjS += 0.046 * sin(2 * mean[5] - 6 * mean[6] - 69.0 / 180 * PI)
            lonAdjS += 0.014 * sin(mean[5] - 3 * mean[6] + 32.0 / 180 * PI)
            var latAdjS = -0.020 * cos(2 * mean[5] - 4 * mean[6] - 2.0 / 180 * PI)
            latAdjS += 0.018 * sin(2 * mean[5] - 6 * mean[6] - 49.0 / 180 * PI)
            lon[5] += lonAdjJ * PI / 180
            lon[6] += lonAdjS * PI / 180
            lat[6] += latAdjS * PI / 180
        }
        val sidereal = solarLongitude+PI+(t-floor(t))*2*PI+(site?.longitude ?: 0.0)*PI/180
        val sunX = radius[0]*cos(lon[0])
        val sunY = radius[0]*sin(lon[0])
        val bodies = List(count) { i ->
            val x = radius[i]*cos(lon[i])*cos(lat[i]) + if (i>1) sunX else 0.0
            val y = radius[i]*sin(lon[i])*cos(lat[i]) + if (i>1) sunY else 0.0
            val z = radius[i]*sin(lat[i])
            val ey = y*cos(tilt)-z*sin(tilt)
            val ez = y*sin(tilt)+z*cos(tilt)
            val distance = sqrt(x*x+ey*ey+ez*ez)
            var ra = atan2(ey,x)
            var dec = atan2(ez,sqrt(x*x+ey*ey))
            if (i==1 && site!=null) {
                val latitude = site.latitude
                val geocentric = (latitude-.1924*sin(2*latitude*PI/180))*PI/180
                val earth = .99883+.00167*cos(2*latitude*PI/180)
                val ha = sidereal-ra
                val parallax = asin(1/distance)
                val g = atan(tan(geocentric)/cos(ha))
                ra -= parallax*earth*cos(geocentric)*sin(ha)/cos(dec)
                dec -= if (abs(g)>1e-5) parallax*earth*sin(geocentric)*sin(g-dec)/sin(g)
                    else parallax*earth*sin(-dec)*cos(ha)
            }
            Equatorial(normalized(ra),normalized(dec),d0[i]*PI/180/distance)
        }
        return SkyFrame(bodies,sidereal)
    }
}
