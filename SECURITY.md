# Security Policy / 安全说明

## 报告安全问题

如发现本模块存在安全问题，请通过 GitHub Issue 或仓库维护者邮箱私下联系（jiugeyo），不要在公开 Issue 中附带敏感信息（token、密钥、用户数据）。

## 模块安全模型

- 模块是一个 LSPosed 插件，仅在被选入作用域且由用户显式启用的应用进程内运行。
- 模块本身**不申请任何危险权限**，**不进行任何网络请求**，不收集、不上传用户数据。
- 模块只通过 `XSharedPreferences` 读取自己的开关配置，不读取目标应用的其它数据。
- Hook 逻辑只针对 `AdaptedApps` 注册的应用，不 hook 系统进程或未登记应用；不重打包、不修改目标应用 APK。

## 状态回传通道（HookStateReceiver）

- 组件：`com.jiugeyo.hookhub.ui.HookStateReceiver`，`android:exported="true"`，接收动作 `com.jiugeyo.hookhub.ACTION_HOOK_STATE`。
- 仅接受 `HookRegistry` 已登记的 `(app, feature)` 与固定状态值 `OK / FAILED / DISABLED`；其它输入一律忽略。
- 写入内容仅限模块自身 `SharedPreferences("hookhub_state")` 中的状态字符串、详情与时间戳，不含敏感信息，也不会触发任何代码执行路径。
- 该接收器暴露是为了让目标进程（不同 uid）能回传 hook 状态；如需进一步收敛，可在模块内加签名校验/白名单配置，但需同步更新 AGENTS.md 与 HOOKS.md。

## 配置读取通道（ConfigProvider）

- 组件：`com.jiugeyo.hookhub.core.ConfigProvider`，authority `com.jiugeyo.hookhub.config`，`android:exported="true"`，**只读**。
- 用途：部分 ROM 对 `/data/data` 做了应用隔离，目标进程内 `XSharedPreferences` 读不到模块私有 prefs（会静默回退默认值）；模块通过该 Provider 向目标进程返回模块 UI 的开关值。
- 仅响应 `AdaptedApps` 与 `HookRegistry` 已登记的 `(pkg, featureId)` / `pkg`，返回固定 `"1"` / `"0"` 布尔值；不暴露任意键、不含用户数据、不接收写入（insert/update/delete 返回 null/0）。
- 目标进程读取顺序：`ConfigProvider` → `XSharedPreferences` → feature 默认值。

## 密钥与凭据政策

- 任何 keystore、私钥、密码、GitHub token **禁止入库**（见 `.gitignore`）。
- CI 签名密钥仅通过 GitHub Actions Secrets 提供：
  `RELEASE_KEYSTORE_BASE64` / `RELEASE_KEYSTORE_PASSWORD` / `RELEASE_KEY_ALIAS` / `RELEASE_KEY_PASSWORD`。
- 如密钥曾意外提交或泄露，请立即轮换 keystore 并重新发版。

## 数据合规

- 不记录、不收集用户行为与隐私数据。
- Hook 日志仅写本机 logcat，格式为 `[HookHub][包名][feature] 状态`，不含用户内容。

## 公开 CI 签名 keystore（signing/hookhub-ci.p12）

- 仓库内 `signing/hookhub-ci.p12` 是**公开、非机密**的专用构建签名（PKCS12，alias `hookhub`，密码 `hookhub-ci-key-2026`，证书 SHA-256 `69FAD118A7647D52E3B26EA113B44E8E0DF0555BB9B04A88A2DE26C6C8C47995`）。
- 用途：让所有默认 CI 构建使用同一签名，用户更新 APK 时可直接覆盖安装，无需卸载重装。
- 优先级：GitHub Secrets 中的私密 release keystore（`RELEASE_KEYSTORE_BASE64` 等）会覆盖该公开签名；仓库中**只允许**提交这一个公开 CI keystore，任何真实/私人密钥仍严禁入库。
