package com.diing.helper.domain

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * 课表页 HTML 解析。
 *
 * 做法照搬 WakeUp 那套：WebView 只负责把页面 HTML 拿回来，解析放在 Kotlin 里用 jsoup 做，
 * 不再在 JS 里硬解 DOM。好处是能拿真实页面做单元测试，解析错了在电脑上就能发现。
 *
 * 兼容两种页面：
 * 1. 正方 jwglxt V9（广西中医药大学现用）：表格 + div.timetable_con + span[title] 字段
 *    <td rowspan="3" id="1-1"><div class="timetable_con">
 *      <span class="title">课程名</span>
 *      <p><span title="节/周">…</span> (1-2节)17周</p>
 *      <p><span title="上课地点">…</span> 明秀校区 时珍506</p>
 *      <p><span title="教师">…</span> 车宇,易进</p>
 *    </div></td>
 * 2. 老正方 / 强智那种一格一段文本的表格：靠换行和正则认课程名、周次、节次、地点、教师。
 */
object CourseHtmlParser {

    data class Report(
        val courses: List<ImportedCourse>,
        val tables: Int,
        val headerTables: Int,
        val dayCells: Int,
        val blocks: Int
    ) {
        val ok: Boolean get() = courses.isNotEmpty()
    }

    private class GridCell(val el: Element, val origin: Boolean)

    private val DAY_CHARS = mapOf(
        '一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '日' to 7, '天' to 7
    )

    private val NAME_BLOCKER = Regex("(周|节|校区|教室|楼|室|馆|场|教师|老师|上课|考试|考查|学时)")
    private val LOCATION_HINT = Regex("(校区|教学楼|教室|楼|室|馆|场|中心|教[0-9一二三四五六七八九十])")
    private val TEACHER_PATTERN = Regex("^[\\u4e00-\\u9fa5]{1,4}(?:[,，、][\\u4e00-\\u9fa5]{1,4})*$")

    fun parse(html: String): Report {
        if (html.isBlank()) return Report(emptyList(), 0, 0, 0, 0)
        // 老页面靠 <br> 分行，先换成换行，wholeText 才拿得到行
        val normalized = html.replace(Regex("(?i)<br\\s*/?>"), "\n")
        val doc = Jsoup.parse(normalized)
        val tables = doc.select("table")
        val out = mutableListOf<ImportedCourse>()
        var headerTables = 0
        var dayCells = 0
        var blocks = 0

        for (table in tables) {
            val grid = buildGrid(table)
            val header = findHeader(grid) ?: continue
            headerTables++
            val (headerRow, dayCol) = header
            for (r in headerRow + 1 until grid.size) {
                val row = grid[r]
                // 老页面靠「节次」列标第几节，单元格文本里没有 (1-2节) 时用它兜底
                val rowPeriod = row.asSequence()
                    .mapNotNull { it?.el }
                    .distinct()
                    .mapNotNull { it.text().trim().toIntOrNull() }
                    .firstOrNull { it in 1..20 }
                for (c in row.indices) {
                    val cell = row[c] ?: continue
                    if (!cell.origin) continue
                    val day = dayCol[c] ?: continue
                    dayCells++
                    val blockEls = cell.el.select("div.timetable_con")
                    val targets: List<Element> = if (blockEls.isNotEmpty()) blockEls else listOf(cell.el)
                    for (block in targets) {
                        blocks++
                        parseBlock(block, day, rowPeriod)?.let { out.add(it) }
                    }
                }
            }
        }
        // 当前学校是正方 V9（kbgrid_table_0 / div.timetable_con），先用上面的规则。
        // 其它学校/老页面没有 timetable_con 时，走移植自 Wakeup 的 #table1 / #kbtable / #Table1 解析。
        if (out.isEmpty()) {
            val ported = WakeupParsers.parse(html)
            if (ported.isNotEmpty()) {
                return Report(ported, tables.size, headerTables, dayCells, blocks)
            }
        }
        return Report(dedupe(out), tables.size, headerTables, dayCells, blocks)
    }

