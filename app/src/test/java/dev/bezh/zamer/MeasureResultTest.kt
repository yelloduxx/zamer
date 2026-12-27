package dev.bezh.zamer

import dev.bezh.zamer.ble.DeviceUnit
import dev.bezh.zamer.ble.deviceUnit
import dev.bezh.zamer.domain.Formatter
import dev.bezh.zamer.domain.MeasureMode
import dev.bezh.zamer.domain.MeasureResult
import dev.bezh.zamer.domain.Quantity
import dev.bezh.zamer.domain.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class MeasureResultTest {
    private val metric = Formatter(UnitSystem.METRIC, 3, Locale.US)

    @Test
    fun centimetresKeepMillimetrePrecisionAndMetricAreas() {
        val fmt = Formatter(UnitSystem.CENTIMETRES, 3, Locale.US)
        assertEquals(Quantity("159.2", "cm"), fmt.length(1592))
        assertEquals(1592, fmt.parseLength("159,2"))
        assertEquals(1, fmt.parseLength("0.1"))
        assertEquals(1_000_000, fmt.parseLength("100000"))
        assertNull(fmt.parseLength("100000.1"))
        assertEquals(metric.area(1.5), fmt.area(1.5))
        assertEquals(metric.volume(2.75), fmt.volume(2.75))
        assertEquals(DeviceUnit.METRES, UnitSystem.CENTIMETRES.deviceUnit)
    }

    @Test
    fun symbolsFollowTheChosenLanguage() {
        val ru = Locale.forLanguageTag("ru-RU")
        val cm = Formatter(UnitSystem.CENTIMETRES, 2, ru)
        assertEquals(Quantity("94,5", "см"), cm.length(945))
        assertEquals("м²", cm.area(1.0).unit)
        assertEquals("м³", cm.volume(1.0).unit)
        val feet = Formatter(UnitSystem.IMPERIAL, 2, ru)
        assertEquals(Quantity("10,00", "фт"), feet.length(3048))
        assertEquals("фт²", feet.area(1.0).unit)
        assertEquals("фт³", feet.volume(1.0).unit)
        assertEquals("厘米", Formatter(UnitSystem.CENTIMETRES, 2, Locale.CHINA).length(10).unit)
        assertEquals("平方英尺", Formatter(UnitSystem.IMPERIAL, 2, Locale.CHINA).area(2.0).unit)
        for (lang in listOf("en", "es", "de")) {
            val locale = Locale.forLanguageTag(lang)
            assertEquals("cm", Formatter(UnitSystem.CENTIMETRES, 2, locale).length(10).unit)
            assertEquals("ft", Formatter(UnitSystem.IMPERIAL, 2, locale).length(10).unit)
        }
    }

    @Test
    fun heightIsTheMissingLegOfTheTriangle() {
        val r = MeasureResult.of(MeasureMode.HEIGHT, listOf(3000, 5000)) as MeasureResult.Height
        assertEquals(4.0, r.metres, 1e-9)
        assertEquals(listOf(3000, 5000), r.valuesMm)
        assertEquals(Quantity("4.000", "m"), metric.primary(r))
    }

    @Test
    fun slopeNotLongerThanBaseHasNoHeight() {
        assertNull(MeasureResult.of(MeasureMode.HEIGHT, listOf(5000, 5000)))
        assertNull(MeasureResult.of(MeasureMode.HEIGHT, listOf(5000, 3000)))
    }

    @Test
    fun areaHasAPerimeterAndVolumeAFloor() {
        val area = MeasureResult.of(MeasureMode.AREA, listOf(2000, 3500)) as MeasureResult.Area
        assertEquals(7.0, area.squareMetres, 1e-9)
        assertEquals(11.0, area.perimeterMetres, 1e-9)
        assertEquals(Quantity("7.00", "m²"), metric.primary(area))

        val volume = MeasureResult.of(MeasureMode.VOLUME, listOf(2000, 3000, 2500)) as MeasureResult.Volume
        assertEquals(15.0, volume.cubicMetres, 1e-9)
        assertEquals(6.0, volume.floorSquareMetres, 1e-9)
        assertEquals(MeasureMode.VOLUME, volume.mode)
    }

    @Test
    fun wrongNumberOfValuesHasNoResult() {
        assertNull(MeasureResult.of(MeasureMode.AREA, listOf(2000)))
        assertNull(MeasureResult.of(MeasureMode.DISTANCE, emptyList()))
    }

    @Test
    fun typedMetresAcceptACommaOrADot() {
        assertEquals(4000, metric.parseLength("4"))
        assertEquals(4250, metric.parseLength("4,25"))
        assertEquals(4250, metric.parseLength("4.25"))
        assertEquals(500, metric.parseLength(" 0,5 "))
        assertEquals(500, metric.parseLength(",5"))
        assertEquals(3000, metric.parseLength("3."))
    }

    @Test
    fun typedFeetBecomeMillimetres() {
        val imperial = Formatter(UnitSystem.IMPERIAL, 2, Locale.US)
        assertEquals(3048, imperial.parseLength("10"))
        assertEquals(457, imperial.parseLength("1,5"))
    }

    @Test
    fun typedTextThatIsNotALengthIsRefused() {
        listOf("", "  ", "0", "0,0", "0.0001", "-1", "abc", "4m", "4,2,5", "1e3", "NaN", "Infinity", "2000")
            .forEach { assertNull(it, metric.parseLength(it)) }
    }

    @Test
    fun aShownLengthReadsBackAsTheSameMillimetres() {
        val russian = Formatter(UnitSystem.METRIC, 3, Locale.forLanguageTag("ru"))
        assertEquals(Quantity("4,250", "м"), russian.length(4250))
        assertEquals(4250, russian.parseLength(russian.length(4250).number))
    }
}
