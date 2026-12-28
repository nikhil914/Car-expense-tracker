import os, re, subprocess, time, xml.etree.ElementTree as ET
PKG, ACT = 'ae.sayyara.app', 'ae.sayyara.app/ae.sayyara.app.MainActivity'
os.makedirs('out/shots', exist_ok=True)
log = open('out/result.txt', 'w')
def note(s): print(s, flush=True); log.write(s + '\n'); log.flush()
def adb(*a, t=90):
    try: return subprocess.run(['adb', *a], capture_output=True, timeout=t).stdout.decode('utf8', 'replace')
    except subprocess.TimeoutExpired: return 'TIMEOUT'
def sh(c, t=90): return adb('shell', c, t=t)
def shot(n):
    with open(f'out/shots/{n}.png', 'wb') as f: subprocess.run(['adb', 'exec-out', 'screencap', '-p'], stdout=f, timeout=60)
def nodes():
    for _ in range(4):
        sh('uiautomator dump /data/local/tmp/ui.xml')
        x = sh('cat /data/local/tmp/ui.xml')
        try: ns = [n.attrib for n in ET.fromstring(x[x.index('<'):]).iter('node')]
        except Exception: time.sleep(1); continue
        w = next((n for n in ns if n['text'] == 'Wait'), None)
        if w and any("isn't responding" in n['text'] for n in ns):
            note('  dismissed: ' + next(n['text'] for n in ns if "isn't responding" in n['text']))
            x, y = mid(w); sh(f'input tap {x} {y}'); time.sleep(4); continue
        return ns
    return []
def mid(n): a = list(map(int, re.findall(r'-?\d+', n['bounds']))); return (a[0]+a[2])//2, (a[1]+a[3])//2
def find(t, start=False, ns=None):
    for n in ns if ns is not None else nodes():
        for v in (n['text'], n['content-desc']):
            if v and (v.lower() == t.lower() or start and v.lower().startswith(t.lower())): return n
def wait(t, s=12, start=False):
    end = time.time() + s
    while True:
        n = find(t, start)
        if n: return n
        if time.time() > end: raise Exception(f'not found: {t}; saw ' + ' | '.join(x['text'] or x['content-desc'] for x in nodes() if x['text'] or x['content-desc'])[:700])
def click(n): x, y = mid(n); sh(f'input tap {x} {y}'); time.sleep(1.5)
def tap(t, s=12, start=False): click(wait(t, s, start))
def up(): sh('input swipe 540 1700 540 900 400'); time.sleep(1)
def scroll_tap(t, start=False):
    for _ in range(9):
        n = find(t, start)
        if n: return click(n)
        up()
    raise Exception('not found after scrolling: ' + t)
def kb():
    if 'mInputShown=true' in sh('dumpsys input_method'): back()
def back(): sh('input keyevent 4'); time.sleep(1.2)
def edits(): return [n for n in nodes() if n['class'] == 'android.widget.EditText']
def fill(i, v): click(edits()[i]); sh('input keyevent 123; input keyevent ' + ' '.join(['67'] * 14)); sh(f'input text {v}'); time.sleep(.8); kb()
def link(l=None): sh(f'am start -W -n {ACT}' + (f' -a android.intent.action.VIEW -d "{l}"' if l else '')); time.sleep(3)
def has(*ts):
    for t in ts: wait(t, 12, True)
fails = 0
def step(name, f):
    global fails
    n0 = sh('logcat -d -b crash').count('FATAL EXCEPTION')
    try: f(); ok = 'ok'
    except Exception as e: ok = 'FAIL ' + str(e); shot('fail-' + name)
    if sh('logcat -d -b crash').count('FATAL EXCEPTION') > n0: ok += ' CRASH'
    if ok != 'ok':
        fails += 1; sh(f'am start -W --activity-clear-task -n {ACT}'); time.sleep(3)
    note(f'{name}: {ok}')

