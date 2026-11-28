import re, sys, glob, os, collections

LINE = re.compile(r'^(\d{2})(\S+) (\d+):(\d+)(?: (.*))?$')

def parse(pattern):
    verses = {}          # (book, ch, v) -> text
    abbr = {}            # book -> abbreviation in file
    dups, bad = [], []
    for path in sorted(glob.glob(pattern)):
        for raw in open(path, encoding='utf-8'):
            line = raw.rstrip('\r\n')
            if not line.strip() or re.fullmatch(r'\d{2}', line.strip()):
                continue
            m = LINE.match(line)
            if not m:
                bad.append((os.path.basename(path), line[:80]))
                continue
            b, ab, c, v, t = int(m[1]), m[2], int(m[3]), int(m[4]), (m[5] or '')
            t = re.sub(r'\s+', ' ', t).strip()
            key = (b, c, v)
            if key in verses:
                dups.append(key)
            verses[key] = t
            abbr.setdefault(b, ab)
    return verses, abbr, dups, bad

if __name__ == '__main__':
    for name, pat in [('KRV', '/home/claude/utf/kornkrv*'), ('NIV', '/home/claude/utf/engniv*')]:
        v, a, d, bad = parse(pat)
        print(name, 'verses', len(v), 'books', len(a), 'dups', d[:5], 'bad', bad[:5])
        print(' empty', [k for k, t in v.items() if not t][:20])
