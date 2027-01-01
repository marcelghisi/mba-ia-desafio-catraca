#!/usr/bin/env python3
"""Detecta a etapa atual do desafio Catraca e confere os critérios que dá para conferir por script.

Só lê: nunca altera arquivo, branch ou GitHub.

  status.py                       painel com etapa, próximo comando, bloqueios e avisos
  status.py --check               todos os critérios de entrega; sai com 1 se algum falhar
  status.py --check prd contratos só essas áreas (prd, contratos, relatorios, estado, paralelo, ambiente)

O que ele não confere: o produto. Isso é o Fluxo do avaliador (passos 1 a 17 do enunciado).
"""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "evaluator/scripts"))
import check_report as cr  # noqa: E402

PRD, STATE = "docs/PRD.md", "docs/prd_progress.json"
RULES = [f"R{n:02d}" for n in range(1, 14)]
SCRIPTS = ("up.sh", "down.sh", "gates.sh")
README_SECTIONS = ("Como rodar", "Endereços", "Credenciais", "Mapa dos artefatos", "Decisões")
STAGES = {1: "PRD", 2: "Decisões técnicas", 3: "Especificação da wave", 4: "Implementação da wave",
          5: "Integração da wave", 6: "Fechamento"}


def run(cmd, cwd):
    try:
        p = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True, timeout=30)
        return p.returncode, p.stdout.strip()
    except (OSError, subprocess.TimeoutExpired):
        return 127, ""


def read(path):
    return path.read_text(encoding="utf-8") if path.is_file() else ""


# ------------------------------------------------------------------ leitura do PRD

def label_ids(block, label):
    """IDs de feature citados sob **label:** até o próximo rótulo em negrito."""
    out = set()
    for body in re.findall(rf"^\*\*{label}:?\*\*:?(.*?)(?=^\*\*|\Z)", block, re.M | re.S):
        out |= set(re.findall(r"\bF\d{2,}\b", body))
    return out


def parse_prd(text):
    clean = cr.without_fences(text)
    features = {}
    for fid, name, deps in re.findall(r"^\|\s*(F\d+)\s*\|([^|]*)\|[^|]*\|([^|]*)\|", clean, re.M):
        features[fid] = {"name": name.strip(), "deps": re.findall(r"F\d+", deps), "text": ""}
    parts = re.split(r"^#{2,3} +", clean, flags=re.M)
    for part in parts:
        m = re.match(r"(F\d+)\b", part)
        if m and m.group(1) in features:
            features[m.group(1)]["text"] += part.split("\n", 1)[-1] + "\n"
    for f in features.values():
        f["consumes"], f["provides_to"] = label_ids(f["text"], "Consumes"), label_ids(f["text"], "Provides")
    criteria = re.findall(r"^\s*- (?:\[[ x]\] )?\*\*(AC-F\d+-\d+|XF-F\d+-F\d+-\d+)\*\*(.*)$", clean, re.M)
    foundation = next((p for p in parts if p.startswith("Foundation Features")), "")
    return {
        "features": features, "criteria": criteria,
        "waves": {int(n): re.findall(r"F\d+", body) for n, body in re.findall(r"^\W*Wave (\d+)\W+(.*)$", clean, re.M)},
        "foundation": set(re.findall(r"^- \*\*(F\d+)", foundation, re.M)),
        "out_of_scope": next((p.split("\n", 1)[-1].strip() for p in parts
                              if re.match(r"(?:\d+\.\s*)?Out of Scope", p) and "\n" in p), ""),
    }


def computed_waves(features):
    """wave(f) = maior wave das dependências + 1; None quando há ciclo ou dependência inexistente."""
    level = {}
    while len(level) < len(features):
        ready = [f for f, d in features.items() if f not in level and all(x in level for x in d["deps"])]
        if not ready:
            return None
        level.update({f: max([level[x] for x in features[f]["deps"]], default=0) + 1 for f in ready})
    waves = {}
    for f, n in level.items():
        waves.setdefault(n, []).append(f)
    return waves


def parallel_waves(prd):
    out = {n: [f for f in fs if f not in prd["foundation"]] for n, fs in prd["waves"].items()}
    return {n: fs for n, fs in out.items() if len(fs) >= 2}


def owed(prd, fid):
    """Critérios que o contrato da feature deve cobrir: os dela e os cross-feature em que ela consome."""
    return [c for c, _ in prd["criteria"] if re.match(rf"AC-{fid}-|XF-F\d+-{fid}-", c)]


def folder(root, fid):
    found = sorted(p for p in (root / "docs").glob(f"{fid}-*") if p.is_dir())
    return found[0] if len(found) == 1 else None


