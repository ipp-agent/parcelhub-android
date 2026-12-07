# 包裹管家 · Android 原生版

![Build](https://github.com/ipp-agent/parcelhub-android/actions/workflows/build.yml/badge.svg)

一个可安装在手机上的快递聚合追踪 APP，支持**后台定时检查 + 状态通知 + 桌面小组件**。

## 功能

- 📋 **快递列表**：按状态分组展示，下拉刷新，支持备注/归档/删除
- 🔍 **单号查询**：输入单号即可查真实物流，支持 812 家快递公司，顺丰/中通等可填手机号后四位验证
- 🔔 **后台通知**：每 15 分钟后台检查一次，状态变化（揽收/派送/签收/异常）自动发通知
- 🏠 **桌面小组件**：显示在途数量、派送中件数和最新一条物流动态
- 💾 **本地存储**：数据只存手机，不上传服务器
- 🔋 **常驻后台模式**：可选前台服务，显著提升国产 ROM 上的后台存活率
- 🔄 **开机自启**：重启后自动恢复后台检查

## 安装

1. 打开 [Releases](https://github.com/ipp-agent/parcelhub-android/releases) 下载最新的 `ParcelHub-<版本号>.apk`
2. 点击安装，允许"安装未知来源应用"
3. 打开 APP，允许通知权限

> 想试用最新提交的版本，可在 [Actions](https://github.com/ipp-agent/parcelhub-android/actions/workflows/build.yml) 里下载 `parcelhub-debug-apk` 产物。

## 后台保活设置（重要）

Android 国产 ROM（小米/红米/华为/OPPO/vivo）默认会限制后台应用，请按机型设置：

- **小米/红米**：设置 → 应用设置 → 应用管理 → 包裹管家 → 省电策略 → 无限制；并在"自启动"中允许
- **华为**：设置 → 应用 → 应用服务 → 启动管理 → 关闭"自动管理"，手动允许自启动/关联启动/后台活动
- **OPPO/vivo**：设置 → 应用管理 → 包裹管家 → 允许后台运行/自启动，关闭电池优化

APP 设置页还提供「常驻后台模式」开关，开启后会显示一条常驻通知，进一步降低被杀概率。

## 数据来源

物流轨迹来自快递100 公共数据接口。如需更稳定的服务，可替换为自己的快递100/快递鸟 API key：
修改 `app/src/main/java/com/example/parcelhub/data/ApiClient.kt` 中的 `BASE` 常量及解析逻辑。

## 关于"手机号一键查所有快递"

该功能需要电商平台账号授权（如菜鸟裹裹），个人应用无法绕过授权直接按手机号反查包裹。本应用采用**单号查询 + 手机号后四位验证**，是目前合规可行的方案。

## 编译

推送到 `master` 会自动构建 debug APK；打 `v*` 标签会自动构建签名 APK 并发 Release。本地编译：

```bash
# 需要 Android SDK (API 34) 和 JDK 17+
export ANDROID_HOME=/path/to/android-sdk
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleDebug
# 输出: app/build/outputs/apk/debug/app-debug.apk
```

本地想要签名包时，设置 `KEYSTORE_FILE` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` 四个环境变量后执行 `./gradlew assembleRelease`。

## 技术栈

Kotlin + Android SDK + WorkManager（后台任务）+ AppWidget（桌面小组件）+ SharedPreferences（存储）+ HttpURLConnection（网络），无第三方推送依赖，零服务器成本。
