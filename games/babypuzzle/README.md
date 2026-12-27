# 宝宝拼图

Android 入口为 `dev.local.games.gbabypuzzle.Entry`。保留 [桌面试玩](desktop/play.html) 和 [设计脑图](宝宝拼图.mm)。

## 玩法与资源

- 左边显示半透明底图，右边排列打乱的图块。拖到对应位置，或先点图块再点位置。放对后锁定，放错不计分、不移除。拼完可切到下一幅。
- 支持 4 块、9 块、看原图、重新拼、上下翻页和 20 幅画册。切换难度或图片会开始新一局。
- 构建时从 `desktop/art`、`desktop/books.js` 和 `desktop/meadow.mp3` 生成 `assets/babypuzzle`。仅打包 JPEG、署名目录和 MP3，离线运行。安卓端按目录中的 x 值裁切跨页插画，按需解码。
- 插画来自 [Book Dash](https://bookdash.org/)，使用 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。每幅画的原书名、作者、插画师、原书和原图链接在「绘本来源与署名」中可查看和复制。
- 原创配乐《草地上的小脚步》循环播放，音量系数 0.32，切图不中断。音乐开关使用公共 AudioSettings.music，暂停时停播，恢复时重新读取开关，销毁时释放播放器。
- 每块首次正确归位时响一声轻快的“啵”（`res/raw/babypuzzle_placed.mp3`）。拖动和点选共用这一反馈，放错、重复放置及恢复存档时不响。
- 最后一块归位时两侧撒花并弹出下一幅预览，归位音响起约 210 毫秒后接通关铃声（`res/raw/babypuzzle_win.mp3`）。两种音效跟随公共 AudioSettings.sound，独立于音乐。暂停时停止音效、取消待播放的铃声并暂停动画，回来不会重播。
- 选「再看看」或按返回键保留完成画面。确认后保持难度进入下一幅，第 20 幅会询问是否回到第一关。载入已完成的存档不会重复庆祝。

## 存档

SharedPreferences 文件为 `babypuzzle`，键为 `round_v1`。值依次为从零开始的绘本序号、每边块数、已拼位置的位掩码、逗号分隔的托盘顺序，字段间使用竖线。只保留最近一局，开始新局及拼对时写入。无效存档回到第一幅 4 块模式。

## 测试与交接

在工作树根目录执行以下命令，全程无需启动模拟器。

~~~powershell
./scripts/check-scope.ps1 -Id babypuzzle -Base main
./scripts/test-game.ps1 -Id babypuzzle -Offline
. ./scripts/env.ps1
./gradlew.bat :games:babypuzzle:assembleDebug :games:babypuzzle:lintDebug --offline
./scripts/build.ps1 -Offline
~~~

构建任务检查 20 张图的解码和长宽比。单元测试覆盖采样、40 组拼合、误放和锁定、落点边界、存档恢复和损坏回退。

主项目已注册游戏库、应用依赖和大厅入口。模块入口已启用，Activity 不对外导出。

设备验收应覆盖从大厅进入、两种难度的拖动和点选、原图与画册、退出后重进、前后台音乐、与大厅共享开关及其他游戏回归。启动模拟器需用户明确授权。

通关时分别检查两种难度下的撒花、单次音效和下一幅预览。尝试关闭弹窗、确认跳转及末关回绕，在弹窗中切到后台并恢复，再次进入已完成的存档。分别关闭音乐或音效检查两者互不影响。
