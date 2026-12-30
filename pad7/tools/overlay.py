"""Reproduce the source changes against the exact upstream release decoded with Apktool 2.12.1."""
from pathlib import Path
import struct,re,hashlib
assert hashlib.sha256(Path('mpvEx-arm64-v8a-v1.3.1.apk').read_bytes()).hexdigest()=='499117d52d6a7695f5e41386fa60ca087d80963c1e2a12b13bb09f9bfff427f6'
root=Path('base')
pkg='app.marlboroadvance.mpvex'
new='app.marlboroadvance.pad7x'
p=root/'smali'/pkg.replace('.','/')/'ui/player/PlayerActivity.smali'
s=p.read_text()
def once(a,b):
    global s
    assert s.count(a)==1,(a,s.count(a))
    s=s.replace(a,b)
def call(name):
    return '    invoke-static/range {p0 .. p0}, Lpad7/Handoff;->'+name+'(Landroid/app/Activity;)V\n'
def before(name,code):
    idx=s.index('.method public final '+name+'(')
    line=s[idx:s.index('\n',s.index('.locals ',idx))+1]
    once(line,line+code)
for method in ('finish','finishAndRemoveTask'):
    before(method,"""    invoke-static/range {p0 .. p0}, Lpad7/Handoff;->defer(Landroid/app/Activity;)Z
    move-result v0
    if-eqz v0, :p7_continue
    return-void
    :p7_continue
"""+call('send'))
before('onDestroy',call('stop'))
before('onPause',call('pause'))
original='    invoke-super {p0}, Landroid/app/Activity;->finishAndRemoveTask()V'
once(original,'''    invoke-static {p0}, Lpad7/Handoff;->active(Landroid/app/Activity;)Z
    move-result v0
    if-eqz v0, :stock_p7
    invoke-super {p0}, Landroid/app/Activity;->finish()V
    return-void
    :stock_p7
'''+original)
for needle in ['    const-string v6, "MPV initialized"\n','    invoke-virtual {p0, p1}, Landroid/app/Activity;->setIntent(Landroid/content/Intent;)V\n']:
    once(needle,needle+call('start'))
