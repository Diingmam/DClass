package com.diing.helper.domain

/**
 * 课表文本里的周次、节次规则。
 * 真实页面里是 "(1-2节)1-5周,11-17周" 这种混排，节次括号必须先剥掉，
 * 否则 1、2 会被当成周次——这是之前导入周次全错的根因。
 */
object CourseTextRules {

    private val PERIOD_BRACKET =
        Regex("[（(]\\s*第?\\s*\\d+\\s*[-~—至]\\s*\\d+\\s*节\\s*[)）]")

    /** "1-3节" / "第1-3节" / "(1-3节)17周" / "5节" → 起止节次 */
    fun periods(raw: String): Pair<Int, Int>? {
        if (raw.isBlank()) return null
        val bracketed = Regex("[（(]\\s*第?\\s*(\\d+)\\s*[-~—至]\\s*(\\d+)\\s*节\\s*[)）]")
            .find(raw)
        if (bracketed != null) {
            val a = bracketed.groupValues[1].toIntOrNull() ?: return null
            val b = bracketed.groupValues[2].toIntOrNull() ?: return null
            if (a >= 1 && b >= a) return a to b
        }
        val text = raw.replace("节", " ").replace("第", " ").trim()
        val range = Regex("(\\d+)\\s*[-~—至]\\s*(\\d+)").find(text)
        if (range != null) {
            val a = range.groupValues[1].toIntOrNull() ?: return null
            val b = range.groupValues[2].toIntOrNull() ?: return null
            if (a < 1 || b < a) return null
            return a to b
        }
        val single = Regex("(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        if (single < 1) return null
        return single to single
    }

    /** "1-5周,11-17周" / "1-16周(单)" / "(1-2节)17周" → 周次集合 */
    fun weeks(raw: String): Set<Int> {
        if (raw.isBlank()) return emptySet()
        val stripped = raw.replace(PERIOD_BRACKET, " ")
        val odd = stripped.contains("单")
        val even = stripped.contains("双")
        val text = stripped.replace("周", " ")
            .replace("单", " ")
            .replace("双", " ")
            .replace("(", " ")
            .replace(")", " ")
            .replace("（", " ")
            .replace("）", " ")
        val out = sortedSetOf<Int>()
        Regex("(\\d+)(?:\\s*[-~—至]\\s*(\\d+))?").findAll(text).forEach { match ->
            val a = match.groupValues[1].toIntOrNull() ?: return@forEach
            val b = match.groupValues[2].toIntOrNull() ?: a
            if (a < 1) return@forEach
            for (w in a..minOf(b, 30)) {
                if (odd && w % 2 == 0) continue
                if (even && w % 2 == 1) continue
                out.add(w)
            }
        }
        return out
    }
}