# ------------------------------------------------------------------ conferências

def check_prd(root, prd):
    if prd is None:
        return [f"falta {PRD}"]
    feats, out = prd["features"], []
    if len(feats) < 5:
        out.append(f"{len(feats)} features na tabela de dependências; o mínimo é 5")
    ids = [c for c, _ in prd["criteria"]]
    out += [f"critério {c} repetido" for c in sorted({c for c in ids if ids.count(c) > 1})]
    for fid, f in feats.items():
        if not f["consumes"] and not f["provides_to"]:
            out.append(f"{fid} não declara Provides nem Consumes")
        if not any(c.startswith(f"AC-{fid}-") for c in ids):
            out.append(f"{fid} sem critério de aceite AC-{fid}-NN")
        for dep in f["deps"]:
            if dep not in feats:
                out.append(f"{fid} depende de {dep}, que não existe")
                continue
            if dep not in f["consumes"]:
                out.append(f"{fid} depende de {dep}, mas não o cita em Consumes")
            if fid not in feats[dep]["provides_to"]:
                out.append(f"{dep} não cita {fid} em Provides")
            if not any(c.startswith(f"XF-{dep}-{fid}-") for c in ids):
                out.append(f"dependência {dep} → {fid} sem critério cross-feature XF-{dep}-{fid}-NN")
        out += [f"{fid} consome de {x}, que não está nas dependências" for x in sorted(f["consumes"] - set(f["deps"]) - {fid})]
    for c in ids:
        m = re.match(r"XF-(F\d+)-(F\d+)-", c)
        if m and m.group(1) not in feats.get(m.group(2), {"deps": []})["deps"]:
            out.append(f"{c} não corresponde a nenhuma dependência do grafo")
    waves = computed_waves(feats)
    if waves is None:
        out.append("o grafo de dependências tem ciclo ou dependência inexistente")
    elif {n: set(fs) for n, fs in prd["waves"].items()} != {n: set(fs) for n, fs in waves.items()}:
        out.append(f"waves declaradas não batem com o grafo; calculadas: {waves}")
    if not parallel_waves(prd):
        out.append("nenhuma wave com duas ou mais features que possam rodar em paralelo")
    cited = {r for _, body in prd["criteria"] for r in re.findall(r"\bR\d{2}\b", body)}
    out += [f"regra {r} não é citada em nenhum critério" for r in RULES if r not in cited]
    if not prd["out_of_scope"]:
        out.append("seção Out of Scope ausente ou vazia")
    return out


def check_contract(root, prd, fid):
    path = folder(root, fid)
    if path is None:
        return [f"{fid} sem pasta única docs/{fid}-<slug>/"]
    out = [f"{fid} sem {n}" for n in ("spec.md", "plan.md", "contract.md") if not (path / n).is_file()]
    text = read(path / "contract.md")
    if not text:
        return out
    covered, items = cr.manifest(text), set(cr.contract_items(text))
    for c in owed(prd, fid):
        if not covered.get(c):
            out.append(f"{fid}: critério {c} sem item no contrato")
    for c, used in covered.items():
        if c not in owed(prd, fid):
            out.append(f"{fid}: {c} está no contrato, mas não é um critério desta feature no PRD")
        out += [f"{fid}: {c} aponta para o item {i}, que não existe" for i in used if i not in items]
    return out


def check_contracts(root, prd, require_all):
    if prd is None:
        return [f"falta {PRD}"]
    return [p for fid in prd["features"] if require_all or folder(root, fid) for p in check_contract(root, prd, fid)]


def reports(root, fid):
    path = folder(root, fid)
    return sorted(path.glob("eval-report-*.md")) if path else []


def check_reports(root, prd):
    if prd is None:
        return [f"falta {PRD}"]
    out = []
    for fid in prd["features"]:
        found = reports(root, fid)
        if not found:
            out.append(f"{fid} sem relatório de avaliação")
            continue
        for r in found:
            rel = r.relative_to(root).as_posix()
            commits = run(["git", "log", "--format=%h", "--", rel], root)[1].split()
            if len(commits) != 1 or run(["git", "status", "--porcelain", "--", rel], root)[1]:
                out.append(f"{rel}: deve estar em um único commit e sem alteração pendente; commits: {commits or 'nenhum'}")
            out += [f"{rel}: {p}" for p in cr.check(r)]
        last = cr.header(read(found[-1]), "Status")
        if last != "clean":
            out.append(f"{fid}: o relatório mais recente não aprova tudo (Status: {last or 'ausente'})")
        sha = cr.header(read(found[-1]), "Commit")
        if sha and run(["git", "merge-base", "--is-ancestor", sha, "HEAD"], root)[0] != 0:
            out.append(f"{fid}: o commit avaliado {sha[:9]} não está no histórico atual (squash ou rebase?)")
    return out


