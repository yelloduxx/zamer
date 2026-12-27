# Zamer

[![下载 APK](https://img.shields.io/github/v/release/yelloduxx/zamer?style=for-the-badge&logo=android&logoColor=3DDC84&label=%E4%B8%8B%E8%BD%BD%20APK&labelColor=172B2A&color=14765A)](https://github.com/yelloduxx/zamer/releases/latest/download/zamer.apk) · [更新说明](https://github.com/yelloduxx/zamer/releases/latest)

<table>
  <tr>
    <td><a href="README.md">English</a></td>
    <td><a href="README.ru.md">Русский</a></td>
    <td><a href="README.es.md">Español</a></td>
    <td><a href="README.de.md">Deutsch</a></td>
    <td><strong>简体中文</strong></td>
  </tr>
</table>

Zamer 是一款适用于 HOTO 和小米激光测距仪的开源 Android 应用。它通过蓝牙接收测量数据，可以计算面积、体积和高度，也可以绘制平面图。应用可离线使用，无需安装米家或登录小米账号。

## 安装

在[最新版本](https://github.com/yelloduxx/zamer/releases/latest)的 **Assets** 下下载 `.apk` 文件，然后在手机上打开。更新时请直接覆盖安装之前的官方版本，以保留测量记录和草图。

## 功能

- 点击按钮或左右滑动，即可在长度、面积、体积和高度四种模式之间切换。
- 每次测量的结果都会自动填入下一条边。点选某条边即可重新测量。
- 各模式分别保存自己的边长数据，重启应用后仍可继续使用。
- 计算结果会存入历史记录。你可以给结果命名，例如“厨房地面”，以后按名称搜索。
- 测量日志会记录每次测得的原始数值。点选最近的测量值，即可将它用于某条边。
- 长度可选米、厘米或英尺。以厘米显示时保留一位小数，精确到毫米。主题可选浅色、深色或跟随系统，也支持 Material You 动态配色。

## 如何测量墙高

选择**高度**模式即可观看动画教程。即使选择了**不再显示**，也可以点击测量卡片右上角的 **ⓘ** 重新打开教程。

1. 将测量基准设为测距仪后端。把测距仪放在地面上，沿地面瞄准墙脚，按下测量键。
2. 保持测距仪后下角的位置不变，向上倾斜测距仪，瞄准第一个测量点正上方的墙顶，再按一次测量键。

测得的高度为估算值。受机身形状影响，倾斜测距仪时支点可能发生偏移。

## 草图与导出

- 在点阵网格上绘制平面图，或在照片上标注尺寸、添加文字。误清空草图后，点击**撤销**即可恢复。清空之前的操作也能继续撤销。
- 点按线段即可将下一次测量结果标在线上。拖动选中的线段即可移动，拖动任一端的圆点时会显示放大镜，方便精确定位。双击线段可手动输入长度，点按空白处可取消选择。
- 点按矩形后，拖动角点可绕中心旋转，拖动内部可移动。
- 绿色圆环表示松手后两个端点将连接。修改尺寸时，已连接的端点会保持连接。要从已选中的端点画新线，请先点按空白处取消选择。
- 点按齿轮可选择单位（米、厘米或英尺），并分别设置对齐、端点连接、放大镜和按测量值缩放。开启缩放后，新测量值会改变图形大小。平面图默认开启缩放，照片默认关闭。照片按首次测量的长度确定比例，透视会影响比例。
- 可将草图保存到相册，或以 PNG 图片的形式分享。
- 要在 FreeCAD 等 CAD 软件中打开平面图，请选择 **导出 → 分享 DXF 文件（CAD）**。DXF R12 文件以毫米为单位，比例为 1:1，尺寸和注释分别保存在不同的图层中。
- `UNMEASURED` 图层包含尚未测量的线段。`MISMATCH` 图层包含绘制长度与实测值相差超过 2 毫米的线段。由于照片没有固定比例尺，照片上的草图无法导出为 DXF。

## 使用要求

- 支持低功耗蓝牙（Bluetooth LE）的 Android 12 或更高版本设备。
- HOTO QWCJY001 或小米 MJJGCJYD001QW 激光测距仪。尚未测试这两个品牌的其他型号。

**小米 MJJGCJYD001QW** 的测量基准需在测距仪上切换。在 Zamer 中更改单位不会改变测距仪屏幕上的显示单位。

## 配对

1. 开启测距仪。
2. 打开 Zamer 并授予蓝牙权限。应用不会请求位置权限。
3. 在列表中选择测距仪。

测距仪同一时间只能与一个应用配对。如果改与其他应用配对，Zamer 会显示“需要重新配对”。点击**配对**即可重新连接，历史记录会保留。

## 构建

需要 JDK 17 和 Android SDK（compile SDK 36）。

```bash
./gradlew testDebugUnitTest assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 项目结构

| 路径 | 内容 |
|---|---|
| `app/src/main/java/dev/bezh/zamer/ble/` | 设备扫描、GATT 连接、小米身份验证和 AES-CCM |
| `app/src/main/java/dev/bezh/zamer/domain/` | 测量模式、计算和数字格式化 |
| `app/src/main/java/dev/bezh/zamer/data/` | 使用 DataStore 保存设置、配对信息和历史记录 |
| `app/src/main/java/dev/bezh/zamer/ui/` | 使用 Material 3 Expressive 的 Compose 界面 |
| [`docs/PROTOCOL.md`](docs/PROTOCOL.md) | 测距仪的蓝牙协议 |

单元测试使用参考向量验证加密功能，并回放已记录的登录过程和实际测量数据。测试中的配对令牌已在所有设备上失效。

## 致谢

感谢 [@aManuel2500](https://github.com/aManuel2500) 添加对小米测距仪的支持、实现撤销清空草图和导出 DXF 的功能，并提供测试和文档。

## 免责声明

Zamer 是独立项目。HOTO 和小米未参与开发，也未为本应用背书或提供技术支持。“HOTO”、“Xiaomi”和“Mi”均为各自权利人的商标。

## 许可证

Zamer 采用 [Apache 许可证 2.0](LICENSE)。