before('setReturnIntent','''    invoke-static {p0}, Lpad7/Handoff;->active(Landroid/app/Activity;)Z
    move-result v0
    if-eqz v0, :normal_result
    return-void
    :normal_result
''')
# Guard the final local seek without altering track restoration.
i=s.index('    invoke-virtual {p0}, Lapp/marlboroadvance/mpvex/ui/player/PlayerActivity;->getPlayerPreferences()',s.index('.method public final applyPlaybackState('))
s=s[:i]+'''    invoke-static {p0}, Lpad7/Handoff;->active(Landroid/app/Activity;)Z
    move-result v2
    if-nez v2, :cond_8
'''+s[i:]
needle='    const-string v9, "Syncing from user MPV directory: "'
once(needle,'''    move-object/from16 v9, p0
    invoke-static {v9, v0}, Lpad7/ShaderSync;->copy(Landroid/content/Context;Landroid/net/Uri;)V
'''+needle)
p.write_text(s)
obs=p.with_name('PlayerObserver$$ExternalSyntheticLambda2.smali')
s=obs.read_text()
line='    invoke-virtual {p0}, Lapp/marlboroadvance/mpvex/ui/player/PlayerViewModel;->clearABLoop()V'
once(line,line+'\n    invoke-static {v3}, Lpad7/Handoff;->loaded(Landroid/app/Activity;)V')
obs.write_text(s)
main=p.parents[2]/'MainActivity.smali'
s=main.read_text()
line='    invoke-super {p0, p1}, Landroidx/activity/ComponentActivity;->onCreate(Landroid/os/Bundle;)V'
once(line,line+'\n    invoke-static/range {p0 .. p0}, Lpad7/Account;->setup(Landroid/app/Activity;)V')
main.write_text(s)
# R8 merged the Advanced section header into this synthetic lambda.
settings=main.parent/'ui/preferences/ComposableSingletons$AboutScreenKt$$ExternalSyntheticLambda2.smali'
s=settings.read_text()
label='    const-string p3, "Backup & Restore"'
once(label,'    invoke-static {p2}, Lpad7/SyncRow;->render(Landroidx/compose/runtime/GapComposer;)V\n'+label)
settings.write_text(s)
row=root/'smali/pad7/SyncRow.smali'
row.parent.mkdir(exist_ok=True)
row.write_bytes(Path(__file__).with_name('SyncRow.smali').read_bytes())
# The More sheet renders its statistics heading immediately after the controls.
more=p.parent/'controls/components/sheets/MoreSheetKt$$ExternalSyntheticLambda12.smali'
s=more.read_text()
heading='    const v1, 0x7f10018b'
once(heading,"""    const v1, 0x5710ba10
    invoke-virtual {v8, v1}, Landroidx/compose/runtime/GapComposer;->startReplaceGroup(I)V
    invoke-static {}, Lpad7/VideoLink;->available()Z
    move-result v1
    if-eqz v1, :p7_no_link
    invoke-static {v8}, Lpad7/LinkRow;->render(Landroidx/compose/runtime/GapComposer;)V
    :p7_no_link
    const/4 v1, 0x0
    invoke-virtual {v8, v1}, Landroidx/compose/runtime/GapComposer;->end(Z)V
"""+heading)
more.write_text(s)
# Reuse the release's Compose preference bridge with a different action.
s=row.read_text().replace('Lpad7/SyncRow;', 'Lpad7/LinkRow;')
once('Lpad7/Account;->show(', 'Lpad7/VideoLink;->copy(')
once('"Stremio sync"', '"Copy video link"')
once('"Account and playback progress"', '"Copy the current download URL"')
row.with_name('LinkRow.smali').write_text(s)
for file in (root/'smali').rglob('*.smali'):
    data=file.read_bytes()
    out=data
    for suffix in ['.provider','.networkstreaming','.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION','']:
        out=out.replace(('"'+pkg+suffix+'"').encode(),('"'+new+suffix+'"').encode())
    if data!=out: file.write_bytes(out)
# Keep compiled class names and resource identifiers intact. Update manifest
# identity, permission and provider strings of equal UTF-16 length only.
m=root/'AndroidManifest.xml'
b=bytearray(m.read_bytes())
def u(t):return (t+'\0').encode('utf-16le')
for suffix in ['', '.provider','.networkstreaming','.androidx-startup','.resources.AndroidContextProvider','.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION']:
    assert b.count(u(pkg+suffix))==1,suffix
    b=b.replace(u(pkg+suffix),u(new+suffix))
# Locate the launchMode resource ID in binary XML and alter its typed value.
off=8; edits=0; versions=0
while off<len(b):
    kind,h,size=struct.unpack_from('<HHI',b,off)
    assert size>=8
    if kind==0x180:
        ids=struct.unpack_from('<%dI'%((size-h)//4),b,off+h)
    if kind==0x102:
        start,stride,count=struct.unpack_from('<HHH',b,off+h+8)
        for i in range(count):
            at=off+h+start+i*stride
            n=struct.unpack_from('<I',b,at+4)[0]
            if n<len(ids) and ids[n]==0x0101021b and not versions:
                versions+=1
                assert struct.unpack_from("<I",b,at+16)[0]==1312
                struct.pack_into("<I",b,at+16,1402)
            if n<len(ids) and ids[n]==0x0101001d:
                assert struct.unpack_from('<I',b,at+16)[0]==2
                struct.pack_into('<I',b,at+16,1)
                edits+=1
    off+=size
assert edits==1 and versions==1
m.write_bytes(b)
r=root/'resources.arsc'
b=r.read_bytes()
assert b.count(b'mpvEx\0')==1
r.write_bytes(b.replace(b'mpvEx\0',b'mpvP7\0').replace(u(pkg),u(new)))
