#!/usr/bin/env python3
"""Confere se um eval-report prova o que afirma, comparando-o com o contrato da mesma pasta.

Uso: python3 .claude/skills/evaluator/scripts/check_report.py docs/F03-compra/eval-report-<ts>.md
Sai com 0 se o relatório está completo, 1 se falta algo, 2 em erro de uso.
Um relatório que reprova a feature também pode estar completo: aqui se confere a prova, não o veredito.
"""
import re
import subprocess
import sys
from pathlib import Path

HEADER = ("Run", "Date", "Branch", "Commit", "Tool", "Model", "Status")
ITEM_RE = re.compile(r"^#### +`?([A-Z][A-Z0-9]*(?:-[A-Z0-9]+)*-\d+)`?", re.M)
CRITERION_RE = re.compile(r"\b(AC-F\d+-\d+|XF-F\d+-F\d+-\d+)\b")
VERDICT_RE = re.compile(r"^\*\*Verdict:\*\*[ \t]*`?(PASS|FAIL|BLOCKED|MANUAL|SKIPPED)`?[ \t]*$", re.M)


def without_fences(text):
    # why: evidência colada pode conter linhas com cara de título ou de item
    return re.sub(r"^```.*?^```", lambda m: "\n" * m.group(0).count("\n"), text, flags=re.M | re.S)


def section(text, title):
    m = re.search(rf"^## {re.escape(title)}\s*\n(.*?)(?=^## |\Z)", without_fences(text), re.M | re.S)
    return m.group(1) if m else ""


def manifest(text):
    """Mapeia cada critério do Coverage Manifest para os itens que o cobrem."""
    out = {}
    for row in section(text, "Coverage Manifest").splitlines():
        cells = [c.strip() for c in row.strip().strip("|").split("|")]
        found = CRITERION_RE.search(cells[0]) if len(cells) > 1 else None
        if found:
            out[found.group(1)] = re.findall(r"\b[A-Z][A-Z0-9]*(?:-[A-Z0-9]+)*-\d+\b", cells[-1])
    return out


def contract_items(text):
    return ITEM_RE.findall(without_fences(text))


def header(text, name):
    m = re.search(rf"^\*\*{name}:\*\*[ \t]*(.+?)[ \t]*$", text, re.M)
    value = m.group(1).strip("`* ") if m else ""
    return "" if value.startswith("<") else value


def report_items(text):
    """Mapeia cada item do relatório para (veredito, tem evidência)."""
    clean, out = without_fences(text), {}
    marks = list(ITEM_RE.finditer(clean))
    lines, clean_lines = text.splitlines(), clean.splitlines()
    for i, mark in enumerate(marks):
        start = clean.count("\n", 0, mark.start())
        end = clean.count("\n", 0, marks[i + 1].start()) if i + 1 < len(marks) else len(lines)
        for n in range(start + 1, end):
            if n < len(clean_lines) and re.match(r"#{1,3} ", clean_lines[n]):
                end = n
                break
        block = "\n".join(lines[start:end])
        verdict = VERDICT_RE.search(block)
        proof = re.split(r"^\*\*Evidence\*\*.*$", block, maxsplit=1, flags=re.M)
        body = re.sub(r"</?(details|summary)>|Show raw evidence|```\w*|^\s*---\s*$", "", proof[1], flags=re.M) if len(proof) > 1 else ""
        out[mark.group(1)] = (verdict.group(1) if verdict else None, bool(body.strip()))
    return out


def agreed_contract(report, sha):
    """Contrato com que o relatório é comparado: o atual ou, se ele já foi substituído, o do commit avaliado."""
    newest = max(report.parent.glob("eval-report-*.md"), key=lambda p: p.name)
    if report.name != newest.name and sha:
        # why: relatório commitado não muda, então não pode dever itens que o contrato ganhou depois dele
        old = subprocess.run(["git", "show", f"{sha}:./contract.md"], cwd=report.parent, capture_output=True)
        if old.returncode == 0:
            return old.stdout.decode("utf-8")
    return (report.parent / "contract.md").read_text(encoding="utf-8")


def check(report):
    """Devolve a lista de problemas do relatório; vazia quando ele está completo."""
    report = Path(report)
    contract = report.parent / "contract.md"
    if not contract.is_file():
        return [f"não há contract.md em {report.parent}"]
    text = report.read_text(encoding="utf-8")
    agreed = agreed_contract(report, header(text, "Commit"))
    out = [f"cabeçalho sem {name}" for name in HEADER if not header(text, name)]

    sha = header(text, "Commit")
    if sha and not re.fullmatch(r"[0-9a-f]{40}", sha):
        out.append(f"Commit deve ser o SHA completo, não '{sha}'")
    elif sha:
        found = subprocess.run(["git", "cat-file", "-e", f"{sha}^{{commit}}"], cwd=report.parent, capture_output=True)
        if found.returncode != 0:
            out.append(f"o commit avaliado {sha[:9]} não existe neste repositório")

    items, status = report_items(text), header(text, "Status")
    for item in contract_items(agreed):
        verdict, proven = items.get(item, (None, False))
        if verdict is None:
            out.append(f"item {item} do contrato sem veredito")
        elif not proven:
            out.append(f"item {item} sem evidência")
        elif status == "clean" and verdict != "PASS":
            out.append(f"Status clean com o item {item} em {verdict}")
    missing = set(manifest(agreed)) - set(manifest(text))
    out += [f"critério {c} do contrato fora do Coverage Manifest do relatório" for c in sorted(missing)]
    if not contract_items(agreed):
        out.append("o contrato não tem itens verificáveis")
    return out


def main():
    if len(sys.argv) != 2 or not Path(sys.argv[1]).is_file():
        print(__doc__, file=sys.stderr)
        return 2
    problems = check(sys.argv[1])
    for p in problems:
        print(f"✗ {p}")
    if not problems:
        print("✓ relatório completo: cabeçalho, commit, veredito e evidência de cada item do contrato")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
