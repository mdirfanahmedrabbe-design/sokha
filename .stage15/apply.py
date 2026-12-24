import subprocess, sys
from pathlib import Path
root = Path(__file__).resolve().parent.parent
patch = root / ".stage15" / "sokha.patch"
if not patch.exists():
    print("patch missing")
    sys.exit(1)
r = subprocess.run(["git", "apply", "--whitespace=nowarn", str(patch)], cwd=root, capture_output=True, text=True)
print(r.stdout)
print(r.stderr)
sys.exit(r.returncode)
