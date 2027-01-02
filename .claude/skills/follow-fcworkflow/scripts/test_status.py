#!/usr/bin/env python3
"""Testes do status.py e do check_report.py. Rode: python3 .claude/skills/follow-fcworkflow/scripts/test_status.py"""
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import status as st

DEPS = {"F01": [], "F02": ["F01"], "F03": ["F02"], "F04": ["F03"], "F05": ["F03"]}
RUN = "2027-01-02T10-00-00Z"


def prd_text():
    users = {f: [c for c, d in DEPS.items() if f in d] for f in DEPS}
    out = ["# Catraca", "## 6. Functionalities"]
    for f, deps in DEPS.items():
        out += [f"### {f}. Nome", ""]
        if deps:
            out += ["**Consumes:**"] + [f"- {d}: dados" for d in deps] + [""]
        if users[f]:
            out += ["**Provides:**", f"- dados (used by {', '.join(users[f])})", ""]
        out += ["**Capabilities:** limites", ""]
    out += ["## 7. Out of Scope", "- App mobile", "", "## 8. Dependency Graph", "| # | Feature | Priority | Dependencies |", "|---|---|---|---|"]
    out += [f"| {f} | Nome | 1 | {', '.join(d) or 'None'} |" for f, d in DEPS.items()]
    out += ["", "### Foundation Features", "- **F01 Nome** — base", "", "### Execution Waves",
            "- **Wave 1**: F01", "- **Wave 2**: F02", "- **Wave 3**: F03", "- **Wave 4**: F04, F05", "", "## 9. Acceptance Criteria"]
    for i, f in enumerate(DEPS):
        rules = ", ".join(st.RULES[i * 3:i * 3 + 3])
        out += [f"### {f}. Nome", f"- [ ] **AC-{f}-01** ({rules}) — funciona"]
    out += ["### Cross-Feature Integration"] + [f"- [ ] **XF-{d}-{f}-01** — chega" for f, ds in DEPS.items() for d in ds]
    return "\n".join(out) + "\n"


def contract_text(fid):
    rows = [f"AC-{fid}-01"] + [f"XF-{d}-{fid}-01" for d in DEPS[fid]]
    return "\n".join(["# Contract", "## Coverage Manifest", "| PRD Acceptance Criterion | Covered by |", "|---|---|"]
                     + [f"| **{c}** — texto | API-X-01, UI-X-02 |" for c in rows]
                     + ["", "## HTTP API", "### X", "#### `API-X-01` — um", "- given: a", "#### `UI-X-02` — dois", "- given: b", ""])


def report_text(fid, sha, status="clean", verdict="PASS", evidence="HTTP 202"):
    rows = [f"AC-{fid}-01"] + [f"XF-{d}-{fid}-01" for d in DEPS[fid]]
    head = {"Run": RUN, "Date": "2027-01-02 07:00 -03:00", "Branch": "feat/x", "Commit": sha,
            "Tool": "Claude Code 2.1", "Model": "modelo-x", "Status": status}
    out = [f"# Eval Report — {fid}"] + [f"**{k}:** `{v}`" for k, v in head.items()]
    out += ["", "## Coverage Manifest", "| AC | Mark | Items |", "|---|---|---|"] + [f"| **{c}** — texto | ✓ verified | API-X-01 |" for c in rows]
    out += ["", "## Items", "### HTTP API"]
    for item, v in (("API-X-01", "PASS"), ("UI-X-02", verdict)):
        out += [f"#### `{item}` — título", f"**Verdict:** {v}", "", "**Evidence**", "", "<details>", "<summary>Show raw evidence</summary>", "",
                "```", evidence, "```", "", "</details>", ""]
    return "\n".join(out)


class Repo(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name).resolve()
        self.git("init", "-q", "-b", "main")
        self.write("docs/PRD.md", prd_text())
        for f in DEPS:
            for name in ("spec.md", "plan.md"):
                self.write(f"docs/{f}-nome/{name}", "x")
            self.write(f"docs/{f}-nome/contract.md", contract_text(f))
        self.commit("specs")
        self.sha = self.git("rev-parse", "HEAD")

    def git(self, *args):
        cmd = ["git", "-c", "user.name=t", "-c", "user.email=t@example.com", "-c", "commit.gpgsign=false", "-c", "core.hooksPath=/dev/null", *args]
        return subprocess.run(cmd, cwd=self.root, check=True, capture_output=True, text=True).stdout.strip()

    def write(self, rel, text):
        path = self.root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
        return path

    def commit(self, msg):
        self.git("add", "-A")
        self.git("commit", "-qm", msg)

    def edit(self, rel, old, new):
        path = self.root / rel
        text = path.read_text(encoding="utf-8")
        self.assertIn(old, text)
        path.write_text(text.replace(old, new), encoding="utf-8")

    def prd(self):
        return st.parse_prd((self.root / "docs/PRD.md").read_text(encoding="utf-8"))

    def add_reports(self, **kw):
        for f in DEPS:
            self.write(f"docs/{f}-nome/eval-report-{RUN}.md", report_text(f, self.sha, **kw))
        self.write("docs/prd_progress.json", json.dumps({"features": {
            f: {"status": "done", "report_path": f"docs/{f}-nome/eval-report-{RUN}.md"} for f in DEPS}}))
        self.commit("relatórios")


