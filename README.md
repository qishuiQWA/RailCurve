# RailCurve · 铁路曲线

在 Axiom 里沿线路右键放点，预览双线高架，再按回车铺设。轨道、桥面、栏杆、接触网和立柱一起生成，使用原版方块，矿车可以双向运行。

A client-side Fabric add-on for Axiom. Draw a railway with Bézier curves or waypoints, edit the grade and preview the complete structure before placing vanilla blocks.

![R150 双线弯轨通车版，按实际方块数据离线渲染](docs/images/R150.png)

## 下载安装

从 **[GitHub Releases](https://github.com/qishuiQWA/RailCurve/releases/latest)** 下载 `RailCurve-0.5.0-mc26.3.jar`，放到对应实例的 `mods` 目录，移出旧版本后重启游戏。七个标准段已经包含在 Jar 中。

| 组件 | 已测试版本 |
| --- | --- |
| Minecraft Java 版 | 26.3 |
| Java | 25 |
| Fabric Loader | 0.19.5 |
| Fabric API | 0.164.0+26.3 |
| Axiom | 6.1.3 |

RailCurve 依赖 Axiom 6.1.3 的编辑器接口。多人游戏需要服务器支持 Axiom 并授予相应的编辑权限。RailCurve 仅安装在建造者的客户端。

## 试铺第一条线

1. 进入创造世界，在空地上方按右 Shift 打开 Axiom，选择「铁路曲线 · RailCurve」。
2. 选「自由绘制」，沿行进方向**依次右键放点**。两点生成直线，继续点可以拉弯。左键选中控制点，用三轴手柄调整位置。
3. 选择「预览成品」检查轨面、坡道和净空。按 Enter 提交。Ctrl+Z 撤销，Ctrl+Y 重做。
4. 在亮起的动力轨上放矿车，给它一点朝线路内部的初速度。开放端没有自动刹车。

贝塞尔模式用中间点控制弯度。「穿过每个点」模式适合精确指定路径。展开线形设置后，高度和左右方向可以分别选择算法。弯道倾角用外侧抬升和半砖表现，设计速度档位仅影响造型。

| 斜线中央槽 | 直坡收口 |
| --- | --- |
| ![45 度斜线](docs/images/diagonal.png) | ![坡道的连续中央槽](docs/images/straight_ramp.png) |

## 标准段

线路菜单提供三种直轨、R150 单轨和双线弯轨、四单元跨线桥和隧道口。选择标准段后，右键指定一个入口点，再调整旋转与镜像。

默认开启「通车修正」，会调整供电、支撑及部分弯轨。关闭后使用原投影中的非空气方块和状态，部分区段需要现场补足供电或支撑。

![四单元跨线桥](docs/images/crossing.png)

## 说明和验证

- [中文使用说明](使用说明.md) 包括操作、坡度、倾角、撤销及施工限制。
- [构建和测试](docs/BUILD.md) 说明如何用本地游戏依赖编译和验证 Jar。
- [0.5.0 测试记录](docs/TESTING.md) 说明原样模板核对和空矿车测试范围。

以上图片均由实际方块数据离线绘制。RailCurve 是独立制作的 Axiom 附加工具。
