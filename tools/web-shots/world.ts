// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

// The sample world the reference screenshots of Gasho.Mobile show: two working servers, sessions in every state,
// conversations with every kind of block, notifications, memory, token use and plan usage.
import type { DaemonToHub, GitGraph, SessionInfo, TranscriptBlock, TranscriptEntry } from "@gasho/protocol";
import { type FakeDaemon, fakeSession, type GashoHub } from "../harness/index.ts";

const H = 3600_000;
const NOW = Date.now();

export const REPO = "/Users/me/work/gasho-app";
export const IDS = {
  busy: "11111111-1111-4111-8111-111111111111",
  waiting: "22222222-2222-4222-8222-222222222222",
  idle: "33333333-3333-4333-8333-333333333333",
  hibernated: "44444444-4444-4444-8444-444444444444",
  question: "55555555-5555-4555-8555-555555555555",
  plan: "66666666-6666-4666-8666-666666666666",
  outside: "77777777-7777-4777-8777-777777777777",
  long: "88888888-8888-4888-8888-888888888888",
  empty: "99999999-9999-4999-8999-999999999999",
  offline: "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
};

let n = 0;
export function entry(role: TranscriptEntry["role"], blocks: TranscriptBlock[], more: Partial<TranscriptEntry> = {}): TranscriptEntry {
  return { uuid: `shot-${++n}`, ts: new Date(NOW - 30 * 60_000 + n * 20_000).toISOString(), role, blocks, ...more };
}
const text = (role: TranscriptEntry["role"], t: string) => entry(role, [{ type: "text", text: t }]);
function tool(name: string, input: Record<string, unknown>, result: string, o: { isError?: boolean; summary?: string } = {}): TranscriptEntry[] {
  const id = `toolu_shot_${++n}`;
  return [
    entry("assistant", [{ type: "tool_use", id, name, input: JSON.stringify(input, null, 2), ...(o.summary ? { summary: o.summary } : {}) }]),
    entry("user", [{ type: "tool_result", toolUseId: id, content: result, isError: o.isError ?? false }]),
  ];
}

/** The conversation of the busy session: Markdown, tool calls, an error, a compaction, an interruption. */
export function richTranscript(): TranscriptEntry[] {
  return [
    text("user", "ログイン画面のエラー表示を直してください。パスワードが違うときに、何も出ずに止まります。"),
    text("assistant", "ログイン画面のコードを読んで、エラーの扱いを確かめます。"),
    ...tool("Read", { file_path: "/Users/me/work/gasho-app/src/login.tsx" }, "     1\timport { useState } from \"react\";\n     2\texport function Login() {\n     3\t  const [error, setError] = useState<string>();", { summary: "src/login.tsx" }),
    ...tool("Bash", { command: "npm test -- login", description: "ログインのテストを流す" }, "FAIL src/login.test.tsx\n  ✕ shows the error when the password is wrong (34 ms)\n\nTests: 1 failed, 12 passed", { isError: true, summary: "npm test -- login" }),
    text(
      "assistant",
      [
        "原因が分かりました。`signIn()` が失敗したときに、`setError` を呼んでいません。",
        "",
        "## 直すところ",
        "",
        "1. `catch` で `setError(e.message)` を呼ぶ",
        "2. エラーの文を、入力欄の下に**赤い字**で出す",
        "3. テストを足す",
        "",
        "```tsx",
        "try {",
        "  await signIn(email, password);",
        "} catch (e) {",
        "  setError(e instanceof Error ? e.message : String(e));",
        "}",
        "```",
        "",
        "| 場合 | 今 | 直したあと |",
        "|---|---|---|",
        "| パスワードが違う | 何も出ない | 「パスワードが違います」 |",
        "| 通信が切れた | 止まる | 「つながりません」 |",
        "",
        "> 補足: ほかの画面（設定の画面）にも同じ書き方があります。",
      ].join("\n"),
    ),
    ...tool("Edit", { file_path: "/Users/me/work/gasho-app/src/login.tsx", old_string: "} catch {}", new_string: "} catch (e) { setError(String(e)); }" }, "The file /Users/me/work/gasho-app/src/login.tsx has been updated.", { summary: "src/login.tsx" }),
    entry("system", [{ type: "text", text: "Conversation compacted" }], { compaction: "mark" }),
    entry("user", [{ type: "text", text: "This session is being continued from a previous conversation. Summary: ログイン画面のエラー表示を直している。" }], { compaction: "summary" }),
    text("user", "テストも流してください"),
    entry("user", [{ type: "text", text: "[Request interrupted by user]" }], { interrupted: true }),
    text("user", "やっぱり、先に設定の画面も同じように直してから流してください。"),
    ...tool("Grep", { pattern: "catch \\{\\}", path: "src" }, "src/settings.tsx:88:    } catch {}\nsrc/profile.tsx:41:    } catch {}", { summary: "catch {}" }),
    text("assistant", "設定の画面とプロフィールの画面にも同じ書き方がありました。2 か所を直してから、テストを流します。"),
  ];
}

