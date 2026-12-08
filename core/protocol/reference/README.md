# 写した元の protocol

`index.ts` は、4rtofl/Gasho.Web の `packages/protocol/src/index.ts` を変えずに写したもの。`core/protocol` の Kotlin の型は、これから手で写した（`docs/decisions.md` の「protocol の型」）。

- 元の commit: `d9ceaa3d61c7cda8ba41181ff7a0b2655cecf60b`（Gasho.Web の main、2026-12-03）。`transcript.watch` だけは、4rtofl/Gasho.Web#40 で足した同じ文を先に写した（4rtofl/Gasho.Epic#43）
- `core/protocol` の `jvmTest`（`ReferenceProtocolTest`）が、この `index.ts` の `HubToClient`・`ClientToHub` からたどれる型と、Kotlin の型を比べる。

## 元の protocol が変わったとき

```bash
SHA=<Gasho.Web の commit>
gh api "repos/4rtofl/Gasho.Web/contents/packages/protocol/src/index.ts?ref=$SHA" --jq .content | base64 -d > core/protocol/reference/index.ts
./gradlew :core:protocol:jvmTest
```

失敗に、Kotlin に足りない型・`type` の値・文字列の値・フィールドが並ぶ。Kotlin の型を直し、この README の commit を書き換える。
