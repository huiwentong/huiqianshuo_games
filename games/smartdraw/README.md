# 智慧画图

在 Freeplane 打开 [智慧画图.mm](智慧画图.mm)，选中中心节点，按 Insert 添加子主题，保存即可。当前等待玩法说明，入口保持隐藏。

## 本分支验证

从工作树根目录运行以下命令。初始化脚本只在本次 Gradle 调用中加载游戏库，主应用 APK 暂不包含它。

~~~powershell
. ./scripts/env.ps1
./gradlew.bat -I games/smartdraw/preview.init.gradle :games:smartdraw:testDebugUnitTest :games:smartdraw:assembleDebug :app:assembleDebug --offline
./scripts/check-scope.ps1 -Id smartdraw -Base main
~~~

## 新游戏默认流程建议（供维护者纳入根规则）

1. 先检查分支、工作树和模块，已有内容直接复用。新游戏由维护者按 docs/WORKTREE.md 注册隐藏骨架，构建并提交。
2. 从该提交创建 game/<id> 分支，工作树放在 .cache/worktrees/<id>。子 agent 阅读根目录和模块规则，检查开发环境。
3. 在 games/<id>/ 下创建以游戏名命名的 Freeplane .mm，只有游戏名中心节点。已有脑图原样保留。
4. 检查改动范围、模块测试和集成构建，交付分支、工作树和脑图路径。等待用户填写并指示开始开发，期间不设计玩法、不启用入口。

## 本次交接

本分支已按模板生成 games/smartdraw。维护者接入时复用现有文件，在 settings.gradle.kts、app/build.gradle.kts 和 GameRegistry.kt 分别注册 :games:smartdraw、应用依赖和 dev.local.games.gsmartdraw.Entry。正式注册后移除 preview.init.gradle，改用 ./scripts/test-game.ps1 -Id smartdraw -Offline 验证。
