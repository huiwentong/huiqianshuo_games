# 打砖块（brick）子 Agent 指南

## 接手与协作

- 先读[仓库规则](../../AGENTS.md)、[开发流程](../../docs/WORKTREE.md)和[玩法与验收](README.md)。在主目录用 git worktree list 定位 game/brick，当前目录为 .cache/worktrees/brick。进入后用 git status -sb 核对分支及已有改动。下文命令均在该工作树根目录执行。
- 只改 games/brick/ 内的源码、资源、测试和文档。开工前用 git diff HEAD main -- games/brick/ 核对已提交差异。该命令看不到主工作区未提交的修改，遇到并行开发时另查主工作区状态，向主 Agent 核对重叠文件和接口，避免覆盖在途修改。
- app、core、公共脚本、注册、包名和签名由主 Agent 维护。需要公共改动时说明调用场景、所需接口及兼容性影响。不要自行合并 main、发布 APK 或把子工作树测试包发到网盘。
- 未经用户明确允许，禁止启动或重启 Android 模拟器，包括无窗口运行、崩溃重试和通过脚本、IDE、Gradle 或其他 Agent 间接启动。先检查脚本，尤其是 scripts/run-game.ps1。构建、测试和排查请求本身不含启动许可。

## 代码与兼容性

- Entry.kt 已启用。保持游戏 ID brick、GameEntry 实现 dev.local.games.gbrick.Entry 和 brick_ 资源前缀。使用显式 Intent，GameActivity 不对外导出，退出调用 finish()。不引用其他游戏。
- Arcade.kt 负责关卡、碰撞、道具和状态转换，保持纯 Kotlin，便于独立模拟。CandyLevel.kt 定义 20 张地图，brick/2 按顺序存储格子，改布局需考虑版本迁移。CandyScene.kt 负责绘制与触点判定，GameActivity.kt 管理生命周期、音频与存档。音效和新增音乐分别遵循 AudioSettings 开关，暂停时停止计时和音频，退出释放资源。
- 保留 SharedPreferences 文件 brick 中的 level（最高解锁关卡）与 best_1 至 best_20（各关最高分）。扩展存档时验证旧档和缺失字段，区分局内进度与通关记录。玩法、存档或验收方式变化时同步更新 README.md。

## 调试技巧

- **穿砖或卡球**　先在 Rules.kt 固定关卡、球的位置和速度、挡板位置及时间步长。用 1/60 秒复现，再试慢帧。检查 advance 拆分后每步位移不超过 R/2，反弹后速度大小保持不变。最后一块砖迟迟打不到时，检查 bounce 的最小偏角。区分 FIRE 穿透与普通碰撞。
- **触点偏移**　画面按 360 × 640 逻辑坐标等比居中。触摸坐标先扣除屏幕安全区，再减去 CandyScene 的 left 和 top，最后除以 scale。对照 draw 与 tap，重点检查有边距的屏幕、挡板两端和加宽后的边界。
- **恢复时跳帧**　检查失焦、onPause 和返回键路径。暂停期间球、掉落物及道具倒计时应冻结，继续时重置 tick，避免把后台时间算进下一帧。

## 验证与交接

~~~powershell
.\scripts\check-scope.ps1 -Id brick -Base main
.\games\brick\test-rules.ps1
.\scripts\test-game.ps1 -Id brick -Offline
git diff --check
git status -sb
~~~

- test-rules.ps1 独立运行 Rules.kt 的 main，覆盖 20 关布局与通关模拟、球速、暂停、道具和掉命。若找不到 Kotlin 编译器，先按开发流程运行 .\scripts\build.ps1 准备 Gradle 缓存，再重跑。离线依赖不全时去掉 -Offline。
- test-game.ps1 执行模块 testDebugUnitTest 和 :app:assembleDebug，随后调用 test-rules.ps1。Gradle 成功或 NO-SOURCE 均不能证明规则模拟通过，分开记录两项结果。构建后用 .\games\brick\test-preview.ps1 在 Android Studio Layoutlib 下检查横竖屏，不启动模拟器。
- 有可用设备时按 README.md 验收，补查手机和平板的触控、运行中返回先暂停再退出、切后台再继续、音效开关、重进选关及旧档。遇到签名冲突不要卸载或清数据，交主 Agent 用主工作区包验证升级。
- 只暂存本次任务涉及的模块文件，提交后重跑范围检查。向主 Agent 报告分支、提交号、改动范围、规则测试、集成构建、设备实测与未验证项、遗留问题及所需公共改动。
