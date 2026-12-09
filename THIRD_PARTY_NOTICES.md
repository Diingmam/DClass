# 第三方组件与许可

## WakeUp 课程表改造版（wakeup-course-schedule）

- 参考项目：https://github.com/Matey-ace/wakeup-course-schedule
- 上游项目：WakeUp课程表（WakeUpSchedule_Kotlin）3.612
- 原作者：YZune
- 原始仓库：https://github.com/YZune/WakeupSchedule_Kotlin
- 许可：Apache License 2.0

本应用参考该项目中桌面小组件、课程提醒、AlarmManager、BroadcastReceiver
和组件生命周期的实现思路，按本应用自己的 `CourseSlot` / `PeriodTime` / `Semester`
数据模型和现有 RemoteViews 视觉重新实现。没有复制其界面资源、RemoteViewsService
外观、`CourseBean` / `TableBean` 数据模型或已停运的第三方服务调用。

完整许可文本与 NOTICE 见：

- `third_party/wakeup-course-schedule/LICENSE`
- `third_party/wakeup-course-schedule/NOTICE`

## 拾光课程表（ShiGuangSchedule）

- 项目：https://github.com/ShiGuangSchedule/shiguangschedule
- 版权：Copyright (C) 2025 XingHeYuZhuan
- 许可：Apache License 2.0

本应用的课表导入 JS Bridge 协议、课程/配置/作息导入数据结构与适配脚本运行方式，
参考并移植自该项目。涉及文件：

- `app/src/main/java/com/diing/helper/feature/importweb/ShiguangBridge.kt`
- `app/src/main/java/com/diing/helper/domain/ShiguangImport.kt`
- `app/src/main/assets/adapters/gxtcmu.js`

## 拾光课程表适配器仓库（shiguang_warehouse）

- 项目：https://github.com/ShiGuangSchedule/shiguang_warehouse
- 版权：Copyright (c) 2025 星河欲转
- 许可：MIT License

本应用把该仓库的学校索引和各校 `adapters.yaml` 中登记的 JS 适配脚本打包进
`app/src/main/assets/adapters/warehouse/`，运行方式与拾光课程表保持一致。
广西中医药大学适配脚本为本应用按同一协议自行编写，不使用该仓库的脚本。

本应用未移植其 Protobuf 索引、远端索引更新、Ktor 请求拦截、组合作息等模块。

## 依赖库

| 库 | 许可 | 用途 |
| --- | --- | --- |
| [jsoup](https://jsoup.org/) | MIT | 课表 HTML 解析（`app/libs/jsoup-1.17.2.jar`） |
| [Haze](https://github.com/chrisbanes/haze) | Apache-2.0 | 背景模糊与玻璃材质 |
| AndroidX Core / Activity / Lifecycle / Navigation / WebKit | Apache-2.0 | 基础框架 |
| Jetpack Compose / Material 3 | Apache-2.0 | 界面 |
| Room / DataStore | Apache-2.0 | 本地数据 |
| Kotlin / kotlinx.coroutines / kotlinx.serialization | Apache-2.0 | 语言与序列化 |
| JUnit 4 | EPL-1.0 | 单元测试 |

## 素材

- `app/src/main/res/drawable-nodpi/` 下的卡通形象版权归原作者，未获得授权，仅作个人学习使用；
  公开分发或商用前请替换为自有素材。
- 应用图标（`ic_launcher_*`）为本项目自绘。

Apache License 2.0 全文：https://www.apache.org/licenses/LICENSE-2.0
MIT License 全文：https://opensource.org/licenses/MIT

