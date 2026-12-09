package com.diing.helper.domain

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class School(
    val name: String,
    val url: String,
    /** 课表页直达地址，留空表示这所学校还没适配 */
    val kbUrl: String = "",
    /** 拾光协议适配脚本（assets/adapters 下），空表示走旧的内置浏览器抓 HTML */
    val adapterAsset: String = "",
    /** 学校全名；拾光目录里同一学校可能有多个入口 */
    val schoolName: String = name,
    /** 适配器/入口名称，学校列表里显示的名称 */
    val adapterName: String = "",
    val adapterId: String = "",
    val category: String = "",
    val initial: String = "",
    val description: String = "",
    val source: String = "builtin",
    /** 通用适配器没有固定入口，需要用户进入后自己输入教务网址 */
    val needsUrl: Boolean = false
)

/**
 * 导入入口只留两所学校，两所都直接进各自的教务系统登录页，
 * 不再走「融合门户」——门户那层在 WebView 里打不开，多一层就多一个失败点。
 * 湖南大学原来指向 iportal 单点登录，进去不是课表，改成教务系统直连。
 *
 * 这两所是应用原有的学校，保持原样；拾光适配仓库的学校从 assets 目录动态加载，
 * 不混进 [schools]，避免改变原有测试和调用方的语义。
 */
object SchoolCatalog {
    val schools: List<School> = listOf(
        School(
            "广西中医药大学（教务系统）",
            "https://authserver.gxtcmu.edu.cn/authserver/login" +
                "?service=https%3A%2F%2Fjwxt.gxtcmu.edu.cn%2Fsso%2Fjziotlogin",
            kbUrl = "https://jwxt.gxtcmu.edu.cn/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html" +
                "?gnmkdm=N2151&layout=default",
            adapterAsset = "gxtcmu.js",
            schoolName = "广西中医药大学",
            category = "BACHELOR_AND_ASSOCIATE",
            initial = "G"
        ),
        School(
            "湖南大学（教务系统）",
            "http://hdjw.hnu.edu.cn/",
            schoolName = "湖南大学",
            category = "BACHELOR_AND_ASSOCIATE",
            initial = "H"
        )
    )

    private val catalogJson = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedShiguang: List<School>? = null

    /** 拾光适配仓库的学校/入口；读取失败时只返回空列表，不影响原有两所学校。 */
    fun loadShiguang(context: Context): List<School> {
        cachedShiguang?.let { return it }
        return synchronized(this) {
            cachedShiguang ?: runCatching {
                val raw = context.applicationContext.assets
                    .open("adapters/shiguang_catalog.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parseShiguangCatalog(raw)
            }.getOrDefault(emptyList()).also { cachedShiguang = it }
        }
    }

    /** 原有学校 + 拾光学校，顺序固定：原有两所永远在最前。 */
    fun all(context: Context): List<School> = schools + loadShiguang(context)

    /** 纯解析函数，方便单元测试，不依赖 Android Context。 */
    internal fun parseShiguangCatalog(raw: String): List<School> {
        return runCatching {
            catalogJson.decodeFromString<List<ShiguangCatalogEntry>>(raw).map { entry ->
                School(
                    name = entry.name,
                    url = entry.url,
                    adapterAsset = entry.adapterAsset,
                    schoolName = entry.schoolName,
                    adapterName = entry.name,
                    adapterId = entry.adapterId,
                    category = entry.category,
                    initial = entry.initial,
                    description = entry.description,
                    source = entry.source,
                    needsUrl = entry.needsUrl
                )
            }
        }.getOrDefault(emptyList())
    }

    @Serializable
    private data class ShiguangCatalogEntry(
        val adapterId: String = "",
        val schoolName: String = "",
        val name: String = "",
        val initial: String = "",
        val category: String = "",
        val url: String = "",
        val adapterAsset: String = "",
        val maintainer: String = "",
        val description: String = "",
        val needsUrl: Boolean = false,
        val source: String = "shiguang"
    )
}
