"""기본 암송 카드 세트 → out/assets/builtin_decks.json"""
import json, os, sqlite3
from decks import DECKS

db = sqlite3.connect('/home/claude/build/out/bible.db')

# 일부만 외우는 구절(상/하)과 번역본 간 절 번호가 다른 구절의 본문 지정
# 원본 성경 DB에서 그대로 잘라 쓰며, 앱에서 사용자가 수정할 수 있음
OVERRIDES = {
    ('롬 11:36', 'KRV'): '이는 만물이 주에게서 나오고 주로 말미암고 주에게로 돌아감이라',
    ('롬 11:36', 'NIV'): 'For from him and through him and to him are all things.',
    ('렘 31:3', 'KRV'): '내가 영원한 사랑으로 너를 사랑하기에 인자함으로 너를 이끌었다 하였노라',
    ('렘 31:3', 'NIV'): 'I have loved you with an everlasting love; I have drawn you with loving-kindness.',
    ('벧전 4:11', 'KRV'): '만일 누가 말하려면 하나님의 말씀을 하는 것 같이 하고 누가 봉사하려면 하나님이 공급하시는 힘으로 하는 것 같이 하라',
    ('벧전 4:11', 'NIV'): 'If anyone speaks, he should do it as one speaking the very words of God. If anyone serves, he should do it with the strength God provides,',
}
NIV_REF_OVERRIDE = {'고후 13:13': (13, '14')}   # 개역개정 13:13 = NIV 13:14

def verse_text(t, bid, ch, v):
    return db.execute('select text from verses where translation_id=? and book_id=? and chapter=? and verse=?',
                      (t, bid, ch, v)).fetchone()[0]

out = []
for d in DECKS:
    cards = []
    for i, (label, topic, ref, part) in enumerate(d['cards']):
        bk, cv = ref.split(' ')
        ch, spec = cv.split(':')
        bid = db.execute('select book_id from book_aliases where alias=?', (bk,)).fetchone()[0]
        card = {'label': label, 'topic': topic, 'bookId': bid, 'chapter': int(ch),
                'verseSpec': spec, 'part': part, 'krvText': None, 'nivText': None}
        for t, key in (('KRV', 'krvText'), ('NIV', 'nivText')):
            if (ref, t) in OVERRIDES:
                full = verse_text(t, bid, int(ch), int(spec))
                assert OVERRIDES[(ref, t)] in full, (ref, t)
                card[key] = OVERRIDES[(ref, t)]
        if ref in NIV_REF_OVERRIDE:
            c2, v2 = NIV_REF_OVERRIDE[ref]
            card['nivText'] = verse_text('NIV', bid, c2, int(v2))
        cards.append(card)
    out.append({'id': d['id'], 'name': d['name'], 'description': d['description'],
                'sortOrder': len(out), 'cards': cards})

os.makedirs('/home/claude/build/out/assets', exist_ok=True)
with open('/home/claude/build/out/assets/builtin_decks.json', 'w', encoding='utf-8') as f:
    json.dump({'version': 1, 'decks': out}, f, ensure_ascii=False, indent=1)
print([(d['id'], len(d['cards'])) for d in out])