    private fun buildGrid(table: Element): List<MutableList<GridCell?>> {
        val rows = table.select("tr")
        val grid = mutableListOf<MutableList<GridCell?>>()
        for ((r, row) in rows.withIndex()) {
            while (grid.size <= r) grid.add(mutableListOf())
            var c = 0
            for (cell in row.children()) {
                if (cell.tagName() != "td" && cell.tagName() != "th") continue
                while (c < grid[r].size && grid[r][c] != null) c++
                val rowSpan = cell.attr("rowspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
                val colSpan = cell.attr("colspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
                for (rr in 0 until rowSpan) {
                    while (grid.size <= r + rr) grid.add(mutableListOf())
                    val target = grid[r + rr]
                    for (cc in 0 until colSpan) {
                        while (target.size <= c + cc) target.add(null)
                        target[c + cc] = GridCell(cell, rr == 0 && cc == 0)
                    }
                }
                c += colSpan
            }
        }
        return grid
    }

    private fun findHeader(grid: List<MutableList<GridCell?>>): Pair<Int, Map<Int, Int>>? {
        for (r in grid.indices) {
            val map = mutableMapOf<Int, Int>()
            grid[r].forEachIndexed { c, cell ->
                if (cell?.origin != true) return@forEachIndexed
                val day = dayOf(cell.el.text())
                if (day > 0) map[c] = day
            }
            if (map.size >= 4) return r to map
        }
        return null
    }

    private fun dayOf(text: String): Int {
        val compact = text.replace("\\s".toRegex(), "")
        val m = Regex("(?:星期|礼拜)([一二三四五六日天])").find(compact) ?: return 0
        return DAY_CHARS[m.groupValues[1][0]] ?: 0
    }

    private fun parseBlock(block: Element, day: Int, fallbackPeriod: Int? = null): ImportedCourse? {
        var name = block.selectFirst("span.title")?.text()?.trim().orEmpty()
        val ps = block.select("p")

        var schedule = ""
        var location = ""
        var teacher = ""
        val texts = mutableListOf<String>()

        if (ps.isNotEmpty()) {
            for (p in ps) {
                val text = p.text().trim()
                if (text.isNotEmpty()) texts.add(text)
                val field = p.selectFirst("span[title]")?.attr("title").orEmpty()
                when {
                    schedule.isEmpty() && (field.contains("节") || field.contains("周")) -> schedule = text
                    location.isEmpty() && field.contains("地点") -> location = text
                    teacher.isEmpty() && field.contains("教师") -> teacher = text
                }
            }
        } else {
            // 老页面：一格一段文本，按行拆
            block.wholeText().split('\n')
                .map { it.replace('\u00a0', ' ').trim() }
                .filter { it.isNotEmpty() }
                .forEach { texts.add(it) }
        }

        if (name.isEmpty()) name = texts.firstOrNull { isNameCandidate(it) }.orEmpty()
        if (name.isEmpty()) return null

        val joined = texts.joinToString(" ")
        if (schedule.isEmpty()) schedule = joined
        var weeks = CourseTextRules.weeks(schedule)
        if (weeks.isEmpty()) weeks = CourseTextRules.weeks(joined)
        if (weeks.isEmpty()) return null

        var periods = CourseTextRules.periods(schedule)
        if (periods == null) periods = CourseTextRules.periods(joined)
        if (periods == null && fallbackPeriod != null && fallbackPeriod > 0) {
            periods = fallbackPeriod to fallbackPeriod
        }
        if (periods == null) return null

        if (location.isEmpty()) {
            location = texts.firstOrNull { it != name && LOCATION_HINT.containsMatchIn(it) && !it.contains("节") && !it.contains("周") }
                .orEmpty()
        }
        if (teacher.isEmpty()) {
            teacher = texts.firstOrNull {
                it != name && it != location && TEACHER_PATTERN.matches(it)
            }.orEmpty()
        }

        return ImportedCourse(
            name = name,
            weeks = weeks,
            dayOfWeek = day,
            startPeriod = periods.first,
            endPeriod = maxOf(periods.first, periods.second),
            location = location,
            teacher = teacher
        )
    }

    private fun isNameCandidate(text: String): Boolean {
        if (text.length < 2) return false
        if (text.all { it.isDigit() }) return false
        if (text.all { it == '-' || it == '—' || it.isWhitespace() }) return false
        return !NAME_BLOCKER.containsMatchIn(text)
    }

    private fun dedupe(list: List<ImportedCourse>): List<ImportedCourse> {
        val seen = HashSet<String>()
        val out = ArrayList<ImportedCourse>(list.size)
        for (course in list) {
            val key = "${course.name}|${course.dayOfWeek}|${course.startPeriod}|${course.weeks.joinToString(",")}"
            if (seen.add(key)) out.add(course)
        }
        return out
    }
}
