# 智慧画图

按 [智慧画图.mm](智慧画图.mm) 为 1～3 岁宝宝设计。竖屏，左侧工具栏，右侧白色画纸。默认使用红色圆头刷。

- 铅笔拖动时预览直线，松手确定。刷子可选圆头、宽刷和星星，笔尖有 8 dp 防抖距离。橡皮擦恢复白底。
- 颜料提供十色。图章提供恐龙、小狗、兔子、猫咪、三角形、方形、圆形、六边形和五角星，轻点一次盖一个。
- 在系统双击时限内连续轻点同一位置，按当前颜色填充连通的同色像素。按上下左右判断连通，接触画纸边缘就取消。单击等待双击时限后生效。
- 新画纸需确认。返回先关闭选项，再退出游戏。未保存时退出有提示。当前画纸只在内存中保留，进程终止会丢失未保存内容。
- 保存导出白底 PNG 到相册 Pictures/SmartDraw，不含工具栏。Android 8～9 首次保存需要写入权限，Android 10 起使用 MediaStore。没有计时或背景音乐，工具点击音效跟随公共音效开关。

## 本分支验证

工作树根目录执行以下命令。临时脚本会在模块 build 下生成大厅源码副本，仅供此分支调试，不要与 clean 同时运行。正式注册前直接构建主项目不会显示智慧画图。

~~~powershell
. ./scripts/env.ps1
./gradlew.bat -I games/smartdraw/preview.init.gradle :games:smartdraw:testDebugUnitTest :games:smartdraw:assembleDebug :app:assembleDebug --offline "-Pkotlin.compiler.execution.strategy=in-process"
./scripts/check-scope.ps1 -Id smartdraw -Base main
~~~

设备验收时，从大厅进入，检查笔刷防抖与直线预览、十色和全部图章。画闭合框双击内部，擦开边缘后换色双击，确认不会外溢。切后台再返回，检查新建取消、未保存退出提示、拒绝写入权限和相册实际 PNG。最后检查返回大厅及旧游戏入口。调试签名可能与主工作区不同，请勿清除已有存档。

## 新游戏默认流程建议（供维护者纳入根规则）

1. 先检查分支、工作树和模块，已有内容直接复用。新游戏由维护者按 docs/WORKTREE.md 注册隐藏骨架，构建并提交。
2. 从该提交创建 game/<id> 分支，工作树放在 .cache/worktrees/<id>。子 agent 阅读根目录和模块规则，检查开发环境。
3. 在 games/<id>/ 下创建以游戏名命名的 Freeplane .mm，只有游戏名中心节点。已有脑图原样保留。
4. 检查改动范围、模块测试和集成构建，交付分支、工作树和脑图路径。等待用户填写并指示开始开发，期间不设计玩法、不启用入口。

## 本次交接

本分支已按模板生成 games/smartdraw。维护者接入时复用现有文件，在 settings.gradle.kts、app/build.gradle.kts 和 GameRegistry.kt 分别注册 :games:smartdraw、应用依赖和 dev.local.games.gsmartdraw.Entry。正式注册后移除 preview.init.gradle，改用 ./scripts/test-game.ps1 -Id smartdraw -Offline 验证。
