package com.diing.helper.domain

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/**
 * 移植自 WakeupSchedule_Kotlin 的课表导入解析部分：
 * - `ImportViewModel.html2ImportBean` / `parseTime`：老正方 Table1
 * - `ImportViewModel.parseNewFZ`：新版正方 #table1
 * - `ImportViewModel.parseQZ`：强智/老正方 #kbtable
 *
 * 只移植“HTML → 课程”这一段；登录、Retrofit、Room 表结构、`.wakeup_schedule`
 * 文件导入属于那个项目的应用层，不适用于本应用。
 *
 * 与参考实现的差异：
 * 1. 参考项目按“起始周/结束周/单双周”存，本应用按周次集合存，这里在 Detail 里直接展开。
 * 2. 参考项目 `parseQZ` 用 `day++` 顺序数格子，遇到“时间段/节次”两列会整体错位；
 *    这里按表头的“星期一…星期日”列定位，rowspan 用网格展开。
 * 3. 参考项目 `parseQZ` 节次固定为 2；这里优先取单元格里的 `(1-2节)`。
 */
object WakeupParsers {

    data class ImportBean(
        val name: String,
        val timeInfo: String,
        val teacher: String?,
        val room: String?,
        val startNode: Int
    )

    data class Detail(
        val name: String,
        val teacher: String,
        val room: String,
        val day: Int,
        val startPeriod: Int,
        val endPeriod: Int,
        val weeks: Set<Int>
    )

    private class GridCell(val el: Element, val origin: Boolean)

    private val OTHER = setOf(
        "时间", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日",
        "早晨", "上午", "下午", "晚上", "时间段", "节次"
    )

    private val COURSE_PROPERTY = setOf(
        "必修课", "选修课", "必修", "选修", "专基", "专选", "公必", "公选", "义修",
        "选", "必", "主干", "专限", "公基", "值班", "通选", "思政必", "思政选",
        "自基必", "自基选", "语技必", "语技选", "体育必", "体育选", "专业基础课",
        "双创必", "双创选", "新生必", "新生选", "学科必修", "学科选修", "通识必修",
        "通识选修", "公共基础", "第二课堂", "学科实践", "专业实践", "专业必修",
        "辅修", "专业选修", "外语", "方向"
    )