class Prd(Repo):
    def test_prd_completo_passa(self):
        self.assertEqual(st.check_prd(self.root, self.prd()), [])

    def assertRejeita(self, old, new, trecho):
        self.edit("docs/PRD.md", old, new)
        problems = st.check_prd(self.root, self.prd())
        self.assertTrue(any(trecho in p for p in problems), problems)

    def test_dependencia_sem_criterio_cross_feature(self):
        self.assertRejeita("- [ ] **XF-F02-F03-01** — chega\n", "", "F02 → F03 sem critério")

    def test_regra_nao_citada(self):
        self.assertRejeita("R13", "", "regra R13")

    def test_wave_errada(self):
        self.assertRejeita("- **Wave 4**: F04, F05", "- **Wave 4**: F04\n- **Wave 5**: F05", "waves declaradas")

    def test_dependencia_fora_do_consumes(self):
        self.assertRejeita("- F02: dados", "- nada", "não o cita em Consumes")

    def test_fora_de_escopo_vazio(self):
        self.assertRejeita("- App mobile", "", "Out of Scope")

    def test_ciclo(self):
        self.assertRejeita("| F01 | Nome | 1 | None |", "| F01 | Nome | 1 | F05 |", "ciclo")


class Contracts(Repo):
    def test_contratos_completos_passam(self):
        self.assertEqual(st.check_contracts(self.root, self.prd(), True), [])

    def test_criterio_cross_feature_fora_do_contrato(self):
        self.edit("docs/F03-nome/contract.md", "XF-F02-F03-01", "XF-F02-F03-99")
        problems = st.check_contracts(self.root, self.prd(), True)
        self.assertTrue(any("XF-F02-F03-01 sem item" in p for p in problems), problems)

    def test_item_inexistente(self):
        self.edit("docs/F01-nome/contract.md", "#### `UI-X-02`", "#### `UI-X-03`")
        self.assertTrue(any("UI-X-02, que não existe" in p for p in st.check_contracts(self.root, self.prd(), True)))


class Reports(Repo):
    def test_entrega_completa_passa(self):
        self.add_reports()
        self.assertEqual(st.check_reports(self.root, self.prd()), [])
        self.assertEqual(st.check_state(self.root, self.prd()), [])

    def test_relatorio_alterado_depois_do_commit(self):
        self.add_reports()
        self.edit(f"docs/F02-nome/eval-report-{RUN}.md", "HTTP 202", "HTTP 200")
        self.assertTrue(any("único commit" in p for p in st.check_reports(self.root, self.prd())))
        self.commit("ajuste")
        self.assertTrue(any("único commit" in p for p in st.check_reports(self.root, self.prd())))

    def test_relatorio_sobrevive_a_merge(self):
        self.git("switch", "-qc", "feat/x")
        self.add_reports()
        self.git("switch", "-q", "main")
        self.write("outro.txt", "x")
        self.commit("main avança")
        self.git("merge", "-q", "--no-ff", "-m", "merge", "feat/x")
        self.assertEqual(st.check_reports(self.root, self.prd()), [])

    def test_clean_com_item_reprovado(self):
        self.add_reports(verdict="FAIL")
        self.assertTrue(any("Status clean com o item UI-X-02" in p for p in st.check_reports(self.root, self.prd())))

    def test_item_sem_evidencia(self):
        self.add_reports(evidence="")
        self.assertTrue(any("sem evidência" in p for p in st.check_reports(self.root, self.prd())))

    def test_commit_inexistente(self):
        self.sha = "a" * 40
        self.add_reports()
        self.assertTrue(any("não existe neste repositório" in p for p in st.check_reports(self.root, self.prd())))

    def grow_contract(self):
        self.edit("docs/F01-nome/contract.md", "- given: b", "- given: b\n#### `UI-X-03` — três\n- given: c")
        self.commit("contrato ganha um item")

    def reevaluate(self, text):
        self.write("docs/F01-nome/eval-report-2027-01-03T10-00-00Z.md", text)
        self.commit("nova avaliação")

    def test_relatorio_substituido_vale_pelo_contrato_que_avaliou(self):
        self.add_reports()
        self.grow_contract()
        sha = self.git("rev-parse", "HEAD")
        self.reevaluate(report_text("F01", sha) + "\n#### `UI-X-03` — três\n**Verdict:** PASS\n\n**Evidence**\n\nHTTP 200\n")
        self.assertEqual(st.check_reports(self.root, self.prd()), [])

    def test_relatorio_mais_recente_vale_pelo_contrato_atual(self):
        self.add_reports()
        self.grow_contract()
        self.assertTrue(any("UI-X-03 do contrato sem veredito" in p for p in st.check_reports(self.root, self.prd())))
        self.reevaluate(report_text("F01", self.sha))
        found = [p for p in st.check_reports(self.root, self.prd()) if "UI-X-03 do contrato sem veredito" in p]
        self.assertEqual(len(found), 1)
        self.assertIn("2027-01-03", found[0])

    def test_relatorio_substituido_incompleto_continua_reprovado(self):
        self.add_reports(evidence="")
        self.reevaluate(report_text("F01", self.sha))
        self.assertTrue(any(f"F01-nome/eval-report-{RUN}.md: item API-X-01 sem evidência" in p
                            for p in st.check_reports(self.root, self.prd())))

    def test_reprovacao_mais_recente_vale(self):
        self.add_reports()
        self.write("docs/F01-nome/eval-report-2027-01-03T10-00-00Z.md", report_text("F01", self.sha, status="fail", verdict="FAIL"))
        self.commit("reprovou")
        self.assertTrue(any("F01: o relatório mais recente não aprova" in p for p in st.check_reports(self.root, self.prd())))
        self.assertTrue(any("F01: report_path não é o relatório mais recente" in p for p in st.check_state(self.root, self.prd())))


