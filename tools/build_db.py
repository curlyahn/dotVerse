"""dot암송 성경 DB 생성: 개역개정(KRV) + NIV  →  bible.db (Room createFromAsset 용)"""
import sqlite3, os, re
from parse import parse
from books import BOOKS

OUT = '/home/claude/build/out/bible.db'
DB_VERSION = 1

# 원본 파일의 장절 표기 오류 보정 (순서상 n번째 중복을 올바른 절로)
KRV_FIXES = {  # (book, ch, wrong_v, 몇번째 등장) -> correct_v
    (1, 29, 29, 1): 28,   # 창 29:28 이 29:29 로 잘못 표기됨
    (27, 3, 9, 2): 19,    # 단 3:19 가 3:9 로 잘못 표기됨
}

def parse_with_fixes(pattern, fixes):
    import glob
    LINE = re.compile(r'^(\d{2})(\S+) (\d+):(\d+)(?: (.*))?$')
    verses, seen = {}, {}
    for path in sorted(glob.glob(pattern)):
        for raw in open(path, encoding='utf-8'):
            line = raw.rstrip('\r\n')
            m = LINE.match(line)
            if not m:
                continue
            b, c, v = int(m[1]), int(m[3]), int(m[4])
            n = seen[(b, c, v)] = seen.get((b, c, v), 0) + 1
            v = fixes.get((b, c, v, n), v)
            text = re.sub(r'\s+', ' ', m[5] or '').strip()
            text = text.replace('：', ':')
            assert (b, c, v) not in verses, (path, line[:60])
            verses[(b, c, v)] = text
    return verses

SCHEMA = """
CREATE TABLE `translations` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `language` TEXT NOT NULL, PRIMARY KEY(`id`));
CREATE TABLE `books` (`id` INTEGER NOT NULL, `name_ko` TEXT NOT NULL, `abbr_ko` TEXT NOT NULL, `name_en` TEXT NOT NULL, `abbr_en` TEXT NOT NULL, `testament` TEXT NOT NULL, `chapter_count` INTEGER NOT NULL, PRIMARY KEY(`id`));
CREATE TABLE `book_aliases` (`alias` TEXT NOT NULL, `book_id` INTEGER NOT NULL, PRIMARY KEY(`alias`));
CREATE TABLE `verses` (`translation_id` TEXT NOT NULL, `book_id` INTEGER NOT NULL, `chapter` INTEGER NOT NULL, `verse` INTEGER NOT NULL, `text` TEXT NOT NULL, PRIMARY KEY(`translation_id`, `book_id`, `chapter`, `verse`));
"""

def norm(s):
    return re.sub(r'[\s.]', '', s).lower()

def main():
    krv = parse_with_fixes('/home/claude/utf/kornkrv*', KRV_FIXES)
    niv = parse_with_fixes('/home/claude/utf/engniv*', {})
    _, file_abbr_ko, _, _ = parse('/home/claude/utf/kornkrv*')

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    if os.path.exists(OUT):
        os.remove(OUT)
    db = sqlite3.connect(OUT)
    db.executescript(SCHEMA)
    db.executemany('INSERT INTO translations VALUES (?,?,?)', [
        ('KRV', '개역개정', 'ko'), ('NIV', 'New International Version', 'en')])

    aliases = {}
    def add(alias, bid):
        a = norm(alias)
        if a in aliases and aliases[a] != bid:
            raise SystemExit(f'alias 충돌: {alias} -> {aliases[a]} / {bid}')
        aliases[a] = bid

    for bid, nko, ako, nen, aen, extra in BOOKS:
        chapters = max(c for (b, c, _) in krv if b == bid)
        db.execute('INSERT INTO books VALUES (?,?,?,?,?,?,?)',
                   (bid, nko, ako, nen, aen, 'OT' if bid <= 39 else 'NT', chapters))
        for a in [nko, ako, nen, aen, file_abbr_ko[bid], *extra]:
            add(a, bid)
    db.executemany('INSERT INTO book_aliases VALUES (?,?)', sorted(aliases.items()))

    for tid, data in [('KRV', krv), ('NIV', niv)]:
        db.executemany('INSERT INTO verses VALUES (?,?,?,?,?)',
                       [(tid, b, c, v, t) for (b, c, v), t in sorted(data.items())])

    db.execute(f'PRAGMA user_version = {DB_VERSION}')
    db.commit()
    db.execute('VACUUM')
    db.close()
    print('KRV', len(krv), 'NIV', len(niv), 'aliases', len(aliases))

if __name__ == '__main__':
    main()
