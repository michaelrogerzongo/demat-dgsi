#!/bin/bash
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
python3 - <<'PY'
import os, re, glob, subprocess
from datetime import datetime

REPRISE = "REPRISE_PROJET.md"
SUREFIRE = "backend/target/surefire-reports"

def tests():
    if not os.path.isdir(SUREFIRE): return "_(lancer mvn test)_"
    total = fa = err = 0
    lignes = []
    for f in sorted(glob.glob(SUREFIRE + "/*.txt")):
        name = os.path.basename(f).replace("bf.gov.dgsi.demat.", "").replace(".txt", "")
        with open(f) as fh:
            m = re.search(r"Tests run: (\d+), Failures: (\d+), Errors: (\d+)", fh.read())
        if m:
            n, x, y = int(m.group(1)), int(m.group(2)), int(m.group(3))
            total += n; fa += x; err += y
            lignes.append(f"| `{name}` | {n} | {x} | {y} |")
    if not lignes: return "_(aucun rapport)_"
    header = "| Classe | Tests | Échecs | Erreurs |\n|---|---|---|---|\n"
    footer = f"\n**Total : {total} tests, {fa} échecs, {err} erreurs**"
    return header + "\n".join(lignes) + footer

def git_log():
    r = subprocess.run(["git", "log", "--oneline", "-12"], capture_output=True, text=True)
    return "```\n" + (r.stdout.strip() or "_vide_") + "\n```"

def git_status():
    r = subprocess.run(["git", "status", "--short"], capture_output=True, text=True)
    out = r.stdout.strip()
    return "✅ Working tree propre" if not out else "```\n" + out + "\n```"

with open(REPRISE) as f: c = f.read()
date = datetime.now().strftime("%d/%m/%Y à %Hh%M")

def sub(content, name, value):
    s, e = f"<!-- AUTO:{name} -->", f"<!-- /AUTO:{name} -->"
    if s in content and e in content:
        pat = re.compile(re.escape(s)+r".*?"+re.escape(e), re.DOTALL)
        return pat.sub(f"{s}\n{value}\n{e}", content)
    return content

c = sub(c, "date", date)
c = sub(c, "tests", tests())
c = sub(c, "git-log", git_log())
c = sub(c, "git-status", git_status())

with open(REPRISE, "w") as f: f.write(c)
print(f"✅ AUTO mis à jour le {date}")
PY
