"""Generate offline maxima from Fred Espenak, NASA/GSFC (eclipse.gsfc.nasa.gov).
Run from root with a cache directory as first argument. TD minus Delta T gives UT.
"""
from datetime import datetime, timedelta, timezone
from pathlib import Path
from urllib.request import urlretrieve
import re, sys, locale
locale.setlocale(locale.LC_TIME, 'C')
events = []
for k in ('SE','LE'):
    for y in range(1901,3000,100):
        page = Path(sys.argv[1]) / f'chin{k}{y}.html'
        if not page.exists():
            urlretrieve(f'https://eclipse.gsfc.nasa.gov/{k}cat5/{k}{y}-{y+99}.html',page)
        raw = page.read_text(errors='replace')
        rows = []
        for line in re.sub('<[^>]+>', '', raw).splitlines():
            fields = line.split()
            if len(fields)<9 or not re.fullmatch(r'\d{5}', fields[0]) or ':' not in fields[4]:
                continue
            td = datetime.strptime(' '.join(fields[1:5]),'%Y %b %d %H:%M:%S').replace(tzinfo=timezone.utc)
            ut = td - timedelta(seconds=int(fields[5]))
            kind = fields[8][0]
            assert kind in ('PATH' if k=='SE' else 'PTN'), fields
            rows.append(int(fields[0]))
            events.append((int(ut.timestamp()), k[0]+kind))
        assert len(rows)>200 and rows==list(range(rows[0],rows[-1]+1)), (page,len(rows))
events.sort()
print(len(events))
Path('core/src/main/resources/eclipses.csv').write_text(''.join(f'{t},{k}\n' for t,k in events))