const longLine = "とても長い名前のセッションでスマホの幅に入りきらないときにどう省略されるかを確かめるための名前";

export function sessionsOfMac(): SessionInfo[] {
  const wt = (branch: string, dir: string) => ({ path: `${REPO}${dir}`, repo: REPO, branch });
  return [
    fakeSession({
      sessionId: IDS.busy,
      cwd: `${REPO}-issue-42`,
      name: "#42 ログイン画面のエラー表示",
      status: "busy",
      worktree: { path: `${REPO}-issue-42`, repo: REPO, branch: "feat/42-login-error" },
      gitBranch: "feat/42-login-error",
      github: { owner: "4rtofl", name: "gasho-app", url: "https://github.com/4rtofl/gasho-app" },
      model: "Opus 5.5",
      effort: "high",
      tokens: { input: 18_200, output: 42_100, cacheWrite: 120_000, cacheRead: 2_400_000 },
      context: { used: 76_000, size: 200_000, percent: 38, at: NOW - 60_000 },
      limits: { fiveHour: { percent: 42, resetsAt: NOW + 2 * H }, sevenDay: { percent: 63, resetsAt: NOW + 3 * 24 * H }, at: NOW - 60_000 },
      background: [{ id: "bg1", kind: "shell", title: "開発サーバー", command: "npm run dev", startedAt: NOW - 25 * 60_000 }],
      lastActivityAt: NOW - 20_000,
      startedAt: NOW - 2 * H,
    }),
    fakeSession({
      sessionId: IDS.waiting,
      cwd: REPO,
      name: "README を英語でも書く",
      status: "waiting",
      waitingFor: "permission",
      worktree: wt("main", ""),
      gitBranch: "main",
      model: "Sonnet 5.5",
      permissionRequests: [
        {
          id: "perm-1",
          toolName: "Bash",
          input: JSON.stringify({ command: "git push origin main", description: "main に push する" }, null, 2),
          summary: "git push origin main",
          at: NOW - 3 * 60_000,
          always: "Bash(git push:*)",
        },
      ],
      lastActivityAt: NOW - 3 * 60_000,
      startedAt: NOW - 5 * H,
    }),
    fakeSession({
      sessionId: IDS.question,
      cwd: `${REPO}-issue-51`,
      name: "#51 通知の設定",
      status: "waiting",
      worktree: { path: `${REPO}-issue-51`, repo: REPO, branch: "feat/51-notify" },
      gitBranch: "feat/51-notify",
      permissionRequests: [
        {
          id: "perm-q",
          toolName: "AskUserQuestion",
          input: "{}",
          summary: "通知の出し方",
          at: NOW - 8 * 60_000,
          questions: [
            {
              question: "通知は、どのときに出しますか？",
              header: "通知",
              options: [
                { label: "応答が終わったとき（推奨）", description: "Claude の応答が終わるたびに出す" },
                { label: "確認が要るときだけ", description: "権限の確認と質問のときだけ出す" },
                { label: "出さない", description: "画面を開いたときに見る" },
              ],
            },
          ],
        },
      ],
      lastActivityAt: NOW - 8 * 60_000,
      startedAt: NOW - 3 * H,
    }),
    fakeSession({
      sessionId: IDS.plan,
      cwd: `${REPO}-issue-60`,
      name: "#60 設定の画面を分ける",
      status: "waiting",
      worktree: { path: `${REPO}-issue-60`, repo: REPO, branch: "feat/60-settings" },
      gitBranch: "feat/60-settings",
      permissionRequests: [
        {
          id: "perm-plan",
          toolName: "ExitPlanMode",
          input: "{}",
          summary: "設定の画面を 3 つに分ける",
          at: NOW - 12 * 60_000,
          plan: "## 計画\n\n1. `settings.tsx` を、表示・通知・アカウントの 3 つに分ける\n2. それぞれのテストを足す\n3. 古い画面へのリンクを新しい画面へ移す\n\n変更するファイル: `src/settings.tsx`、`src/routes.ts`",
        },
      ],
      lastActivityAt: NOW - 12 * 60_000,
      startedAt: NOW - 4 * H,
    }),
    fakeSession({
      sessionId: IDS.idle,
      cwd: `${REPO}-issue-38`,
      name: "#38 一覧の並べ順",
      status: "idle",
      worktree: { path: `${REPO}-issue-38`, repo: REPO, branch: "fix/38-sort-order" },
      gitBranch: "fix/38-sort-order",
      pendingInputs: 1,
      lastActivityAt: NOW - 45 * 60_000,
      startedAt: NOW - 6 * H,
    }),
    fakeSession({
      sessionId: IDS.hibernated,
      cwd: `${REPO}-spike`,
      name: "API の設計の相談",
      status: "idle",
      hibernation: "hibernated",
      worktree: { path: `${REPO}-spike`, repo: REPO, branch: "spike/api" },
      gitBranch: "spike/api",
      lastActivityAt: NOW - 26 * H,
      startedAt: NOW - 30 * H,
    }),
    fakeSession({
      sessionId: IDS.long,
      cwd: `${REPO}-issue-77`,
      name: longLine,
      status: "idle",
      worktree: { path: `${REPO}-issue-77`, repo: REPO, branch: "feat/77-a-very-long-branch-name-that-does-not-fit-on-a-phone" },
      gitBranch: "feat/77-a-very-long-branch-name-that-does-not-fit-on-a-phone",
      lastActivityAt: NOW - 3 * H,
    }),
    fakeSession({
      sessionId: IDS.empty,
      cwd: "/Users/me/notes",
      name: "notes-gasho",
      status: "idle",
      lastActivityAt: NOW - 4 * H,
    }),
    fakeSession({ sessionId: IDS.outside, cwd: "/Users/me/work/other", name: "terminal で起動した会話", status: "busy", managed: false, lastActivityAt: NOW - 5 * 60_000 }),
  ];
}

