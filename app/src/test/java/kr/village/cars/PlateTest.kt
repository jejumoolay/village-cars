package kr.village.cars

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlateTest {
    private val cars = listOf(
        Car("a", "대형이", "12가 3456"),
        Car("b", "순자", "123나 7890"),
        Car("c", "철수", "45다 1111"),
        Car("d", "영희", "67라 1111"),
    )

    @Test fun findsPlatesInNoisyText() {
        assertEquals(listOf("12가3456"), Plate.find("BONGO\n12 가 3456\n"))
        assertEquals(listOf("123나7890"), Plate.find("서울 123나 7890"))
    }

    @Test fun exactMatch() = assertEquals("대형이", Plate.match("12가3456", cars)?.name)

    @Test fun wrongHangulStillMatchesByDigits() =
        assertEquals("순자", Plate.match("123너7890", cars)?.name)

    @Test fun ambiguousDigitsUseHangul() {
        assertEquals("영희", Plate.match("67라1111", cars)?.name)
        assertNull(Plate.match("99마1111", cars))
    }

    @Test fun unknownCar() = assertNull(Plate.match("55바2222", cars))
}