def load_state(root):
    try:
        return json.loads(read(root / STATE)).get("features", {})
    except (json.JSONDecodeError, AttributeError):
        return {}


def check_state(root, prd):
    if prd is None:
        return [f"falta {PRD}"]
    state = load_state(root)
    if not state:
        return [f"{STATE} ausente, vazio ou inválido"]
    active = {k for k, v in state.items() if v.get("status") != "removed"}
    out = [f"{fid} está em um só lugar: PRD ou arquivo de estado" for fid in sorted(active ^ set(prd["features"]))]
    for fid in sorted(active & set(prd["features"])):
        status, path, found = state[fid].get("status"), state[fid].get("report_path"), reports(root, fid)
        if status != "done":
            out.append(f"{fid} com status {status}, não done")
        if not path or not (root / path).is_file():
            out.append(f"{fid}: report_path não existe: {path}")
        elif found and (root / path).resolve() != found[-1].resolve():
            out.append(f"{fid}: report_path não é o relatório mais recente ({found[-1].name})")
    return out


def fetch_prs(root):
    # why: o GitHub recusa consultas de mais de 500 mil nós e conta PRs x 100 commits x 100 autores, existam ou não
    code, raw = run(["gh", "pr", "list", "--state", "all", "--limit", "40",
                     "--json", "number,url,state,headRefName,commits"], root)
    return json.loads(raw) if code == 0 and raw else None


def pr_of(prs, fid):
    found = [p for p in prs or [] if re.match(rf"feat/{fid}(-|$)", p["headRefName"]) and p["state"] != "CLOSED"]
    return max(found, key=lambda p: p["number"]) if found else None


def check_parallel(root, prd, prs):
    if prd is None:
        return [f"falta {PRD}"]
    if prs is None:
        return ["não foi possível ler os PRs com o gh"]
    readme, failures = read(root / "README.md"), []
    for n, fids in sorted(parallel_waves(prd).items()):
        found, out = {f: pr_of(prs, f) for f in fids}, []
        out += [f"wave {n}: {f} sem PR da branch feat/{f}-<slug>" for f, p in found.items() if not p]
        spans = {}
        for f, p in found.items():
            if not p:
                continue
            if p["state"] != "MERGED":
                out.append(f"wave {n}: PR #{p['number']} ({f}) ainda não foi mergeado")
            if p["url"] not in readme:
                out.append(f"wave {n}: PR #{p['number']} ({f}) não está no README")
            dates = sorted(c["committedDate"] for c in p["commits"])
            if dates:
                spans[f] = (dates[0], dates[-1])
        for a in spans:
            out += [f"wave {n}: {a} só começou depois do último commit de {b}" for b in spans
                    if a != b and spans[a][0] >= spans[b][1]]
        if not out:
            return []
        failures += out
    return failures or ["o PRD não tem wave paralela"]


def check_harness(root):
    out, agents, readme = [], read(root / "AGENTS.md"), read(root / "README.md")
    for s in SCRIPTS:
        path = root / "scripts" / s
        if not path.is_file() or not path.stat().st_mode & 0o111:
            out.append(f"scripts/{s} não existe ou não é executável")
        out += [f"{doc} não cita ./scripts/{s}" for doc, text in (("AGENTS.md", agents), ("README.md", readme))
                if f"./scripts/{s}" not in text]
    if "AGENTS.md" not in read(root / "CLAUDE.md"):
        out.append("CLAUDE.md não aponta para o AGENTS.md")
    out += [f"README sem a seção '{s}'" for s in README_SECTIONS if not re.search(rf"^## {s}", readme, re.M)]
    if "PENDENTE" in readme:
        out.append("README ainda tem trechos marcados como PENDENTE")
    for name in ("compose.yaml", "compose.yml", "docker-compose.yml"):
        text = read(root / name)
        if re.search(r"^name:|^\s+container_name:", text, re.M):
            out.append(f"{name} fixa nome de projeto ou de container; worktrees em paralelo colidiriam")
    return out


# ------------------------------------------------------------------ etapa atual

def pending_decisions(root):
    docs = sorted((root / "docs/decisions").glob("technical-decisions-*.md"))
    blocks = [(d, b) for d in docs for b in re.split(r"^(?=## TD-\d+)", read(d), flags=re.M)[1:]]
    bad = [f"{d.name}: {re.match(r'## (TD-[0-9]+)', b).group(1)}" for d, b in blocks
           if not re.search(r"^\*\*Decision:\*\*[ \t]*(?!.*pending)\S", b, re.M)]
    return bool(blocks), bad


