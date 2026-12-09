package com.diing.helper.feature.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diing.helper.ui.SimpleTopBar
import com.diing.helper.ui.TextMain
import com.diing.helper.ui.TextSub

/** 空闲教室汇总入口里的一所学校。后续适配新学校只需要往 SCHOOLS 里加一条。 */
data class EmptyClassroomSchool(val name: String, val desc: String)

/** 目前只适配了广西中医药大学；它的直达链接和查询流程在 EmptyClassroomScreen 里，未改动。 */
private val SCHOOLS = listOf(
    EmptyClassroomSchool("广西中医药大学", "查询当前可用教室")
)

/**
 * 教务系统空闲教室的汇总页：先选学校，再进各校原有的空闲教室页面。
 * 这里只做入口聚合，不参与任何登录、查询逻辑。
 */
@Composable
fun EmptyClassroomHubScreen(onOpenSchool: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SimpleTopBar(title = "教务系统空闲教室", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        "选择学校",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMain
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "进入对应学校的空闲教室查询（当前已适配 ${SCHOOLS.size} 所）",
                        fontSize = 11.sp,
                        color = TextSub
                    )
                }
            }
            items(SCHOOLS) { school ->
                EmptyClassroomCard(
                    onClick = onOpenSchool,
                    title = school.name,
                    subtitle = school.desc
                )
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}
