# D课表 · DClass

一个自己写的 Android 课表 App：原生 Kotlin + Jetpack Compose，Apple 风格玻璃质感界面，
支持从学校教务系统导入课表、桌面小组件、上课提醒、空闲教室查询，以及一个用 Android Keystore
加密的密码本。

> 当前版本 **1.41**（versionCode `141`），包名 `com.diing.helper`，最低 Android 8.0（API 26）。

## 功能

| 模块 | 说明 |
| --- | --- |
| 课程表 | 周视图 + 周次滑动，支持单双周、同格多课、临时调课、手动增删改；课程数据全部存本地 Room 数据库 |
| 教务导入 | 内置 306 个学校适配脚本（沿用拾光课程表的 JS 适配协议），在 App 内打开学校教务网页，登录后一键导出课表；支持登录信息记忆与自动填充 |
| 空闲教室 | 汇总各校空闲教室入口，教务 SSO 登录后直达空闲教室查询页；会话（Cookie）落盘复用，断网不显示旧数据 |
| 桌面小组件 | 今日/明日课程列表，跨零点与跨周自动刷新，重启后恢复 |
| 上课提醒 | AlarmManager 精确闹钟 + 通知，可设置提前量；开机、时区变化后自动重排 |
| 资料库 | 相册分组（支持双指缩放查看）、文件整理、密码本三级结构 |
| 密码本 | Android Keystore（AES-GCM）加密存储，条目可搜索、可复制、不导出明文 |
| 备份与更新 | 本地备份/恢复；检查更新走 Gitee Releases，不依赖不可达的域名 |

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 / UI | Kotlin 2.x、Jetpack Compose、Material 3、Navigation Compose |
| 视觉 | 自绘玻璃材质（Haze RenderEffect + 半透明降级）、Apple 风格组件 |
| 数据 | Room（KSP）、DataStore Preferences |
| 网络 / 解析 | HttpURLConnection、kotlinx.serialization、jsoup（课表 HTML 解析） |
| 网页集成 | AndroidX WebKit（WebView + JS Bridge）、CookieManager 会话复用 |
| 系统能力 | AppWidget / RemoteViews、AlarmManager、Notification、FileProvider |

## 构建

环境：JDK 17、Android SDK 35、Gradle Wrapper 8.9（已随仓库提供）。

```bash
git clone https://github.com/Diingmam/DClass.git
cd DClass
# 本机没有 local.properties 时 Android Studio 会自动生成
./gradlew :app:assembleRelease
```

Windows：

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleRelease --console=plain
```

产物在 `app/build/outputs/apk/release/app-release.apk`。

### 关于签名

仓库**不包含**任何签名文件。`app/build.gradle.kts` 从根目录 `keystore.properties` 读取
`storeFile / storePassword / keyAlias / keyPassword`，文件不存在时会退化为 debug 签名，
所以自己构建无需额外配置；要做覆盖安装的正式包，请用自己的 keystore。

```properties
storeFile=keystore/your-release.jks
storePassword=******
keyAlias=your_alias
keyPassword=******
```

## 目录结构

```text
app/src/main/
├─ java/com/diing/helper/
│  ├─ data/        Room 数据库、仓库、设置、备份、更新下载与安装
│  ├─ domain/      课表解析、周次计算、提醒排期、登录/会话流程、学校目录
│  ├─ feature/     课程、计划、导入、资料、密码本、设置、空闲教室等页面
│  ├─ notify/      提醒、通知、唤醒锁、刷新协调
│  ├─ widget/      桌面小组件 Provider 与刷新
│  └─ ui/          Apple 风格组件、主题、通用控件
├─ res/            图标、布局、主题、字符串、小组件 RemoteViews
├─ assets/
│  ├─ adapters/    学校教务适配脚本（JS）+ 学校索引
│  └─ ...          网页注入脚本
└─ AndroidManifest.xml
```

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `INTERNET` | 访问教务系统、检查更新、下载安装包 |
| `POST_NOTIFICATIONS` / `SCHEDULE_EXACT_ALARM` / `WAKE_LOCK` | 上课提醒 |
| `RECEIVE_BOOT_COMPLETED` | 重启后恢复提醒与小组件 |
| `REQUEST_INSTALL_PACKAGES` | App 内下载并安装新版本 |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | 避免国产 ROM 冻结提醒（会引导到系统设置，是否允许由你决定） |

App 没有统计、没有广告、不上传任何本地数据；密码本内容只存在本机，密钥由 Android Keystore 托管。

## 已知限制

- 空闲教室目前只适配了**广西中医药大学**，其他学校后续补（在 `feature/plan/EmptyClassroomHubScreen.kt` 里加一条即可）。
- 教务导入依赖各校页面结构，学校改版后适配脚本可能失效。
- 只支持 Android 8.0 及以上。
- 图标里用到的卡通形象版权不属于本项目（见「致谢」），二次分发请自行替换 `res/drawable-nodpi/` 下的素材。

## 致谢

这个 App 建立在不少开源项目之上，感谢它们的作者：

**课程表 / 导入**
- [WakeUp课程表](https://github.com/YZune/WakeupSchedule_Kotlin)（YZune，Apache-2.0）— 桌面小组件、课程提醒、AlarmManager 与组件生命周期的实现思路参考；
- [wakeup-course-schedule](https://github.com/Matey-ace/wakeup-course-schedule)（Apache-2.0）— 上述思路的 Kotlin/Compose 改造版；
- [拾光课程表 shiguangschedule](https://github.com/ShiGuangSchedule/shiguangschedule)（XingHeYuZhuan，Apache-2.0）— 课表导入 JS Bridge 协议、课程/作息导入数据结构；
- [拾光适配器仓库 shiguang_warehouse](https://github.com/ShiGuangSchedule/shiguang_warehouse)（星河欲转，MIT）— `assets/adapters/warehouse/` 下的各校适配脚本与学校索引。

**库与框架**
- [jsoup](https://jsoup.org/)（MIT）— 课表 HTML 解析；
- [Haze](https://github.com/chrisbanes/haze)（Chris Banes，Apache-2.0）— 背景模糊 / 玻璃材质；
- AndroidX、Jetpack Compose、Material 3、Kotlin、kotlinx.coroutines、kotlinx.serialization、Room、DataStore（均 Apache-2.0）。

**素材**
- App 内卡通形象版权归原作者所有，本项目仅作个人学习使用，未获得授权，公开分发前请替换。

完整的第三方许可与归属见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 免责声明

本项目为个人学习用途，与任何学校、教务系统厂商无关。导入功能只是在你自己的设备上模拟你本人在浏览器里的正常操作，
请遵守所在学校的使用规定，不要用于高频抓取或绕过权限。使用本软件产生的任何后果由使用者自行承担。

## 许可

代码以 [MIT License](LICENSE) 发布。第三方组件、适配脚本与素材仍遵循其各自许可（见上）。