    fun parse(html: String): List<ImportedCourse> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html)
        val details = when {
            doc.getElementById("table1") != null -> parseNewFz(doc)
            doc.getElementById("kbtable") != null -> parseQz(doc)
            doc.getElementById("Table1") != null -> parseLegacy(doc)
            else -> emptyList()
        }
        return details
            .filter { it.name.isNotBlank() && it.day in 1..7 && it.weeks.isNotEmpty() }
            .map {
                ImportedCourse(
                    name = it.name,
                    weeks = it.weeks,
                    dayOfWeek = it.day,
                    startPeriod = it.startPeriod,
                    endPeriod = maxOf(it.startPeriod, it.endPeriod),
                    location = it.room,
                    teacher = it.teacher
                )
            }
            .distinctBy { "${it.name}|${it.dayOfWeek}|${it.startPeriod}|${it.weeks.joinToString(",")}" }
    }

    /** 新版正方：#table1，td id="星期-节次"，div/span.title 课程名，p[title] 字段 */
    private fun parseNewFz(doc: Document): List<Detail> {
        val table = doc.getElementById("table1") ?: return emptyList()
        val out = mutableListOf<Detail>()
        for (tr in table.select("tr")) {
            val node = tr.selectFirst(".festival")?.text()?.trim()?.toIntOrNull() ?: continue
            for (td in tr.children()) {
                if (td.tagName() != "td") continue
                val day = td.id().substringBefore('-').toIntOrNull() ?: continue
                if (day !in 1..7) continue
                for (titleEl in td.select(".title")) {
                    val block = titleEl.parent() ?: continue
                    val name = titleEl.text().trim()
                    if (name.isEmpty()) continue
                    var teacher = ""
                    var room = ""
                    var timeText = ""
                    for (p in block.select("p")) {
                        val field = p.selectFirst("[title]")?.attr("title").orEmpty()
                        val value = p.select("font").lastOrNull()?.text()?.trim().orEmpty()
                        when {
                            field.contains("教师") -> teacher = value
                            field.contains("地点") -> room = value
                            field.contains("节") || field.contains("周") -> timeText = value
                        }
                    }
                    val periods = CourseTextRules.periods(timeText) ?: (node to node)
                    val weeks = CourseTextRules.weeks(timeText)
                    if (weeks.isEmpty()) continue
                    out.add(
                        Detail(
                            name = name,
                            teacher = teacher,
                            room = room,
                            day = day,
                            startPeriod = periods.first,
                            endPeriod = periods.second,
                            weeks = weeks
                        )
                    )
                }
            }
        }
        return out
    }

    /** 强智/老正方：#kbtable，div.kbcontent 一格可能多课 */
    private fun parseQz(doc: Document): List<Detail> {
        val table = doc.getElementById("kbtable") ?: return emptyList()
        val grid = buildGrid(table)
        val headerRow = grid.indexOfFirst { row ->
            row.count { it?.origin == true && dayOf(it.el.text()) > 0 } >= 4
        }
        if (headerRow < 0) return emptyList()
        val dayCols = mutableMapOf<Int, Int>()
        grid[headerRow].forEachIndexed { c, cell ->
            if (cell?.origin == true) {
                val day = dayOf(cell.el.text())
                if (day > 0) dayCols[c] = day
            }
        }

        val out = mutableListOf<Detail>()
        for (r in headerRow + 1 until grid.size) {
            val row = grid[r]
            val node = row.asSequence()
                .mapNotNull { it?.el }
                .distinct()
                .mapNotNull { el ->
                    el.selectFirst(".festival")?.text()?.trim()?.toIntOrNull()
                        ?: el.text().trim().toIntOrNull()
                }
                .firstOrNull { it in 1..20 } ?: continue
            for (c in row.indices) {
                val cell = row[c] ?: continue
                if (!cell.origin) continue
                val day = dayCols[c] ?: continue
                val blocks = cell.el.select("div.kbcontent")
                val targets = if (blocks.isEmpty()) listOf(cell.el) else blocks
                for (block in targets) {
                    val name = block.childNodes()
                        .filterIsInstance<TextNode>()
                        .joinToString("") { it.text() }
                        .trim()
                        .substringBefore("-----")
                        .trim()
                        .ifEmpty { block.selectFirst(".title")?.text()?.trim().orEmpty() }
                    if (name.isEmpty()) continue
                    val teacher = block.selectFirst("[title=老师]")?.text()?.trim().orEmpty()
                    val room = block.selectFirst("[title=教室]")?.text()?.trim().orEmpty()
                    val weekText = block.selectFirst("[title=周次(节次)]")?.text()?.trim()
                        ?: block.text()
                    val periods = CourseTextRules.periods(weekText) ?: (node to node)
                    val weeks = CourseTextRules.weeks(weekText).ifEmpty {
                        CourseTextRules.weeks(block.text())
                    }
                    if (weeks.isEmpty()) continue
                    out.add(
                        Detail(
                            name = name,
                            teacher = teacher,
                            room = room,
                            day = day,
                            startPeriod = periods.first,
                            endPeriod = periods.second,
                            weeks = weeks
                        )
                    )
                }
            }
        }
        return out
    }

    /** 老正方：#Table1，一格一段文本，空格分隔“课程名 {时间} 教师 教室” */
    private fun parseLegacy(doc: Document): List<Detail> {
        val table = doc.getElementById("Table1") ?: return emptyList()
        var node = 0
        val beans = mutableListOf<ImportBean>()
        for (td in table.select("td")) {
            val text = td.text().trim()
            if (text.length <= 1) continue
            if (Regex("^第.*节$").matches(text)) {
                node = parseNode(text)
                continue
            }
            if (text in OTHER) continue
            beans.addAll(parseLegacyBeans(text, node))
        }
        return beans.mapNotNull { beanToDetail(it) }
    }

    private fun parseLegacyBeans(text: String, node: Int): List<ImportBean> {
        val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val timeIndex = tokens.indexOfFirst { it.contains('{') && it.contains('}') }
        if (timeIndex < 0) return emptyList()
        val timeInfo = tokens[timeIndex]
        val nameIndex = if (timeIndex >= 2 && tokens[timeIndex - 1] in COURSE_PROPERTY) {
            timeIndex - 2
        } else {
            timeIndex - 1
        }
        val name = tokens.getOrNull(nameIndex)?.trim().orEmpty()
        if (name.isEmpty()) return emptyList()
        return listOf(
            ImportBean(
                name = name,
                timeInfo = timeInfo,
                teacher = tokens.getOrNull(timeIndex + 1)?.trim(),
                room = tokens.getOrNull(timeIndex + 2)?.trim(),
                startNode = node
            )
        )
    }

    private fun beanToDetail(bean: ImportBean): Detail? {
        val day = Regex("周([一二三四五六日天])").find(bean.timeInfo)
            ?.groupValues?.get(1)?.firstOrNull()?.let { DAY_CHARS[it] } ?: 0
        if (day == 0) return null
        val periods = CourseTextRules.periods(bean.timeInfo) ?: (bean.startNode to bean.startNode)
        if (periods.first < 1) return null
        val weeks = CourseTextRules.weeks(bean.timeInfo).ifEmpty { (1..20).toSet() }
        return Detail(
            name = bean.name,
            teacher = bean.teacher.orEmpty(),
            room = bean.room.orEmpty(),
            day = day,
            startPeriod = periods.first,
            endPeriod = periods.second,
            weeks = weeks
        )
    }

    private val DAY_CHARS = mapOf(
        '一' to 1, '二' to 2, '三' to 3, '四' to 4,
        '五' to 5, '六' to 6, '日' to 7, '天' to 7
    )

    private fun dayOf(text: String): Int {
        val compact = text.replace(Regex("\\s+"), "")
        val m = Regex("(?:星期|礼拜)([一二三四五六日天])").find(compact) ?: return 0
        return DAY_CHARS[m.groupValues[1].first()] ?: 0
    }

    private fun parseNode(text: String): Int {
        val raw = text.replace("第", "").replace("节", "").trim()
        raw.toIntOrNull()?.let { return it }
        val digits = mapOf(
            '一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5,
            '六' to 6, '七' to 7, '八' to 8, '九' to 9
        )
        return digits[raw.firstOrNull()] ?: 0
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
}
