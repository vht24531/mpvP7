# Assemble from the official APK's original entries, replacing only the edited
# resources, manifest and DEX. Drop obsolete signatures and ART baseline profiles.
import zipfile as z, re
from pathlib import Path
with z.ZipFile("mpvEx-arm64-v8a-v1.3.1.apk") as original, z.ZipFile("patched.apk") as edits, z.ZipFile("unsigned.apk","w") as archive:
    assert 'classes2.dex' not in original.namelist()
    for entry in original.infolist():
        path=entry.filename
        if path.startswith('assets/dexopt/') or re.match(r'^META-INF/[^/]+\.(RSA|DSA|EC|SF|MF)$',path,re.I):
            continue
        src=edits if path in ('AndroidManifest.xml','resources.arsc','classes.dex') else original
        archive.writestr(entry,src.read(path))
    archive.write('dex/classes.dex','classes2.dex',compress_type=z.ZIP_DEFLATED)
    archive.write(Path(__file__).resolve().parents[2]/'LICENSE','assets/pad7/LICENSE.txt')
    archive.writestr('assets/pad7/NOTICE.txt','Modified mpvEx 1.3.1, 2026-12-26. Unofficial mpvP7. Source changes cover playback results, shader import, app identity and launch behavior. https://github.com/marlboro-advance/mpvEx')
