"""Inspect the actual release DEX. Requires Android build-tools on PATH."""
import subprocess
import sys

def check(apk):
    bridge = []
    in_bridge = False
    hooked = False
    with subprocess.Popen(["dexdump", "-d", apk], stdout=subprocess.PIPE,
                          text=True, errors="replace") as dump:
        for line in dump.stdout:
            if "Class descriptor  :" in line:
                in_bridge = line.strip().endswith(("'Lpad7/LinkRow;'", "'Lpad7/LinkLabel;'"))
            if in_bridge:
                bridge.append(line)
            elif "Lpad7/LinkRow;.render:" in line:
                hooked = True
    assert dump.returncode == 0 and hooked, "Missing More sheet hook"
    code = "".join(bridge)
    assert "compose/preference/" not in code, "Player cannot resolve LocalPreferenceTheme"
    for token in ("material3/CardKt;.TextButton:", "material3/TextKt;.Text-",
                  "Copy video link", "Lpad7/VideoLink;.copy:", "Lkotlin/jvm/functions/Function3;"):
        assert token in code, "Missing " + token
    print("More sheet uses a Material text button and calls VideoLink.copy")

if __name__ == "__main__":
    check(sys.argv[1])
