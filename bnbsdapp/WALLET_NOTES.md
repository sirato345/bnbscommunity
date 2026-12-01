# 钱包与交易问题记录

记录 dapp 钱包相关的排查结论，避免重复犯错。

## 当前方案

- 使用 LI.FI widget **原生钱包管理**：[src/App.tsx](src/App.tsx) 的 `WidgetConfig` 里没有 `walletConfig`，[src/main.tsx](src/main.tsx) 里没有外层钱包 Provider。
- 不要再叠加外部 wagmi 配置，也不要加 `usePartialWalletManagement` / `forceInternalWalletManagement`。
- `postinstall` 运行两个补丁，两个都需要保留：
  - `scripts/patch-lifi-widget.mjs`：token 列表优先显示 BNBs 等 featured token。
  - `scripts/patch-wagmi-metamask.mjs`：把 `@wagmi/connectors` 里 MetaMask SDK 的链同步重试从约 1 秒延长到 60 秒。

## 已踩过的坑

### 1. 报错 `The current chain of the connector ... does not match the connection's chain`

- 现象：同链、跨链都无法交易。报错两个方向都出现过（钱包在 Arb、要求 BSC；钱包在 BSC、wagmi 记录还是 Arb）。
- 原因：wagmi 记录的连接链和钱包实际所在的链不同步。
- 曾经的问题代码：外部 `WalletProvider` 里 `getConfig()` 被调用两次，创建了两份不同的 wagmi 配置，一份给 `useSyncWagmiConfig`，另一份给 `WagmiProvider`。
- 教训：wagmi 的 `Config` 有状态，必须只创建一份（`useMemo` 或模块级常量），同步和 Provider 共用同一份。
- 最终做法：直接去掉外部配置，交给 widget 原生管理。此结论是推断，没有用真实钱包的切链流程完整复现过。

### 2. 钱包列表变少 / 显示 "Available wallets not found"

- 原因：去掉 `forceInternalWalletManagement` 后，widget 改用外部 `WalletProvider` 的钱包管理，列表只剩外部配置里的连接器，甚至为空。
- 教训：只改类型检查通过不等于能用。改钱包相关配置后，必须实际打开页面，点 Connect wallet 看列表。

### 3. 页面打不开：`Cannot read properties of null (reading 'breakpoints')`

- 原因：`WalletManagementProvider` 需要外层有 MUI `ThemeProvider`。
- 教训：照搬另一个项目的 Provider 结构时，要连主题等外围依赖一起核对。现已不再使用外部 Provider，仅作记录。

### 4. 手机浏览器连接 MetaMask 报 "连接 Arb 链失败"

- 原因：手机端没有 MetaMask 扩展，widget 会用 MetaMask SDK 连接器，通过深链跳到 App。连接时 widget 会请求切到它记住的"From 链"（可能是 Arb）。SDK 的切链检查默认只重试约 1 秒，用户还没从 App 返回就判定失败。
- 做法：保留 `patch-wagmi-metamask.mjs`，等待时间延长到 60 秒。
- 教训：**不要因为某个配置下补丁不起作用，就判断补丁没用。** 补丁是否生效取决于最终是否创建了 MetaMask SDK 连接器，切换钱包管理方式后要重新核对。曾错误地删除过这个补丁。

### 5. 跨链结果变成 WETH（Bridge partially successful）

- 现象：Arb → BSC 跨链兑换 BNBs，桥已完成，目的链兑换失败，用户收到 BSC 上的 WETH。
- 原因：BNBs 流动性低，目的链上"先收 WETH 再兑换"的第二步滑点或流动性不足。不是钱包代码问题，资金没有丢。
- 处理：在 BSC 上用 dapp 把 WETH 直接换成 BNBs（同链兑换）。
- 注意：`maxPriceImpact` 目前为 1，放宽会增加用户价格损失，改动前要评估。

## 修改钱包配置后的检查清单

1. `npx tsc -b` 类型检查通过。
2. 启动 `npx vite`，打开页面确认无页面报错。
3. 点 Connect wallet，确认钱包列表完整（MetaMask、WalletConnect、Coinbase、OKX、Solflare 等）。
4. 用 MetaMask 扩展小额实测：同链、Arb → BSC、BSC → Arb 各一次。
5. 用手机浏览器 + MetaMask App 实测连接和切链，先清除站点本地数据。
6. 不要误删 `postinstall` 里的补丁；删除任何脚本前，先确认它在当前钱包方案下是否仍会被用到。
7. 不要在没有真实钱包验证的情况下宣称问题已修复。

## 依赖说明

- 直接依赖里保留 `@lifi/sdk`，因为 `src/App.tsx` 引用了它的类型。
- `@bigmi/*`、`@lifi/wallet-management`、`@mysten/sui` 等是 `@lifi/widget` 的间接依赖，不需要在 `package.json` 里声明。
