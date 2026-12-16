<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

# 写した元の protocol

`index.ts` は、4rtofl/Gasho.Web の `packages/protocol/src/index.ts` を変えずに写したもの。`core/protocol` の Kotlin の型は、これから手で写した（`docs/decisions.md` の「protocol の型」）。

- 元の commit: `d9ceaa3d61c7cda8ba41181ff7a0b2655cecf60b`（Gasho.Web の main、2026-12-03）。`transcript.watch` だけは、4rtofl/Gasho.Web#40 で足した同じ文を先に写した（4rtofl/Gasho.Epic#43）。アカウントの型（`AgentAccount`・`AccountLogin`・`AgentAccounts`・`MachineAccounts`、`MachineInfo` と `capabilities` の `accounts`・`canManageAccounts`、`SessionCommand` の `account.*`、`CommandResult` の `login`・`stoppedTurns`）は、4rtofl/Gasho.Daemon#132（ブランチ `feat/132-accounts`）の `protocol/schema/protocol.ts` の同じ文を、元に入る前に先に写した（`Int` は `number` にした。`MachineAccounts` は、antigravity を拾わないよう claude・codex の 2 つの項目にした Daemon の直しに合わせた。4rtofl/Gasho.Mobile#22）。`AgentKind` の `antigravity` も、4rtofl/Gasho.Daemon の main の `protocol/schema/protocol.ts`（4rtofl/Gasho.Daemon#130）の同じ文を、元に入る前に先に写した（4rtofl/Gasho.Mobile#18）。セッションのアカウントの欄（`MachineInfo` と `capabilities` の `canPickAccount`・`canPickCodexAccount`、`SessionInfo.account`、`session.launch`・`session.fork`・`session.resume` の `account`、`account.logout` の `force`、`CommandResult.inUse`）は、4rtofl/Gasho.Web#193 の同じ文を、この `index.ts` の前後に合わせて写した（4rtofl/Gasho.Epic#498、4rtofl/Gasho.Mobile#35）。アカウントごとの使用量の欄（`UsageAgent`、`PlanUsage.account`、`MachineUsage.codex`、`MachineInfo` と `capabilities` の `canReadAccountUsage`、`usage.get`・`machine.usage`・daemon の `usage` の `agent`・`account`・`codex`）は、4rtofl/Gasho.Web#196 の同じ文を、`MachineUsage.codex` が使う `CodexLimitWindow`・`CodexLimits` は元の main の同じ文を、この `index.ts` の前後に合わせて写した（4rtofl/Gasho.Epic#500、4rtofl/Gasho.Mobile#36）。Beta 機能の型（`BetaPart`・`BetaFeature`・`BetaMissing`・`BetaConcluded`・`BetaInfo`・`ReleaseChannel`）、`snapshot` の `beta`、`HubToClient` の `beta`、`ClientToHub` の `features` は、Gasho.Web の main（`98f9fccffd30953f5be9397b2aaba291954cc2fc`）の同じ文を、この `index.ts` の前後に合わせて写した（`beta.set` は写していない。4rtofl/Gasho.Epic#647、4rtofl/Gasho.Mobile#39）。Fast の欄（`SessionInfo.fast`、`session.input` の `fast`、`AgentOperation`・`SwitchField` の `"fast"`、`MachineInfo.features` の説明）は、4rtofl/Gasho.Web#253 の同じ文を、元に入る前に、この `index.ts` の前後に合わせて先に写した（4rtofl/Gasho.Epic#780、4rtofl/Gasho.Mobile#51）。アカウントをまとめて扱う欄（`MachineAccounts.antigravity`、`AgentAccount.api`、`MachineInfo` と `capabilities` の `canManageAntigravityAccounts`・`canPickAntigravityAccount`・`canAddApiAccount`、`SessionCommand` の `account.api.add`、`CommandResult.account`）は、4rtofl/Gasho.Epic#777 で決めた形を、元に入る前に先に写した（`AgentAccount.api` は Gasho.Web の main の同じ文。4rtofl/Gasho.Mobile#50）。タブの固定の欄（`SessionInfo.pinned`、`MachineInfo.canPinSessions`、`session.pin`）は、4rtofl/Gasho.Web#260 の同じ文を、元に入る前に、この `index.ts` の前後に合わせて先に写した（4rtofl/Gasho.Epic#800、4rtofl/Gasho.Mobile#55）。Senju の型（`// ---- Senju:` の節、`SessionInfo.screenGrants`、`PermissionRequestInfo.screen` と `always`・`PermissionDecision` の説明、`DeviceKind` の `senju`、`DaemonToHub` の `screen.request`、`HubToDaemon` の `screen.result`・`senju`、`snapshot` と `HubToClient` の `senju`、`ClientToHub` の `senju.policy.set`、`SessionCommand` の `screen.grant`・`screen.revoke`）は、Gasho.Web の main（`c356dfa21599259f2305062e966f4f5452876109`）の同じ文を、この `index.ts` の前後に合わせて写した（`ScreenCommand`・`SenjuToHub`・`HubToSenju` は /ws/client を流れないので、Kotlin には写していない。4rtofl/Gasho.Epic#782、4rtofl/Gasho.Mobile#56）。セッションの差分の欄（`MachineInfo.sessionsSeq`、`HubToClient` の `machine.sessions`、`ClientToHub` の `machine.get`）は、Gasho.Web の main（`d103d5ac1365d697dc3412cfe077d7f38ef7a3b6`）の同じ文を、この `index.ts` の前後に合わせて写した（4rtofl/Gasho.Epic#933、4rtofl/Gasho.Mobile#75）。エージェントごとのモデルの型（`AgentModel` など）は写していない。元に入ったら、その commit の `index.ts` で差し替える
- `core/protocol` の `jvmTest`（`ReferenceProtocolTest`）が、この `index.ts` の `HubToClient`・`ClientToHub` からたどれる型と、Kotlin の型を比べる。

## 元の protocol が変わったとき

```bash
SHA=<Gasho.Web の commit>
gh api "repos/4rtofl/Gasho.Web/contents/packages/protocol/src/index.ts?ref=$SHA" --jq .content | base64 -d > core/protocol/reference/index.ts
./gradlew :core:protocol:jvmTest
```

失敗に、Kotlin に足りない型・`type` の値・文字列の値・フィールドが並ぶ。Kotlin の型を直し、この README の commit を書き換える。
