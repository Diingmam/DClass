package com.diing.helper.data.update

import kotlinx.serialization.Serializable

/**
 * 云端 version.json 的映射。
 * 服务器字段增加时不会崩（Json 配置了 ignoreUnknownKeys）。
 */
@Serializable
data class UpdateInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkUrl: String = "",
    val updateLog: String = ""
)