export function transcriptsOfMac(): Record<string, TranscriptEntry[]> {
  return {
    [IDS.busy]: richTranscript(),
    [IDS.waiting]: [
      text("user", "README を英語でも書いて、main に push してください。"),
      ...tool("Write", { file_path: "/Users/me/work/gasho-app/README.en.md", content: "# Gasho App\n..." }, "File created successfully at: /Users/me/work/gasho-app/README.en.md", { summary: "README.en.md" }),
      text("assistant", "英語の README を書きました。main に push します。"),
    ],
    [IDS.question]: [text("user", "通知を出せるようにしてください。"), text("assistant", "通知を出すときを決めるため、質問します。")],
    [IDS.plan]: [text("user", "設定の画面が長いので分けたいです。計画を立ててください。"), text("assistant", "計画を立てました。承認をお願いします。")],
    [IDS.idle]: [text("user", "一覧を新しい順に並べてください。"), text("assistant", "新しい順に並べるように直しました。テストも通っています。")],
    [IDS.hibernated]: [text("user", "API の形を相談したいです。"), text("assistant", "REST と WebSocket のどちらにするか、使い方から決めましょう。")],
    [IDS.long]: Array.from({ length: 6 }, (_, i) =>
      text(i % 2 === 0 ? "user" : "assistant", `${i + 1} 番目の発言です。${"長い文が続くときの折り返しを確かめます。".repeat(6)}`),
    ),
    [IDS.empty]: [],
  };
}

export function tokenDays(): [string, number][] {
  const out: [string, number][] = [];
  for (let i = 120; i >= 0; i--) {
    const d = new Date(NOW - i * 24 * H + 9 * H);
    const day = d.toISOString().slice(0, 10);
    const v = Math.round((Math.sin(i / 5) + 1.2) * 400_000 * ((i * 7919) % 5 === 0 ? 0 : 1));
    if (v > 0) out.push([day, v]);
  }
  return out;
}