def detect_stage(root, prd, prs):
    """Devolve (etapa, wave, próximo comando, motivo)."""
    problems = check_prd(root, prd)
    if problems:
        return 1, None, "/prd-writer (prompt em references/etapas.md)", problems[0]
    exists, pending = pending_decisions(root)
    if not exists or pending:
        return 2, None, "/research (prompt em references/etapas.md)", "decisões pendentes: " + ", ".join(pending) if pending else "não há documento de decisões"
    state = load_state(root)
    for n, fids in sorted(prd["waves"].items()):
        unspecified = [f for f in fids if check_contract(root, prd, f)]
        if unspecified:
            target = f"wave {n}" if len(fids) > 1 else fids[0]
            return 3, n, f"/spec-writer {target}", check_contract(root, prd, unspecified[0])[0]
        opened = [f for f in fids if (pr_of(prs, f) or {}).get("state") == "OPEN"]
        todo = [f for f in fids if state.get(f, {}).get("status") != "done" and f not in opened]
        team = [f for f in todo if f not in prd["foundation"]]
        if todo and len(team) >= 2:
            return 4, n, f"/implement-and-evaluate-tmux wave {n}", "em paralelo: " + ", ".join(team)
        if todo:
            branch = f"feat/{folder(root, todo[0]).name}"
            return 4, n, f"git switch -c {branch} && claude, depois /implement-and-evaluate {todo[0]}", f"{todo[0]} ainda não aprovada"
        if opened:
            return 5, n, None, "PRs abertos: " + ", ".join(f"{f} #{pr_of(prs, f)['number']}" for f in opened)
    return 6, None, "status.py --check, depois o Fluxo do avaliador em clone limpo", "todas as features aprovadas e integradas"


def detect_env(root):
    blocks, warns = [], []
    code, branch = run(["git", "branch", "--show-current"], root)
    if code != 0:
        return "", ["não é um repositório git"], warns
    if branch != "main":
        warns.append(f"estado lido da branch '{branch or 'detached'}'; a referência do projeto é a main")
    dirty = run(["git", "status", "--porcelain"], root)[1]
    if dirty:
        warns.append(f"{len(dirty.splitlines())} arquivo(s) sem commit")
    run(["git", "fetch", "-q", "origin"], root)
    behind = run(["git", "rev-list", "--left-right", "--count", "main...origin/main"], root)[1].split()
    if behind and behind != ["0", "0"]:
        warns.append(f"main local está {behind[0]} à frente e {behind[1]} atrás de origin/main")
    for cmd, why in ((["gh", "auth", "status"], "gh sem login: PRs não podem ser criados nem conferidos"),
                     (["docker", "info"], "Docker não responde"), (["tmux", "-V"], "tmux ausente: a wave paralela depende dele")):
        if run(cmd, root)[0] != 0:
            blocks.append(why)
    return branch, blocks, warns


AREAS = ("prd", "contratos", "relatorios", "estado", "paralelo", "ambiente")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--repo", default=".")
    ap.add_argument("--check", nargs="*", choices=AREAS, metavar="AREA")
    args = ap.parse_args()
    root = Path(args.repo).resolve()
    if not (root / "docs/ENUNCIADO.md").is_file():
        ap.error(f"{root} não parece ser a raiz do projeto (falta docs/ENUNCIADO.md)")
    prd = parse_prd(read(root / PRD)) if (root / PRD).is_file() else None

    if args.check is not None:
        chosen = args.check or AREAS
        checks = {
            "prd": lambda: check_prd(root, prd),
            "contratos": lambda: check_contracts(root, prd, require_all=not args.check),
            "relatorios": lambda: check_reports(root, prd),
            "estado": lambda: check_state(root, prd),
            "paralelo": lambda: check_parallel(root, prd, fetch_prs(root)),
            "ambiente": lambda: check_harness(root),
        }
        failed = False
        for area in chosen:
            problems = checks[area]()
            failed = failed or bool(problems)
            print(f"{'✗' if problems else '✓'} {area}")
            for p in problems:
                print(f"    - {p}")
        return 1 if failed else 0

    branch, blocks, warns = detect_env(root)
    num, wave, command, reason = detect_stage(root, prd, fetch_prs(root))
    print(f"Etapa {num}/6: {STAGES[num]}" + (f" (wave {wave})" if wave else ""))
    print(f"Motivo: {reason}\nPróximo comando: {command or '(sem comando: conduza com o usuário)'}\nBranch: {branch}")
    for title, items in (("Bloqueios", blocks), ("Avisos", warns)):
        print(f"{title}:" + ("" if items else " nenhum"))
        for item in items:
            print(f"  - {item}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