class Parallel(Repo):
    def prs(self, f04, f05, state="MERGED"):
        def pr(n, fid, dates):
            return {"number": n, "url": f"https://github.com/x/y/pull/{n}", "state": state, "headRefName": f"feat/{fid}-nome",
                    "commits": [{"committedDate": f"2027-01-02T{d}:00Z"} for d in dates]}
        self.write("README.md", "https://github.com/x/y/pull/1 https://github.com/x/y/pull/2")
        return [pr(1, "F04", f04), pr(2, "F05", f05)]

    def test_commits_sobrepostos_passam(self):
        self.assertEqual(st.check_parallel(self.root, self.prd(), self.prs(["10:00", "12:00"], ["11:00", "13:00"])), [])

    def test_em_sequencia_falha(self):
        problems = st.check_parallel(self.root, self.prd(), self.prs(["10:00", "11:00"], ["12:00", "13:00"]))
        self.assertTrue(any("F05 só começou depois do último commit de F04" in p for p in problems), problems)

    def test_pr_aberto_falha(self):
        problems = st.check_parallel(self.root, self.prd(), self.prs(["10:00", "12:00"], ["11:00", "13:00"], "OPEN"))
        self.assertTrue(any("ainda não foi mergeado" in p for p in problems))


class Stage(Repo):
    def stage(self, prs=()):
        return st.detect_stage(self.root, self.prd(), list(prs))[:3]

    def decide(self, choice="Opção A"):
        self.write("docs/decisions/technical-decisions-x.md", f"# D\n\n## TD-01: x\n\n**Decision:** {choice}\n")

    def set_done(self, *fids):
        self.write("docs/prd_progress.json", json.dumps({"features": {f: {"status": "done"} for f in fids}}))

    def test_sem_prd(self):
        self.assertEqual(st.detect_stage(self.root, None, [])[0], 1)

    def test_decisao_pendente(self):
        self.assertEqual(self.stage()[0], 2)
        self.decide("_[pending]_")
        self.assertEqual(self.stage()[0], 2)

    def test_falta_contrato(self):
        self.decide()
        (self.root / "docs/F01-nome/contract.md").unlink()
        self.assertEqual(self.stage(), (3, 1, "/spec-writer F01"))

    def test_fundacao_em_sequencia_e_wave_em_paralelo(self):
        self.decide()
        num, wave, command = self.stage()
        self.assertEqual((num, wave), (4, 1))
        self.assertIn("/implement-and-evaluate F01", command)
        self.set_done("F01", "F02", "F03")
        self.assertEqual(self.stage(), (4, 4, "/implement-and-evaluate-tmux wave 4"))

    def test_prs_abertos_e_fechamento(self):
        self.decide()
        self.set_done("F01", "F02", "F03")
        prs = [{"number": n, "url": "", "state": "OPEN", "headRefName": f"feat/F0{n}-nome", "commits": []} for n in (4, 5)]
        self.assertEqual(self.stage(prs)[:2], (5, 4))
        self.set_done(*DEPS)
        self.assertEqual(self.stage()[0], 6)


class FetchPrs(unittest.TestCase):
    def test_consulta_cabe_no_limite_do_github(self):
        with mock.patch.object(st, "run", return_value=(0, "[]")) as run:
            self.assertEqual(st.fetch_prs(Path(".")), [])
        command = run.call_args.args[0]
        prs = int(command[command.index("--limit") + 1])
        commits = authors = 100
        self.assertLessEqual(prs * commits * authors, 500_000)


if __name__ == "__main__":
    unittest.main()
