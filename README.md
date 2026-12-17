# 包裹管家 · Android 原生版

一个可安装在手机上的快递聚合查询应用：查询物流、按状态管理包裹、后台定时刷新、状态变化通知和桌面小组件。

[![Build](https://github.com/ipp-agent/parcelhub-android/actions/workflows/build.yml/badge.svg)](https://github.com/ipp-agent/parcelhub-android/actions/workflows/build.yml)

## 功能

- **包裹列表**：按运输中、派送中、已签收、异常和已归档分组展示，支持搜索、备注、编辑、归档与删除
- **单号查询**：手动查询或批量刷新；部分快递需要填写手机号后四位进行校验
- **后台刷新**：按固定间隔检查未归档包裹，状态变化时发送本地通知
- **桌面小组件**：显示在途数量、派送数量和最新物流动态
- **本地存储**：包裹数据仅保存在应用私有存储中
- **常驻后台模式**：可选前台服务，提高部分国产 ROM 上的后台存活率
- **开机恢复**：设备重启后恢复后台刷新任务

## 安装

1. 从 [Releases](https://github.com/ipp-agent/parcelhub-android/releases) 下载最新 APK。
2. 安装并允许「安装未知来源应用」。
3. 打开应用并授予通知权限；后台刷新还需要允许应用后台运行。

_debug APK 可从 Actions 页面下载，仅供测试。_

## 后台保活设置

Android 厂商系统通常会限制后台任务。若后台刷新不及时，请在系统设置中为应用允许自启动、后台运行，并关闭电池优化；部分系统还需要在省电策略中选择「无限制」。开启应用内的常驻后台模式可以进一步降低任务被系统清理的概率。

## 数据与隐私

- 包裹列表、备注和设置保存在手机本地，不提供账号同步，也不接入自有后端。
- 查询或刷新时，快递单号、可选的快递公司代码和手机号后四位会通过 HTTPS 发送给第三方物流查询接口。该接口并非快递公司官方服务，其可用性、数据准确性和数据留存策略不受本项目控制。
- 失败提示不会展示包含单号的请求 URL 或底层异常细节。
- 卸载应用会清除本地数据；更换设备或清理应用数据不会自动迁移。

## 权限说明

- **网络**：仅用于向第三方物流接口发起 HTTPS 查询。
- **通知**：用于包裹状态变化提醒和常驻后台模式的状态通知。
- **开机启动**：用于设备重启后恢复后台刷新任务。
- **前台服务**：仅在用户开启常驻后台模式时使用。

## 构建

推送 `main` 会构建 debug APK；推送 `v*` 标签时会构建签名 APK 并发布 GitHub Release。本地构建需要 JDK 17 和 Android SDK：

```bash
./gradlew assembleDebug
```

本地构建签名包时，可设置 `KEYSTORE_FILE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD` 后执行 `./gradlew assembleRelease`。

## 技术栈

Kotlin + Android SDK + WorkManager + AppWidget + SharedPreferences + `HttpURLConnection`，无第三方推送服务。

## License

MIT © ParcelHub Contributors
