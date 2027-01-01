# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""skip_heavy.py（PR の CI で重い手順を省くかの判定）と、その結果を使う .github/workflows/ci.yml の試験。

    python3 -m unittest discover -s tools/ci -p '*_test.py'

ci.yml は、字面ではなく、場面（省く PR・判定が落ちた PR・main への push など）ごとに、どの job のどの手順が流れるかで
確かめる。YAML を読む部品は Python に付いていないので、ci.yml で使っている形だけを読む（`Workflow`）。
"""

import io
import os
import re
import subprocess
import tempfile
import textwrap
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

import skip_heavy

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = "tools/ci/skip_heavy.py"

LISTED = [
    "README.md",
    "README.en.md",
    "AGENTS.md",
    "CLAUDE.md",
    "CONTRIBUTING.md",
    "REUSE.toml",
    "docs/decisions.md",
    "docs/images/flow.png",
    "assets/readme/logo.svg",
    "LICENSES/MIT.txt",
    ".github/ISSUE_TEMPLATE/config.yml",
    ".github/chusai.json",
    ".github/workflows/chusai.yml",
    ".github/workflows/sub-pr-auto-merge.yml",
]

NOT_LISTED = [
    # 製品のコードと、ビルドの設定。
    "feature/home/src/commonMain/kotlin/gasho/feature/home/HomeScreen.kt",
    "app/ios/Gasho/GashoApp.swift",
    "app/shared/screenshots/session_busy.png",
    "core/protocol/reference/index.ts",
    "core/designsystem/src/commonMain/composeResources/files/licenses/lucide_isc.txt",
    "build.gradle.kts",
    "gradle/libs.versions.toml",
    "gradle.properties",
    "gradlew",
    ".gitignore",
    # CI の workflow とスクリプト。
    ".github/workflows/ci.yml",
    ".github/workflows/build.yml",
    ".github/workflows/new.yml",
    "tools/ci/skip_heavy.py",
    "tools/ci/ios_app_build.py",
    "tools/web-shots/README.md",
    # 一覧のものと似た名前。
    "feature/home/README.md",
    "feature/home/docs/a.md",
    "docs",
    "docs.gradle.kts",
    "README.md.kt",
    "readme.MD",
    "assets/logo.svg",
    "app/REUSE.toml",
]


class JudgeTest(unittest.TestCase):
    def test_一覧のファイルだけなら省く(self) -> None:
        for path in LISTED:
            with self.subTest(path=path):
                self.assertTrue(skip_heavy.judge([path])[0])
        self.assertTrue(skip_heavy.judge(LISTED)[0])

    def test_一覧に無いファイルが_1_つでもあればすべて流す(self) -> None:
        for path in NOT_LISTED:
            with self.subTest(path=path):
                skip, reason = skip_heavy.judge([*LISTED, path])
                self.assertFalse(skip)
                self.assertIn(path, reason)
                self.assertFalse(skip_heavy.judge([path])[0])

    def test_変えたファイルが無いときはすべて流す(self) -> None:
        self.assertFalse(skip_heavy.judge([])[0])


def read_value(text: str) -> str:
    """`if`・`runs-on`・`name` の値。引用符と、全体を包む `${{ }}` を外す。"""
    text = text.strip()
    if text.startswith("${{") and text.endswith("}}") and text.count("${{") == 1:
        return text[3:-2].strip()
    return text.strip("'\"")


class Workflow:
    """ci.yml の job（`name`・`needs`・`if`・`runs-on` など）と手順。"""

    def __init__(self, text: str) -> None:
        self.jobs: dict[str, dict[str, str]] = {}
        self.steps: dict[str, list[dict[str, str]]] = {}
        for job, body in self.blocks(text[text.index("\njobs:\n") + len("\njobs:\n") :], 2):
            keys = dict(self.blocks(body, 4))
            self.jobs[job] = {k: read_value(v) for k, v in keys.items() if k != "steps"}
            self.steps[job] = []
            for item in re.split(r"(?m)^      - ", keys["steps"])[1:]:
                step = {k: read_value(v) if k != "run" else v for k, v in self.blocks("        " + item, 8)}
                self.steps[job].append(step)

    @staticmethod
    def blocks(text: str, indent: int) -> list[tuple[str, str]]:
        """indent の深さにある `キー:` と、その中身（同じ行の値か、深い行）。その深さより浅いコメントは捨てる。"""
        found: list[tuple[str, str]] = []
        for line in text.splitlines():
            m = re.match(rf" {{{indent}}}([\w-]+):(?: (.*)|$)", line)
            if m:
                found.append((m[1], m[2] or ""))
            elif found and (not line.strip() or line.startswith(" " * (indent + 1))):
                found[-1] = (found[-1][0], f"{found[-1][1]}\n{line}")
        return found


def label(step: dict[str, str]) -> str:
    return step.get("name") or step["uses"].split("@")[0]


class Scene:
    """ci.yml の 1 回の run。どの job のどの手順が流れるかを、`if` の式から求める。"""

    def __init__(self, workflow: Workflow, event: str, *, judge: str, skip: str = "", record: bool = False, base: str = "") -> None:
        self.workflow = workflow
        self.judge = judge  # 判定の job の結果（success・failure・skipped）
        self.values = {
            "github.event_name": event,
            "github.base_ref": base,  # PR の run だけにある
            "inputs.record-screenshots": record,
            "needs.changes.outputs.skip": skip,
        }

    def evaluate(self, expression: str, *, success: bool) -> object:
        """GitHub の式。状態を見る関数が無い `if` には、`success()` が付く。"""
        source = re.sub(r"!(?!=)", " not ", expression).replace("&&", " and ").replace("||", " or ")
        source = re.sub(r"\b[a-z_]+(?:\.[\w-]+)+", lambda m: f"value({m[0]!r})", source)
        names = {
            "value": lambda name: self.values.get(name, ""),
            "cancelled": lambda: False,
            "failure": lambda: not success,
            "success": lambda: success,
            "always": lambda: True,
        }
        return eval(source.strip(), {"__builtins__": {}}, names)  # noqa: S307（このリポジトリの ci.yml だけを読む）

    def condition(self, expression: str | None, *, success: bool) -> bool:
        if not expression:
            return success
        if not re.search(r"\b(cancelled|failure|success|always)\(\)", expression):
            return success and bool(self.evaluate(expression, success=success))
        return bool(self.evaluate(expression, success=success))

    def runs(self, job: str) -> bool:
        keys = self.workflow.jobs[job]
        return self.condition(keys.get("if"), success="needs" not in keys or self.judge == "success")

    def runner(self, job: str) -> object:
        text = self.workflow.jobs[job]["runs-on"]
        return self.evaluate(text, success=True) if "needs." in text else text

    def steps(self, job: str) -> list[str]:
        done = []
        for step in self.workflow.steps[job]:
            if self.condition(step.get("if"), success=True):
                done.append(label(step))
                if step.get("id") == "app":
                    self.values["steps.app.outputs.build"] = "true"
        return done if self.runs(job) else []

    def left_out(self, job: str) -> set[str]:
        return {label(s) for s in self.workflow.steps[job]} - set(self.steps(job))


REQUIRED = {"desktop": "デスクトップのテスト", "android": "Android のテストとビルド", "ios": "iOS のテストとビルド"}
RUNNERS = {"desktop": "ubuntu-latest", "android": "ubuntu-latest", "ios": "macos-26"}

# 省いたときも流す手順。足した手順は、ここに書くか、`if` に判定の結果を付ける。
LIGHT = {
    "desktop": [
        "actions/checkout",
        "機能の画面が色を直に作っていないかを見る",
        "CI のスクリプトの試験を流す",
        "全てのファイルに著作権とライセンスの表示があるかを見る",
    ],
    "android": [],
    "ios": [],
}

# すべて流す PR でも流れない手順（落ちたとき・画像を描き直すとき・main への push のときだけのもの）。
ONLY_SOMETIMES = {
    "desktop": {"画面のテストの正しい画像を描く", "描いた画像を上げる", "テストの結果を上げる"},
    "android": {"Robolectric が取る Android の部品をキャッシュに残す", "テストの結果を上げる"},
    "ios": {"Kotlin/Native の道具をキャッシュに残す", "テストの結果を上げる"},
}


class WorkflowTest(unittest.TestCase):
    def setUp(self) -> None:
        self.text = (ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8")
        self.workflow = Workflow(self.text)

    def assert_full(self, scene: Scene, push: bool = False) -> None:
        for job in REQUIRED:
            with self.subTest(job=job):
                self.assertTrue(scene.runs(job))
                self.assertEqual(scene.runner(job), RUNNERS[job])
                sometimes = {s for s in ONLY_SOMETIMES[job] if not (push and "キャッシュに残す" in s)}
                self.assertEqual(scene.left_out(job), sometimes)

    def test_すべて流すと決まった_PR_ではすべて流れる(self) -> None:
        self.assert_full(Scene(self.workflow, "pull_request", judge="success", skip="false"))

    def test_判定の_job_や手順が落ちてもすべて流れる(self) -> None:
        # 飛ばされた必須のチェックは成功と数えられるので、job ごと飛ばされないことも見る。
        self.assert_full(Scene(self.workflow, "pull_request", judge="failure"))
        self.assert_full(Scene(self.workflow, "pull_request", judge="success"))

    def test_base_が_main_の_PR_でだけ判定する(self) -> None:
        # 積んだ PR は、下の PR との差だけで「省く」になる。あとで base が main に変わっても CI は流れ直さず、下の PR の
        # コードを含むのに、省いた成功のチェックが残るので、判定せずにすべて流す。
        condition = self.workflow.jobs["changes"]["if"]
        scene = Scene(self.workflow, "pull_request", judge="success", skip="true", base="main")
        self.assertTrue(scene.condition(condition, success=True))
        for base in ["feat/1-below", "main-2", "epic/main"]:
            with self.subTest(base=base):
                scene = Scene(self.workflow, "pull_request", judge="skipped", base=base)
                self.assertFalse(scene.condition(condition, success=True))
                self.assert_full(scene)

    def test_main_への_push_と手で流したときはすべて流れる(self) -> None:
        for event in ["push", "workflow_dispatch"]:
            with self.subTest(event=event):
                scene = Scene(self.workflow, event, judge="skipped")
                self.assertFalse(scene.condition(self.workflow.jobs["changes"]["if"], success=True))
                self.assert_full(scene, push=event == "push")
        self.assertTrue(Scene(self.workflow, "push", judge="skipped").runs("cache-cleanup"))

    def test_画像を描き直す_run_はデスクトップの_job_だけを流す(self) -> None:
        scene = Scene(self.workflow, "workflow_dispatch", judge="skipped", record=True)
        self.assertEqual([job for job in REQUIRED if scene.runs(job)], ["desktop"])
        self.assertEqual(scene.left_out("desktop"), {"テストと画面のテスト（正しい画像と比べる）", "テストの結果を上げる"})

    def test_省いたときも必須のチェックが同じ名前で付く(self) -> None:
        scene = Scene(self.workflow, "pull_request", judge="success", skip="true")
        for job, name in REQUIRED.items():
            with self.subTest(job=job):
                # 名前に式があると、job が飛ばされたときに展開されない。
                self.assertEqual(self.workflow.jobs[job]["name"], name)
                self.assertTrue(scene.runs(job))
        self.assertNotRegex(self.text, r"(?m)^\s*paths(-ignore)?:")

    def test_省いたときは_macOS_のランナーを使わない(self) -> None:
        scene = Scene(self.workflow, "pull_request", judge="success", skip="true")
        for job in ["changes", *REQUIRED]:
            with self.subTest(job=job):
                self.assertEqual(scene.runner(job), "ubuntu-latest")

    def test_省いたときは軽い確かめだけが流れる(self) -> None:
        scene = Scene(self.workflow, "pull_request", judge="success", skip="true")
        for job, steps in LIGHT.items():
            with self.subTest(job=job):
                self.assertEqual(scene.steps(job), steps)
        commands = "\n".join(s["run"] for s in self.workflow.steps["desktop"] if label(s) in LIGHT["desktop"] and "run" in s)
        self.assertIn("reuse==6.3.0 lint", commands)
        self.assertIn("unittest discover -s tools/ci", commands)
        self.assertNotIn("gradlew", commands)


class MergeTest(unittest.TestCase):
    """ci.yml の判定の手順を、試しのリポジトリの PR のマージのコミットで流す。"""

    def setUp(self) -> None:
        workflow = Workflow((ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8"))
        step = next(s for s in workflow.steps["changes"] if s.get("id") == "judge")
        self.run_text = textwrap.dedent(step["run"].split("\n", 1)[1])
        checkout = next(s for s in workflow.steps["changes"] if s.get("uses", "").startswith("actions/checkout@"))
        self.assertIn("fetch-depth: 2", checkout["with"])

        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.repo = Path(temp.name, "repo")
        self.temp = Path(temp.name, "temp")
        self.repo.mkdir()
        self.temp.mkdir()
        self.git("init", "-q", "-b", "main")
        self.write("docs/a.md", "a\n")
        self.write("docs/b.md", "b\n")
        self.write("app/Main.kt", "fun main() {}\n")
        self.write(SCRIPT, (ROOT / SCRIPT).read_text(encoding="utf-8"))
        self.commit("main")

    def git(self, *args: str) -> str:
        config = ["-c", "user.name=t", "-c", "user.email=t@example.com", "-c", "commit.gpgsign=false"]
        return subprocess.run(["git", *config, *args], cwd=self.repo, check=True, capture_output=True, text=True).stdout.strip()

    def write(self, path: str, text: str) -> None:
        file = self.repo / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text, encoding="utf-8")

    def commit(self, message: str) -> str:
        self.git("add", "-A")
        self.git("commit", "-q", "--allow-empty", "-m", message)
        return self.git("rev-parse", "HEAD")

    def merge(self) -> str:
        """main を 1 つ進めてから、ブランチ pr を入れたマージのコミットを作り、pr の head を返す。"""
        head = self.commit("pr")
        self.git("switch", "-q", "main")
        self.write("core/Other.kt", "val other = 1\n")
        self.commit("main が進む")
        self.git("merge", "-q", "--no-ff", "-m", "merge", "pr")
        return head

    def judge(self, head: str) -> tuple[int, str]:
        output = self.temp / "output"
        output.write_text("")
        env = {
            **os.environ,
            "HEAD_SHA": head,
            "RUNNER_TEMP": str(self.temp),
            "GITHUB_OUTPUT": str(output),
            "GITHUB_STEP_SUMMARY": str(self.temp / "summary"),
        }
        done = subprocess.run(["bash", "-e", "-c", self.run_text], cwd=self.repo, env=env, capture_output=True, text=True)
        return done.returncode, output.read_text()

    def start(self) -> None:
        self.git("switch", "-q", "-c", "pr")

    def test_一覧のファイルだけを変えた_PR_では省く(self) -> None:
        self.start()
        self.write("docs/a.md", "変えた\n")
        self.write("docs/日本語 の 名前.md", "足した\n")
        (self.repo / "docs/b.md").unlink()
        self.assertEqual(self.judge(self.merge()), (0, "skip=true\n"))
        self.assertIn("docs/日本語 の 名前.md", (self.temp / "summary").read_text(encoding="utf-8"))

    def test_一覧に無いファイルを変えた_PR_ではすべて流す(self) -> None:
        self.start()
        self.write("docs/a.md", "変えた\n")
        self.write("app/Main.kt", "fun main() = Unit\n")
        self.assertEqual(self.judge(self.merge()), (0, "skip=false\n"))

    def test_一覧に無いファイルを消した_PR_ではすべて流す(self) -> None:
        self.start()
        (self.repo / "app/Main.kt").unlink()
        self.assertEqual(self.judge(self.merge()), (0, "skip=false\n"))

    def test_一覧の中へ名前を変えた_PR_ではすべて流す(self) -> None:
        self.start()
        self.git("config", "diff.renames", "copies")
        self.git("mv", "app/Main.kt", "docs/Main.md")
        self.assertEqual(self.judge(self.merge()), (0, "skip=false\n"))

    def test_何も変えない_PR_ではすべて流す(self) -> None:
        self.start()
        self.assertEqual(self.judge(self.merge()), (0, "skip=false\n"))

    def test_マージのコミットでなければすべて流す(self) -> None:
        self.start()
        self.write("docs/a.md", "変えた\n")
        head = self.commit("pr")
        self.assertEqual(self.judge(head), (0, "skip=false\n"))

    def test_PR_の_head_のマージでなければすべて流す(self) -> None:
        self.start()
        self.write("docs/a.md", "変えた\n")
        self.merge()
        self.assertEqual(self.judge("0" * 40), (0, "skip=false\n"))
        self.assertEqual(self.judge(""), (0, "skip=false\n"))

    def test_判定を書き換えた_PR_は書き換える前の判定で決める(self) -> None:
        self.start()
        self.write(SCRIPT, 'print("true")\n')
        self.assertEqual(self.judge(self.merge()), (0, "skip=false\n"))

    def test_main_に判定が無ければすべて流す(self) -> None:
        self.git("rm", "-q", SCRIPT)
        self.commit("判定を消す")
        self.start()
        self.write("docs/a.md", "変えた\n")
        self.assertEqual(self.judge(self.merge()), (0, ""))

    def test_判定が落ちたら結果を書かない(self) -> None:
        self.write(SCRIPT, 'print("true")\nraise SystemExit(1)\n')
        self.commit("落ちる判定")
        self.start()
        self.write("docs/a.md", "変えた\n")
        code, output = self.judge(self.merge())
        self.assertNotEqual(code, 0)
        self.assertEqual(output, "")

    def test_差を読めなければすべて流す(self) -> None:
        out = io.StringIO()
        before = os.getcwd()
        self.addCleanup(os.chdir, before)
        os.chdir(self.temp)  # git のリポジトリではない所
        with redirect_stdout(out), redirect_stderr(io.StringIO()):
            skip_heavy.main(["0" * 40])
        self.assertEqual(out.getvalue(), "false\n")


if __name__ == "__main__":
    unittest.main()
