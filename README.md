# 惠千朔的游戏乐园

[多 Agent 与 Worktree 开发流程](docs/WORKTREE.md) · [协作规范](AGENTS.md) · [游戏模板](templates/game-template)

大厅提供七款离线游戏。大厅和六款单人游戏跟随系统屏幕方向，双人坦克大战使用横屏。选择游戏后点击“开始游戏”，快乐戳气球和无敌打飞机另有战绩入口。大厅音效开关适用于全部游戏，音乐开关控制大厅和有背景音乐的游戏。

| 游戏 | 开始游玩 | 本机保存 |
| --- | --- | --- |
| [快乐戳气球](games/balloon/README.md) | 点“开始闯关”，收集星星并避开炸弹 | 本关气球、星数、倒计时、奖励、成就和战绩 |
| [消消乐](games/match3/README.md) | 点击或滑动交换相邻水果，限步达标 | 棋盘、特殊水果、剩余步数、分数和关卡 |
| [打砖块](games/brick/README.md) | 发球后左右拖动挡板，接住道具 | 剩余砖块、球与挡板、生命、道具、解锁进度和各关最高分 |
| [无敌打飞机](games/skyfighter/README.md) | 普通关击落「关卡号 + 5」架敌机，每逢第 4、8、12 等关击毁首领 | 战场、本关击落数、生命、补给、积分、升级、最高分和关卡 |
| [智慧画图](games/smartdraw/README.md) | 选笔刷画线，盖图章，双击封闭区域填色 | 自动保留最近画稿，可另存 PNG 到相册 |
| [宝宝拼图](games/babypuzzle/README.md) | 选择绘本，拖动或点选拼好 4 块或 9 块图案 | 最近一局的绘本、难度、已拼位置和托盘顺序 |
| [双人坦克大战](games/tank/README.md) | 同屏双人拖动坦克，自动开火，可选合作、对战或大乱斗 | 最近一局的模式、地图、坦克、基地、波次及最高合作关卡 |

## 本地进度和更新

从 4.8 升级到 4.9 时，无敌打飞机会保留旧战场和得分。旧版没有单独记录本关击落数，这一项从零开始计算。此后再进入游戏会恢复已保存的击落数。

直接覆盖安装相同应用 ID、相同签名的新版 APK，保留应用私有目录。每款游戏分别保存最近一局或画稿，切换游戏不会替换另一款的进度。更新前推荐先暂停或返回大厅。卸载、清除应用数据或更换设备后不会从云端恢复。旧版没有记录的局中状态无法补回。

有即时操作的游戏恢复后先等待确认。气球和打砖块在暂停页继续，飞行游戏点“继续游戏”，坦克在模式页点“继续上局”。消消乐、拼图和画图直接打开上次的内容。开始新局或确认换纸会替换该游戏原有的临时进度。

## 云朵邮局动态背景

大厅用航空明信片展示选中的游戏。七个入口默认上四下三，黄底和红色勾章标出当前选择。横屏平板左右并排，竖屏上下排列，窄窗口或大字体可换行和滚动。修改 [LobbyLayout.kt](app/src/main/java/dev/local/balloons/lobby/LobbyLayout.kt) 时，运行 `./scripts/test-lobby.ps1` 检查卡片宽度、标题空间和音乐轮播。

[CloudPostOffice.kt](app/src/main/java/dev/local/balloons/lobby/CloudPostOffice.kt) 使用蓝天底图和两张透明图集实时绘制 24 秒循环。大厅按约 30 帧每秒更新动画，离开大厅暂停，返回时从原进度继续。进入大厅时系统动画已关闭则显示静态场景。

替换 `app/src/main/res/drawable-nodpi/lobby_characters.webp` 或 `lobby_toys.webp` 时保留 1254 × 1254 图集布局，或同步修改裁切区域和转轴。验收时检查横竖屏、风车与螺旋桨轴心、循环接缝以及游戏返回后的动画。

## 项目结构

| 目录 | 职责 |
| --- | --- |
| [app](app/src/main/java/dev/local/balloons) | 唯一应用入口、Compose 大厅和游戏注册表 |
| [core/game-api](core/game-api/src/main/java/dev/local/gameapi) | GameEntry 接口、展示信息和共享音频设置 |
| [games](games) | 每款游戏独立 Android Library，包含游戏 Activity、规则、绘制、资源及测试 |
| [scripts](scripts) | 环境、构建、模拟器、桌面预览及测试脚本 |

主应用通过 [GameRegistry](app/src/main/java/dev/local/balloons/registry/GameRegistry.kt) 读取游戏入口。子游戏不依赖主应用，通过 finish() 返回大厅。气球存档沿用 audio 文件中的 balloons.profile.v1，应用 ID 保持不变。

## 构建

在项目根目录打开 PowerShell，执行以下命令。脚本会为当前会话加载本机已有的 JDK 和 Android SDK，Gradle 依赖缓存放在项目的 .cache 目录。

~~~powershell
.\scripts\check-env.ps1
.\scripts\build.ps1
~~~

构建脚本会生成并验证调试签名。输出文件为 [app-debug.apk](app/build/outputs/apk/debug/app-debug.apk)。首次成功构建后可用以下命令离线重建。

~~~powershell
.\scripts\build.ps1 -Offline
~~~

如需直接使用命令行工具，请先加载环境。更换电脑后可调整 [env.ps1](scripts/env.ps1) 中的两个本机路径。

~~~powershell
. .\scripts\env.ps1
.\gradlew.bat :app:assembleDebug
adb version
~~~

## 版本与范围

- JDK 17、Android SDK Platform 35、Build Tools 35.0.0、Platform Tools。
- Gradle 8.11.1、Android Gradle Plugin 8.9.2、Kotlin 与 Compose 编译器插件 2.1.20。
- 合集应用 dev.local.balloons，最低 Android 8.0（API 26），目标 API 35。
- 调试 APK 仅用于测试。未配置正式签名。

《快乐戳气球》的规则、存档和历史截图见[游戏说明](games/balloon/README.md)。


## 验证与试玩

- 运行 `.\scripts\test-game.ps1` 单独模拟气球对局。加上 `-Id` 和游戏 ID（balloon、match3、brick、skyfighter、smartdraw、babypuzzle 或 tank）会构建整个应用并运行指定游戏的规则测试。
- 本机可运行 `.\scripts\play-desktop.ps1` 使用已安装的 Android Studio Layoutlib 试玩。修改代码后先重新构建。桌面版使用鼠标和独立的 `.cache/desktop-profile.txt` 存档，不与 APK 同步。
