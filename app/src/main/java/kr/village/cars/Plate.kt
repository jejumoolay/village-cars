package kr.village.cars

/**
 * 한국 번호판 읽기/비교.
 * 예) "12가 3456", "123가 4567", "서울 12 가 3456" → "12가3456"
 */
object Plate {
    private val RE = Regex("(\\d{2,3})([가-힣])(\\d{4})")

    fun clean(s: String) = s.replace(Regex("[^0-9가-힣]"), "")

    /** 등록된 번호판을 비교용 키로 바꿉니다. */
    fun key(plate: String): String {
        val c = clean(plate)
        return RE.findAll(c).lastOrNull()?.value ?: c
    }

    private fun last4(s: String) = s.filter { it.isDigit() }.takeLast(4)
    private fun hangul(s: String) = s.lastOrNull { it in '가'..'힣' }

    /** 카메라 글자에서 번호판처럼 생긴 것을 모두 찾습니다. */
    fun find(text: String): List<String> {
        val out = LinkedHashSet<String>()
        text.lines().forEach { line -> RE.findAll(clean(line)).forEach { out += it.value } }
        RE.findAll(clean(text)).forEach { out += it.value }
        return out.toList()
    }

    /** 읽은 번호판과 맞는 차를 찾습니다. 글자를 조금 잘못 읽어도 뒷자리 4개로 찾아 줍니다. */
    fun match(found: String, cars: List<Car>): Car? {
        cars.firstOrNull { key(it.plate) == found }?.let { return it }
        val d = last4(found)
        val h = hangul(found)
        if (d.length < 4) return null
        val sameDigits = cars.filter { last4(it.plate) == d }
        sameDigits.filter { hangul(key(it.plate)) == h }.singleOrNull()?.let { return it }
        return sameDigits.singleOrNull()
    }

    /** 번호 일부(예: "3456")로 찾기 */
    fun search(q: String, cars: List<Car>): List<Car> {
        val d = q.filter { it.isDigit() }
        if (d.length < 2) return emptyList()
        return cars.filter { clean(it.plate).contains(d) }
    }
}
