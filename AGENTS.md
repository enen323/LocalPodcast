# AGENTS.md

本地优先 Android 播客客户端（单 Activity 多 Fragment，包名 `com.localpodcast.app`）。

## 铁律

- **纯 Java**：Java 21 + XML Views/ViewBinding；Hilt/Room/Glide 注解处理一律 `annotationProcessor`。不引入 Kotlin、Compose、KSP/kapt、RxJava、EventBus、Coroutines/Flow。
- **依赖方向**：`:app` → `:feature:*` → `:core:*`。feature 之间禁止互相依赖，跨页面跳转统一经 `AppNavigator`（`:app` 实现）与 `app/src/main/res/navigation/nav_graph.xml`；UI 不直接访问 DAO、OkHttp、文件系统。
- **Room 是唯一数据源**：界面只观察 Room LiveData，网络刷新只写回本地，失败保留旧数据；所有写操作经 `WriteQueue`（`SerialWriteQueue`）串行提交，Worker/Service 不直接写 DAO。时间与外部依赖通过接口注入（`Clock`、`LocalTimeProvider`、`NetworkAvailability` 等），核心规则保持纯 Java 便于 JVM 单测。
- **权限最小化**：只申请网络、通知与媒体播放前台服务权限，不申请存储权限；下载写 App 专属外部目录。

## 工作方式

1. 先按上述约束圈定模块与验收编号，再改代码；涉及 Room 实体时同步 `core/database/schemas` 与 `Migrations`，升 `AppDatabase.version` 并补迁移测试。
2. 每个改动配一条可判定通过的 JVM 单测（JUnit4 / Robolectric / MockWebServer / work-testing），用 Fake 替身隔离外部依赖；每个模块至少 1 个测试类，否则 AGP 9 的 `failOnNoDiscoveredTests` 会让 `testDebugUnitTest` 失败。
3. 完成判据：`./gradlew --console=plain assembleDebug testDebugUnitTest`（离线可加 `--offline`）全绿，且新行为有断言覆盖；改动播放/通知/音频焦点/离线校验时，同时给出人工清单步骤。

## 已知陷阱

- Hilt 2.61 公开 API 在 `dagger.hilt.*`（如 `dagger.hilt.android.lifecycle.HiltViewModel`），不是 `com.google.dagger.hilt.*`。
- WorkManager 默认初始化器已在清单中移除，由 `LocalPodcastApplication` 用 `HiltWorkerFactory` 手动初始化；保留此配置，否则 `@HiltWorker` 任务永远停在排队。
- `buildToolsVersion '37.0.0'` 与 `android.suppressUnsupportedCompileSdk=37` 是 AGP 9.1.0 + SDK 37 的必需配置；依赖版本统一在 `gradle/libs.versions.toml` 与 `gradle/android-library.gradle` 维护。
- 统计口径为 wall-clock 实际播放秒（不含暂停/缓冲、不折算倍速）；完成阈值 ≥95% 或剩余 ≤30s；划掉任务即停止播放并保存进度。
- ViewModel 只暴露只读 UiState；LiveData 观察者回调中只更新视图，状态刷新由事件驱动（曾因回调反向发布同一状态导致主线程自反馈死循环）。

## 按需查阅

- **验收规格**：实现、修改或核对 SUB/LIB/PLAY/BG/DL/DB/STAT/NFR 验收项、数据模型与流程口径时读 `docs/计划书.md`。
- **后台播放设计**：修改播放服务、媒体通知、音频焦点、任务划掉或离线文件校验时读 `docs/M4-后台与系统集成交付报告.md`（含队列镜像设计与人工验证步骤）。