time.sleep(45)
sh('settings put global hide_error_dialogs 1'); adb('logcat', '-G', '8M')
note('install debug ' + adb('install', '-r', 'app/build/outputs/apk/debug/app-debug.apk', t=240).strip())
adb('install', '-r', 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk', t=240)
note(sh(f'am instrument -w -e class ae.sayyara.app.StoreScreenshots#seedOnly {PKG}.test/androidx.test.runner.AndroidJUnitRunner', t=240).strip()[-300:])
adb('uninstall', PKG + '.test')
note('update to release ' + adb('install', '-r', 'app/build/outputs/apk/release/app-release.apk', t=240).strip())
note('debuggable: ' + str('DEBUGGABLE' in sh(f'dumpsys package {PKG}')))
sh('logcat -c; logcat -b crash -c'); sh(f'pm grant {PKG} android.permission.POST_NOTIFICATIONS')

def home(): link(); wait('Stats', 40); has('Family SUV'); shot('home')
def history(): tap('History'); has('Al Barsha') if False else None; time.sleep(1); shot('history')
def stats(): tap('Stats'); time.sleep(2); shot('stats')
def reminders(): tap('More'); tap('Reminders'); has('Renew insurance', 'Oil change'); shot('reminders'); back()
def save_fill(): link('sayyara://add-fill'); fill(0, '180'); fill(1, '51420'); shot('fill'); scroll_tap('Save fill-up', True); time.sleep(3); shot('fill-saved'); assert not find('Save fill-up', True), 'sheet still open'
def save_cost(): link('sayyara://expenses/add?category=PARKING'); fill(0, '15'); shot('cost'); scroll_tap('Save', True); time.sleep(3); shot('cost-saved')
def trip():
    link('sayyara://route'); time.sleep(6); shot('trip-map'); sh('input swipe 540 2100 540 1300 400'); time.sleep(1)
    for _ in range(5):
        if len(edits()) >= 4: break
        sh('input swipe 1000 2000 1000 1500 400'); time.sleep(1)
    for i, v in enumerate(['25.19720', '55.27440', '24.48700', '54.35600']): fill(i, v)
    scroll_tap('Estimate cost'); time.sleep(12); shot('trip')
    seen = set()
    for _ in range(6):
        seen |= {n['text'] for n in nodes() if n['text']}
        if any(t.startswith('Per person') for t in seen): break
        up()
    shot('trip-b'); note('  trip ' + ' | '.join(sorted(seen))[:900])
    assert any(t.startswith('Tolls (') for t in seen), 'no estimate'; back()
def backup():
    link('sayyara://dashboard'); tap('More'); tap('Backup and restore'); tap('Choose folder'); time.sleep(4); shot('backup-picker')
    tap('Documents'); time.sleep(1)
    n = find('Use this folder'); 
    if n and n['enabled'] == 'false' or not n: raise Exception('folder cannot be used')
    click(n); tap('Allow'); time.sleep(2)
    for _ in range(3):
        if len(edits()) >= 2: break
        up()
    fill(0, 'testpass12'); fill(1, 'testpass12'); scroll_tap('Create encrypted backup'); time.sleep(8); shot('backup-made')
    for _ in range(4):
        n = next((x for x in nodes() if re.match(r'[\d.,]+ KB', x['text'])), None)
        if n: break
        up()
    click(n); shot('backup-ask'); click(edits()[-1]); sh('input text testpass12'); kb(); tap('Check backup'); time.sleep(4); shot('backup-check'); tap('Restore'); time.sleep(4); shot('backup-restored')
    link('sayyara://dashboard'); has('Family SUV')
def receipt():
    link('sayyara://add-fill'); tap('Scan receipt'); time.sleep(5); shot('photo-picker')
    ph = [n for n in nodes() if n['content-desc'].lower().startswith(('photo taken', 'image taken', 'photo', 'media'))and n['clickable'] == 'true']
    if not ph: raise Exception('no photo: ' + ' | '.join(n['content-desc'] for n in nodes() if n['content-desc']))
    click(ph[-1]); time.sleep(1)
    n = find('Add', True) or find('Done')
    if n: click(n)
    time.sleep(8); shot('receipt'); note('  fields ' + str([e['text'] for e in edits()]))
    assert not find('Could not read the receipt'), 'could not read the receipt'
    back()
def worker():
    sh('logcat -c'); note('  root ' + adb('root').strip()); time.sleep(4); sh('settings put global auto_time 0; date @$(($(date +%s) + 172800))'); time.sleep(3)
    for ns in ('-n androidx.work.systemjobscheduler ', ''):
        for i in range(4): note(f'  job {i}: ' + sh(f'cmd jobscheduler run -f {ns}{PKG} {i}').strip()[:120])
    time.sleep(6); l = [x for x in sh('logcat -d').splitlines() if 'WM-' in x and PKG in x]
    note('  ' + ' || '.join(l)[-900:])
    assert any('Worker result SUCCESS' in x for x in l), 'reminder worker did not succeed'
def tile_widget(): note('  widget ' + str([l.strip() for l in sh('dumpsys appwidget').splitlines() if PKG in l][:3]))
def arabic(): sh(f'cmd locale set-app-locales {PKG} --user 0 --locales ar'); time.sleep(3); link('sayyara://dashboard'); shot('home-ar'); link('sayyara://add-fill'); shot('fill-ar'); back(); sh(f'cmd locale set-app-locales {PKG} --user 0 --locales en'); time.sleep(2)
def startup_log():
    l = sh('logcat -d'); bad = [x for x in l.splitlines() if re.search(r'NoSuchMethod|ClassNotFound|NoSuchField|Could not instantiate|AbstractMethod', x)]
    note('  ' + '\n  '.join(bad[:12])); assert not any('ComponentDiscovery' in x or 'sayyara' in x for x in bad)
def fresh(): sh('pm clear ' + PKG); link(); time.sleep(4); shot('first-start'); assert len(nodes()) > 5
adb('push', 'smoke/receipt.png', '/sdcard/Pictures/receipt.png'); sh('am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/receipt.png; content call --uri content://media --method scan_volume --arg external_primary')
for f in (home, history, stats, reminders, save_fill, save_cost, trip, backup, receipt, startup_log, tile_widget, arabic, fresh, worker): step(f.__name__, f)
note(f'failed steps: {fails}')
open('out/crash.txt', 'w').write(sh('logcat -d -b crash'))
open('out/log.txt', 'w').write('\n'.join(l for l in sh('logcat -d').splitlines() if re.search(r'ClassNotFound|NoSuchMethod|NoSuchField|SerializationException|AbstractMethod|ae\.sayyara|mlkit|MLKit|WM-|Mbgl|UnsatisfiedLink', l))[-60000:])
