# SpanPreview (Multi-Version)

纯客户端（Client-Only）高颜值虚线范围与边界可视化模组，**LumenPreview** 的配套姐妹模组。零服务端安装、零网络包、零前置依赖、零 Mixin。

## 分支与版本说明
`main` 默认分支指向最新维护版本（当前为 **Forge 1.21.1**）：

| 分支 | 加载器 | Minecraft | Java | 构建产物 |
| --- | --- | --- | --- | --- |
| `main` / `forge-1.21.1` | Forge `52.1+` | `1.21.1` | `21` | `spanpreview-1.0.0+forge-1.21.1.jar` |
| `fabric-1.21.1` | Fabric | `1.21.1` | `21` | `spanpreview-1.0.0+fabric-1.21.1.jar` |
| `forge-1.20.1` | Forge `47.3+` | `1.20.1` | `17` | `spanpreview-1.0.0+forge-1.20.1.jar` |
| `fabric-1.20.1` | Fabric | `1.20.1` | `17` | `spanpreview-1.0.0+fabric-1.20.1.jar` |

## MVP 核心功能（纯客户端 100% 精确计算）
- **信标（Beacon）**：方形水平范围（`20 / 30 / 40 / 50`）+ 四角渐隐竖向延伸线；已放置自动读取金字塔真实层级，手持默认满级（4 级）并支持 `[` / `]` 切换层级。
- **潮涌核心（Conduit）**：球形范围 `16 × floor(框架数 / 7)`（`32 / 48 / 64 / 80 / 96`）；采用三张正交虚线大圆 + 玩家高度水平切面环（避免水下花屏），满框架（42 块）附加柔和 `8` 格攻击内环。
- **避雷针（Lightning Rod）**：真实 `128` 格防雷覆盖范围虚线环 + 强距离淡出 + 中心微弱竖线引导（可在配置中切换为紧凑 `48` 格引导环）。
- **刷怪笼（Spawner）**：激活距离球（默认 `16` 格，优先读取服务端同步的 `RequiredPlayerRange`）+ 刷怪区虚线框（默认 `4` 格、垂直 `Y-1..Y+2`，优先读取 `SpawnRange`）。
- **区块 / 子区块边界**：柔和淡出虚线（独立快捷键 `F9` 循环切换：关闭 / `16×16` 区块 / `16×16×16` 子区块）。

## 审美与性能设计
- **克制低饱和配色**：冰青（信标）、海碧（潮涌）、暖铜（避雷针）、雾珊瑚 / 柔杏（刷怪笼）、雾灰 / 淡冰蓝（区块）。
- **双通道遮挡降透**：`LEQUAL_DEPTH_TEST` 正常绘制可见段，`GREATER_DEPTH_TEST` 低透明绘制被遮挡段，无需 Mixin 或自定义 Shader。
- **零每帧 `BlockPos` 分配**：`GeometryCache` 按 `(形状, 半径/层级, 虚线步长)` 缓存不可变相对顶点 `float[]`，渲染阶段仅做双精度相机相对坐标减法，超远坐标无抖动。
- **光影与截图友好**：`POSITION_COLOR` + 相机朝向薄丝带四边形（无 Windows OpenGL 线宽限制），`F1` 隐藏 HUD 时自动隐藏。

## 默认快捷键（均避开 LumenPreview 的 `F8` / `G` / `Alt+G`）
| 按键 | 功能 |
| --- | --- |
| `F7` | 切换总模式：自动（手持/准星） / 常开（扫描附近） / 关闭 |
| `F9` | 循环切换区块 / 子区块边界 |
| `[` / `]` | 降低 / 提高手持预览层级（信标 `1..4` 级 / 潮涌 `32..96` 格） |
| 未绑定 | 打开 SpanPreview 配置界面（Forge 也可从模组列表 → SpanPreview → 配置进入） |

## 构建与测试
```bash
./gradlew test build
```
（Fabric 版需前置 Fabric API；构建时请使用 JDK 21 运行 Loom。）

## 许可协议
本项目采用 **GNU Lesser General Public License v3.0 (LGPL-3.0)**，完整协议见 [LICENSE](LICENSE)。

## 下载
- CurseForge：[SpanPreview](https://www.curseforge.com/minecraft/mc-mods/spanpreview)（Project ID: `1897795`，审核通过后公开）
- 姐妹模组：[LumenPreview](https://www.curseforge.com/minecraft/mc-mods/lumenpreview)（Project ID: `1885901`）
