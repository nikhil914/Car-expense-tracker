import glob, json, os, re, zipfile
from collections import Counter
aab = glob.glob('app/build/outputs/bundle/release/*.aab')[0]
z = zipfile.ZipFile(aab)
for n in z.namelist():
    if 'BUNDLE-METADATA' in n:
        print(n, z.getinfo(n).file_size)
for n in z.namelist():
    if n.endswith('r8.json'):
        print(n); print(json.dumps(json.loads(z.read(n)), indent=1)[:6000])
print('aab bytes', os.path.getsize(aab), 'dex bytes', sum(i.file_size for i in z.infolist() if i.filename.endswith('.dex')))
for a in glob.glob('app/build/outputs/apk/*/*.apk'):
    y = zipfile.ZipFile(a)
    print(a, os.path.getsize(a), 'dex', sum(i.file_size for i in y.infolist() if i.filename.endswith('.dex')))
kept, total = Counter(), Counter()
for l in open('app/build/outputs/mapping/release/mapping.txt'):
    m = re.match(r'(\S+) -> (\S+):$', l)
    if m:
        p = '.'.join(m[1].split('.')[:3]); total[p] += 1; kept[p] += m[1] == m[2]
print('classes', sum(total.values()), 'renamed', sum(total.values()) - sum(kept.values()))
for p, c in kept.most_common(25): print(p, c, 'of', total[p], 'kept')
for l in open('app/build/outputs/mapping/release/mapping.txt'):
    if re.match(r'ae\.sayyara\.app\.(platform\.(widget\.DashboardWidget|ReminderWorker|PriceRefreshWorker)|SayyaraApp|MainActivity)\S* -> ', l): print(l.strip())