export function graph(): GitGraph {
  const c = (h: string, parents: string[], subject: string, at: number, refs: { name: string; kind: "local" | "remote" | "tag" }[] = []) => ({
    hash: h.padEnd(40, "0"),
    parents: parents.map((p) => p.padEnd(40, "0")),
    subject,
    author: "me",
    at,
    refs,
  });
  return {
    root: `${REPO}-issue-42`,
    head: "feat/42-login-error",
    headHash: "a1".padEnd(40, "0"),
    branches: [
      { name: "feat/42-login-error", remote: false, hash: "a1".padEnd(40, "0"), upstream: "origin/feat/42-login-error", ahead: 2, behind: 0 },
      { name: "main", remote: false, hash: "b1".padEnd(40, "0"), upstream: "origin/main", ahead: 0, behind: 1 },
      { name: "origin/main", remote: true, hash: "b2".padEnd(40, "0") },
    ],
    commits: [
      c("a1", ["a2"], "ログイン画面のエラーを出す", NOW - 10 * 60_000, [{ name: "feat/42-login-error", kind: "local" }]),
      c("a2", ["b1"], "ログインのテストを足す", NOW - 40 * 60_000),
      c("b2", ["b1"], "README を直す", NOW - 2 * H, [{ name: "origin/main", kind: "remote" }]),
      c("b1", ["b0"], "一覧を新しい順に並べる", NOW - 5 * H, [{ name: "main", kind: "local" }, { name: "v0.3.0", kind: "tag" }]),
      c("b0", [], "最初の commit", NOW - 48 * H),
    ],
    truncated: false,
    changes: { staged: 1, unstaged: 2, untracked: 1 },
    github: { owner: "4rtofl", name: "gasho-app", url: "https://github.com/4rtofl/gasho-app" },
  };
}

/** Connects the working server "mac-studio" with the sample sessions, memory, token use, plan usage and notifications. */
export async function macStudio(hub: GashoHub, o: { sessions?: SessionInfo[]; transcripts?: Record<string, TranscriptEntry[]> } = {}): Promise<FakeDaemon> {
  const d = await hub.fakeDaemon({
    name: "mac-studio",
    sessions: o.sessions ?? sessionsOfMac(),
    transcripts: o.transcripts ?? transcriptsOfMac(),
    repos: [
      {
        path: REPO,
        github: { owner: "4rtofl", name: "gasho-app", url: "https://github.com/4rtofl/gasho-app" },
        worktrees: [
          { path: REPO, branch: "main" },
          { path: `${REPO}-issue-42`, branch: "feat/42-login-error" },
          { path: `${REPO}-issue-51`, branch: "feat/51-notify" },
          { path: `${REPO}-issue-60`, branch: "feat/60-settings" },
          { path: `${REPO}-issue-38`, branch: "fix/38-sort-order" },
          { path: `${REPO}-spike`, branch: "spike/api" },
          { path: `${REPO}-issue-77`, branch: "feat/77-a-very-long-branch-name-that-does-not-fit-on-a-phone" },
          { path: `${REPO}-issue-80`, branch: "feat/80-no-session-yet" },
        ],
      },
    ],
    capabilities: {
      folders: [REPO, "/Users/me/notes", "/Users/me/work"],
      folderRepos: [{ path: REPO, worktreeCount: 8 }],
      canReadUsage: true,
      models: [
        { id: "default", name: "Opus 5.5" },
        { id: "opus", name: "Opus 5.5" },
        { id: "fable", name: "Fable 5.2" },
        { id: "sonnet", name: "Sonnet 5.5" },
        { id: "haiku", name: "Haiku 5.5" },
      ],
      claudeSubscriptionType: "max",
      agents: { claude: { status: "available", version: "3.4.1", canLaunch: true }, codex: { status: "available", version: "0.9.0", canLaunch: true } },
      update: { canUpdate: true, installed: [] },
    },
  });
  d.handle("usage.get", () => ({
    type: "usage",
    usage: {
      at: Date.now(),
      available: true,
      fiveHour: { percent: 42, resetsAt: NOW + 2 * H },
      sevenDay: { percent: 63, resetsAt: NOW + 3 * 24 * H },
      sevenDaySonnet: { percent: 12, resetsAt: NOW + 3 * 24 * H },
      models: [{ name: "Fable", percent: 30, resetsAt: NOW + 3 * 24 * H }],
    },
  }));
  d.handle("git.graph.get", (msg) => ({ type: "git.graph", requestId: msg.requestId, sessionId: msg.sessionId, graph: graph() }));
  d.handle("dir.get", (msg) => {
    const entries =
      msg.path === ""
        ? [
            { name: "src", kind: "dir" as const },
            { name: "test", kind: "dir" as const },
            { name: "README.md", kind: "file" as const, size: 2_340, mtime: NOW - 2 * H },
            { name: "package.json", kind: "file" as const, size: 812, mtime: NOW - 26 * H },
            { name: "logo.png", kind: "file" as const, size: 18_000, mtime: NOW - 72 * H },
            { name: "node_modules", kind: "dir" as const, link: true, outside: true },
          ]
        : [
            { name: "login.tsx", kind: "file" as const, size: 4_100, mtime: NOW - 10 * 60_000 },
            { name: "settings.tsx", kind: "file" as const, size: 9_800, mtime: NOW - 3 * H },
          ];
    return { type: "dir", requestId: msg.requestId, sessionId: msg.sessionId, path: msg.path, dir: { path: msg.path, entries, truncated: false } };
  });
  d.handle("file.get", (msg) => {
    if (msg.path.endsWith(".png")) {
      const png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";
      return { type: "file", requestId: msg.requestId, sessionId: msg.sessionId, path: msg.path, file: { path: msg.path, size: 18_000, mtime: NOW, image: { mime: "image/png", data: png }, writable: true } };
    }
    const body =
      msg.path === "README.md"
        ? "# Gasho App\n\nログイン画面と設定の画面を持つ、試しのアプリです。\n\n## 使い方\n\n```bash\nnpm install\nnpm run dev\n```\n\n- ログイン\n- 設定\n"
        : 'import { useState } from "react";\n\nexport function Login() {\n  const [error, setError] = useState<string>();\n  return <form>{error && <p className="error">{error}</p>}</form>;\n}\n';
    return { type: "file", requestId: msg.requestId, sessionId: msg.sessionId, path: msg.path, file: { path: msg.path, size: body.length, mtime: NOW - H, hash: "h", text: body, writable: true } };
  });
  d.handle("session.history", (msg) => ({
    type: "command.result",
    requestId: msg.requestId,
    result: {
      ok: true,
      history: [
        { sessionId: "past-1", title: "ログインの API を決める", cwd: REPO, lastActivityAt: NOW - 2 * 24 * H },
        { sessionId: "past-2", title: "CI が落ちる原因を調べる", cwd: REPO, lastActivityAt: NOW - 5 * 24 * H },
      ],
    },
  }));
  d.handle("session.skills", (msg) => ({
    type: "command.result",
    requestId: msg.requestId,
    result: { ok: true, skills: [{ name: "review", description: "変更をレビューする" }, { name: "issue-start", description: "Issue に着手する" }, { name: "pr-draft", description: "PR の草案を作る" }] },
  }));
  const send = (m: DaemonToHub) => d.send(m);
  send({ type: "memory", memory: { total: 64 * 2 ** 30, used: 41 * 2 ** 30 } });
  send({ type: "token.days", days: tokenDays() });
  // Notifications: made by the Gasho server from hooks.
  send({ type: "hook", event: { sessionId: IDS.idle, event: "Stop", at: NOW - 45 * 60_000, summary: "新しい順に並べるように直しました。" } });
  send({ type: "hook", event: { sessionId: IDS.waiting, event: "Notification", notificationType: "permission_prompt", at: NOW - 3 * 60_000, summary: "git push origin main" } });
  send({ type: "hook", event: { sessionId: IDS.long, event: "StopFailure", at: NOW - 3 * H, summary: "API Error: 529 Overloaded" } });
  return d;
}

/** A second working server, registered and then offline. */
export async function offlineServer(hub: GashoHub): Promise<FakeDaemon> {
  const d = await hub.fakeDaemon({
    name: "ubuntu-gpu",
    version: "0.40.2",
    sessions: [
      fakeSession({
        sessionId: IDS.offline,
        cwd: "/home/me/ml",
        name: "学習のスクリプトを直す",
        status: "idle",
        worktree: { path: "/home/me/ml", repo: "/home/me/ml", branch: "main" },
        gitBranch: "main",
      }),
    ],
  });
  await d.disconnect();
  return d;
}
