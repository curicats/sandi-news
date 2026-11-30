"""Fetch all feeds, group reports of the same event, grade them, write news.json.

Usage: python fetch.py [output_dir]

Grouping uses a multilingual sentence-embedding model (fastembed, runs on CPU, free) so a
Chinese, an English and a German headline about the same event land in one group. If the
model cannot be loaded, it falls back to character n-gram similarity, which only matches
headlines written in the same language.
"""
import calendar
import concurrent.futures as cf
import hashlib
import html
import json
import math
import os
import re
import sys
import time
from collections import Counter
from urllib.error import HTTPError
from urllib.parse import parse_qs, urlparse
from urllib.request import Request, urlopen

import feedparser

from sources import SOURCES

UA = "Mozilla/5.0 (compatible; SandiNews/1.0; personal news reader)"
MAX_AGE_H = 48
FACTCHECK_AGE_H = 24 * 7
PER_FEED = 60
PER_REGION = 80
SIM_EMBED = 0.70     # cosine threshold for the multilingual model
SIM_NGRAM = 0.42     # threshold for the fallback
LEXICAL_MIN = 0.22   # same-language reports in one group must share at least this much wording
JUNK_TITLE = re.compile(r"首页|数据库|频道$|^\S{0,6}$|- 澎湃新闻$|权威中文新闻媒体|news advisory|^(China|World|News)$", re.I)
WINDOW_H = 36        # two reports must be this close in time to join one group
NOW = time.time()


# ---------------------------------------------------------------- fetching
TAG = re.compile(r"<[^>]+>")
IMG = re.compile(r"<img[^>]+src=[\"']([^\"']+)[\"']", re.I)


def clean(text, limit=None):
    if not text:
        return ""
    text = html.unescape(TAG.sub(" ", text))
    text = re.sub(r"\s+", " ", text).strip()
    if limit and len(text) > limit:
        text = text[:limit].rsplit(" ", 1)[0] if " " in text[:limit] else text[:limit]
        text += "…"
    return text


def find_image(e):
    for key in ("media_content", "media_thumbnail"):
        for m in e.get(key, []) or []:
            url = m.get("url")
            if url and not url.endswith((".mp4", ".mp3")):
                return url
    for enc in e.get("enclosures", []) or []:
        if enc.get("type", "").startswith("image") and enc.get("href"):
            return enc["href"]
    for field in ("summary", "description"):
        m = IMG.search(e.get(field, "") or "")
        if m:
            return m.group(1)
    for c in e.get("content", []) or []:
        m = IMG.search(c.get("value", ""))
        if m:
            return m.group(1)
    return None


def download(url, tries=3):
    """GET with a short back-off on 429/5xx and network errors."""
    last = None
    for i in range(tries):
        try:
            req = Request(url, headers={"User-Agent": UA, "Accept-Language": "zh-CN,zh;q=0.9,en;q=0.8,de;q=0.7"})
            with urlopen(req, timeout=25) as r:
                return r.read()
        except HTTPError as ex:
            last = ex
            if ex.code not in (429, 500, 502, 503, 504):
                break
        except Exception as ex:
            last = ex
        time.sleep(2 + 3 * i)
    raise last


def unwrap_bing(link):
    """Bing News links go through bing.com/news/apiclick.aspx?...&url=<real link>."""
    if "bing.com/news/apiclick" in link:
        real = parse_qs(urlparse(link).query).get("url")
        if real:
            return real[0]
    return link


def fetch_source(src):
    via, feed, errors = None, None, []
    for kind, url in (("direct", src["url"]), ("bing", src.get("fallback"))):
        if not url:
            continue
        try:
            f = feedparser.parse(download(url))
            if f.entries:
                feed, via = f, kind
                break
            errors.append(f"{kind}: empty feed")
        except Exception as ex:  # network or parse error
            errors.append(f"{kind}: {type(ex).__name__}: {ex}"[:120])
    if feed is None:
        return src, [], "; ".join(errors)[:200] or "empty feed", None
    via = "Bing" if via == "bing" else ("Google" if src["url"].startswith("https://news.google.com") else None)

    items = []
    for e in feed.entries[:PER_FEED]:
        title = clean(e.get("title"))
        link = unwrap_bing(e.get("link") or "")
        if not title or not link:
            continue
        t = e.get("published_parsed") or e.get("updated_parsed")
        ts = calendar.timegm(t) if t else NOW
        if ts > NOW + 3600:
            ts = NOW
        if NOW - ts > (FACTCHECK_AGE_H if src["tier"] == "factcheck" else MAX_AGE_H) * 3600:
            continue
        summary = clean(e.get("summary") or e.get("description"), 300)
        if via == "Google":
            # Google News titles end with " - Outlet"; its summary is only a link list.
            title = re.sub(r"\s+[-–|]\s+[^-–|]{2,40}$", "", title)
            summary = ""
        if summary and summary.rstrip("…").strip() == title:
            summary = ""
        if JUNK_TITLE.search(title):   # section pages and index pages that slip into search feeds
            continue
        items.append(dict(src=src["id"], title=title, summary=summary, url=link, ts=int(ts),
                          image=find_image(e), lang=src["lang"]))
    err = None if items else "no reports in the last 48 hours"
    return src, items, err, via


# ---------------------------------------------------------------- similarity
def load_embedder():
    try:
        from fastembed import TextEmbedding
        model = TextEmbedding("sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2")

        def embed(texts):
            import numpy as np
            v = np.array(list(model.embed(texts)), dtype="float32")
            v /= np.linalg.norm(v, axis=1, keepdims=True) + 1e-9
            return v
        return embed
    except Exception as ex:
        print(f"[warn] embedding model unavailable ({type(ex).__name__}: {ex}); using n-gram fallback", file=sys.stderr)
        return None


def ngrams(text, lang):
    text = text.lower()
    if lang == "zh":
        text = re.sub(r"\s+", "", text)
        return Counter(text[i:i + 2] for i in range(len(text) - 1))
    words = re.findall(r"\w{3,}", text)
    return Counter(words) + Counter(w[:6] for w in words)


def ngram_sim(a, b):
    common = sum(min(a[k], b[k]) for k in a.keys() & b.keys())
    total = sum(a.values()) + sum(b.values())
    return 2 * common / total if total else 0.0


def cluster(items, embed):
    """Greedy single pass, newest first. Returns list of lists of item indices."""
    order = sorted(range(len(items)), key=lambda i: -items[i]["ts"])
    groups = []  # each: dict(members=[...], centroid=vec or None, grams=[...])
    if embed:
        import numpy as np
        vecs = embed([(items[i]["title"] + " " + items[i]["summary"][:160]).strip() for i in range(len(items))])
        grams = [ngrams(it["title"], it["lang"]) for it in items]
        cents = np.zeros((0, vecs.shape[1]), dtype="float32")

        def fits(g, i):
            seed = groups[g]["members"][0]
            if abs(items[seed]["ts"] - items[i]["ts"]) > WINDOW_H * 3600:
                return False
            # closeness to the group's first report, so the centroid cannot drift
            if float(vecs[seed] @ vecs[i]) < SIM_EMBED - 0.06:
                return False
            # the model over-rates short same-language headlines (especially Chinese), so a report
            # in a language the group already has must also share wording with one of them
            same = [m for m in groups[g]["members"][:8] if items[m]["lang"] == items[i]["lang"]]
            if same and max(ngram_sim(grams[i], grams[m]) for m in same) < LEXICAL_MIN:
                return False
            return True

        for i in order:
            best = None
            if len(groups):
                sims = cents @ vecs[i]
                for g in np.argsort(-sims)[:6]:
                    if sims[g] < SIM_EMBED:
                        break
                    if fits(g, i):
                        best = g
                        break
            if best is None:
                groups.append({"members": [i], "sum": vecs[i].copy()})
                cents = np.vstack([cents, vecs[i]])
            else:
                g = groups[best]
                g["members"].append(i)
                g["sum"] += vecs[i]
                cents[best] = g["sum"] / (np.linalg.norm(g["sum"]) + 1e-9)
    else:
        grams = [ngrams(it["title"], it["lang"]) for it in items]
        for i in order:
            best, best_sim = None, SIM_NGRAM
            for gi, g in enumerate(groups):
                if abs(items[g["members"][0]]["ts"] - items[i]["ts"]) > WINDOW_H * 3600:
                    continue
                s = max(ngram_sim(grams[i], grams[m]) for m in g["members"][:4]
                        if items[m]["lang"] == items[i]["lang"]) if any(items[m]["lang"] == items[i]["lang"] for m in g["members"][:4]) else 0
                if s > best_sim:
                    best, best_sim = gi, s
            if best is None:
                groups.append({"members": [i]})
            else:
                groups[best]["members"].append(i)
    return [g["members"] for g in groups]


# ---------------------------------------------------------------- grading
CATS = [
    ("体育", r"足球|篮球|比赛|冠军|奥运|联赛|football|soccer|league|olympic|champion|tennis|coach|goal|fußball|bundesliga|trainer|meister|olympia|tennis|handball"),
    ("冲突", r"战争|冲突|袭击|空袭|导弹|停火|军队|军事|恐袭|\bwar\b|\battack(s|ed)?\b|strike on|missile|ceasefire|troops|military|killed|krieg|angriff|waffenruhe|rakete|bundeswehr|militär"),
    ("政治", r"选举|总统|总理|议会|政府|部长|外交|会谈|峰会|election|president|prime minister|parliament|minister|government|summit|diplomat|bundestag|kanzler|regierung|minister|wahl|koalition|partei|cdu|spd|afd|grüne"),
    ("经济", r"经济|股市|央行|利率|通胀|关税|贸易|企业|GDP|PMI|增长|economy|market|stocks|inflation|tariff|trade|bank|rates|gdp|company|wirtschaft|inflation|zins|börse|unternehmen|konjunktur|haushalt|stellen"),
    ("科技", r"科技|人工智能|\bAI\b|芯片|卫星|航天|互联网|\btech|artificial intelligence|\bchips?\b|satellite|spacecraft|software|technik|künstliche intelligenz|\bki\b|raumfahrt|digital"),
    ("环境", r"气候|天气|寒潮|暴雨|地震|洪水|台风|环境|climate|weather|storm|earthquake|flood|wildfire|heatwave|klima|wetter|unwetter|hochwasser|erdbeben|sturm"),
]

# ---------------------------------------------------------------- which tab a story belongs to
CHINA_KW = re.compile(r"中国|我国|全国|国务院|国家统计局|习近平|李强|北京|上海|广州|深圳|香港|澳门|新疆|西藏|中央|"
                      r"中[美日俄欧德法英韩印非澳]|[省市]委|\bChina\b|Chinese|Beijing|Shanghai|Hong Kong|\bXi\b|Peking|chinesisch", re.I)
GERMANY_KW = re.compile(r"德国|柏林|欧盟|欧洲|Deutschland|deutsch|Germany|German|Berlin|Bundes|Kanzler|Merz|Bundestag|Bundesrat|"
                        r"\bSPD\b|\bCDU\b|\bCSU\b|\bAfD\b|Grüne|\bFDP\b|Linke|Bayern|Hamburg|München|Köln|Frankfurt|Sachsen|"
                        r"Thüringen|Brandenburg|Hessen|NRW|Nordrhein|Niedersachsen|Baden|Württemberg|Bremen|Rheinland|Saarland|"
                        r"Schleswig|Mecklenburg|Deutsche Bahn|Bundeswehr|\bEU\b|EU-|Europa|europä|Europe|European|Brüssel|Brussels|"
                        r"Frankreich|France|Spanien|Spain|Italien|Italy|Polen|Poland|Österreich|Austria|Schweiz|Switzerland|Swiss|"
                        r"Niederlande|Netherlands|Belgien|Belgium|Dänemark|Denmark|Schweden|Sweden|Tschechien|Czech|Griechenland|Greece|"
                        r"Portugal|Ungarn|Hungary|Rumänien|Romania|Finnland|Finland|Norwegen|Norway|Irland|Ireland|Kroatien|Slowakei|"
                        r"Bulgarien|Luxemburg|Großbritannien|Britain|\bUK\b|London|Paris|Wien|Vienna", re.I)
FOREIGN_ZH = re.compile(r"美国|美媒|美军|日本|日媒|俄罗斯|俄方|乌克兰|以色列|伊朗|巴勒斯坦|加沙|沙特|巴基斯坦|阿富汗|印度|韩国|朝鲜|"
                        r"英国|法国|德国|欧盟|欧洲|联合国|叙利亚|土耳其|也门|泰国|越南|菲律宾|澳大利亚|巴西|阿根廷|墨西哥|加拿大|"
                        r"非洲|缅甸|黎巴嫩|胡塞|特朗普|普京|外媒|外长|总统|内塔尼亚胡|泽连斯基|马克龙|莫迪|哈马斯|真主党")
FOREIGN_DE = re.compile(r"\bUSA\b|US-|Trump|Israel|Gaza|Iran|Russland|Ukraine|Putin|Selenskyj|Japan|Indien|Nahost|Afrika|"
                        r"Syrien|Türkei|Kalifornien|Washington|Peking|China|Taiwan|Korea|Pakistan|Afghanistan|Brasilien|"
                        r"Argentinien|Mexiko|Kanada|Australien|Myanmar|Saudi|Jemen|Libanon|Venezuela|Kolumbien", re.I)


def pick_region(texts, srcs):
    text = " ".join(texts)
    home = Counter(s["region"] for s in srcs)
    # a passing mention in one of many reports is not enough: at least a third must mention it
    need = max(1, math.ceil(len(texts) / 3))
    china = sum(bool(CHINA_KW.search(t)) for t in texts) >= need
    europe = sum(bool(GERMANY_KW.search(t)) for t in texts) >= need
    if china and europe:
        return "cn" if home.get("cn", 0) >= home.get("de", 0) else "de"
    if china:
        return "cn"
    if europe:
        return "de"
    regions = set(home)
    if regions == {"cn"}:          # only Chinese outlets: domestic unless clearly about abroad
        return "gl" if FOREIGN_ZH.search(text) else "cn"
    if regions == {"de"} and all(s["lang"] == "de" for s in srcs):
        return "gl" if FOREIGN_DE.search(text) else "de"
    return "gl"


def categorize(text):
    t = text.lower()
    for name, pattern in CATS:
        if re.search(pattern, t, re.I):
            return name
    return "社会"


def grade(srcs):
    """srcs: list of source dicts in the group (one per item)."""
    if any(s["tier"] == "factcheck" for s in srcs):
        return "factcheck"
    owners = {s["owner"] for s in srcs}
    blocs = {s["bloc"] for s in srcs}
    wire = any(s["tier"] == "wire" for s in srcs)
    if len(owners) >= 3 and wire and len(blocs) >= 2:
        return "ok"
    if len(owners) >= 2:
        return "multi"
    return "single"


REGION_LANG = {"cn": "zh", "gl": "en", "de": "de"}
TIER_RANK = {"wire": 0, "public": 1, "paper": 2, "market": 2, "state": 3, "intl": 3, "factcheck": 4}


def build(items, groups, src_by_id):
    out = {"cn": [], "gl": [], "de": []}
    for members in groups:
        its = [items[i] for i in members]
        srcs = [src_by_id[it["src"]] for it in its]
        region = pick_region([it["title"] + " " + it["summary"][:120] for it in its], srcs)
        level = grade(srcs)
        owners = {s["owner"] for s in srcs}

        want = REGION_LANG[region]
        ranked = sorted(its, key=lambda it: (it["lang"] != want, TIER_RANK[src_by_id[it["src"]]["tier"]], -it["ts"]))
        lead = ranked[0]
        zh = next((it for it in ranked if it["lang"] == "zh"), None)
        summary = next((it["summary"] for it in ranked if it["summary"] and it["lang"] == lead["lang"]), "") \
            or next((it["summary"] for it in ranked if it["summary"]), "")
        image = next((it["image"] for it in ranked if it["image"]), None)

        seen, sources = set(), []
        for it in sorted(its, key=lambda it: it["ts"]):
            if (it["src"], it["title"]) in seen:
                continue
            seen.add((it["src"], it["title"]))
            s = src_by_id[it["src"]]
            sources.append(dict(id=s["id"], name=s["name"], tier=s["tier"], bloc=s["bloc"], lang=it["lang"],
                                title=it["title"], url=it["url"], ts=it["ts"]))

        newest = max(it["ts"] for it in its)
        age_h = (NOW - newest) / 3600
        score = (len(owners) + (1.5 if level == "ok" else 0)) * math.exp(-age_h / 18)
        first_item = min(its, key=lambda it: it["ts"])
        gid = "e" + hashlib.md5(first_item["url"].encode()).hexdigest()[:12]
        out[region].append(dict(
            id=gid, region=region, level=level, category=categorize(" ".join(it["title"] for it in its[:3])),
            title=lead["title"], lang=lead["lang"], title_zh=zh["title"] if zh and lead["lang"] != "zh" else None,
            summary=summary, image=image, first=min(it["ts"] for it in its), latest=newest,
            owners=len(owners), score=round(score, 4), sources=sources,
        ))

    for region, lst in out.items():
        facts = [c for c in lst if c["level"] == "factcheck"][:4]
        news = [c for c in lst if c["level"] != "factcheck"]
        news.sort(key=lambda c: -c["score"])
        out[region] = news[:PER_REGION] + sorted(facts, key=lambda c: -c["latest"])
    return out


# ---------------------------------------------------------------- Germany extras
def life(regions):
    rail = None
    for c in regions["de"]:
        text = " ".join(s["title"] for s in c["sources"])
        if re.search(r"streik", text, re.I) and re.search(r"\bbahn|\bgdl\b|\bevg\b|deutsche bahn|\bdb\b|zug", text, re.I):
            rail = dict(cluster=c["id"], title=c["title"], level=c["level"])
            break
    rate = None
    try:
        with urlopen(Request("https://api.frankfurter.app/latest?from=EUR&to=CNY", headers={"User-Agent": UA}), timeout=15) as r:
            d = json.load(r)
        rate = dict(eur_cny=d["rates"]["CNY"], date=d["date"], source="EZB / Frankfurter")
    except Exception as ex:
        print(f"[warn] exchange rate: {ex}", file=sys.stderr)
    return dict(rail_strike=rail, rate=rate)


# ---------------------------------------------------------------- main
def main():
    out_dir = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "out")
    os.makedirs(out_dir, exist_ok=True)
    src_by_id = {s["id"]: s for s in SOURCES}

    items, health = [], []
    with cf.ThreadPoolExecutor(max_workers=12) as pool:
        for src, its, err, via in pool.map(fetch_source, SOURCES):
            items.extend(its)
            health.append(dict(id=src["id"], name=src["name"], region=src["region"], tier=src["tier"],
                               count=len(its), error=err, via=via))
            print(f"{'OK ' if its else 'ERR'} {src['id']:<14} {len(its):>3}  {via or ''} {err or ''}")

    # one entry per (outlet, url): Google News and the direct feed may return the same article
    dedup = {}
    for it in items:
        dedup.setdefault((src_by_id[it["src"]]["owner"], it["url"]), it)
    items = list(dedup.values())

    # fact-checks stay separate: merging one into a news group would wrongly flag the news itself
    facts = [it for it in items if src_by_id[it["src"]]["tier"] == "factcheck"]
    items = [it for it in items if src_by_id[it["src"]]["tier"] != "factcheck"]
    embed = load_embedder()
    groups = cluster(items, embed)
    groups += [[len(items) + k] for k in range(len(facts))]
    items += facts
    regions = build(items, groups, src_by_id)

    data = dict(
        version=1,
        generated=int(NOW),
        method="embedding" if embed else "ngram",
        regions=regions,
        life=life(regions),
        sources=sorted(health, key=lambda h: (h["region"], h["id"])),
    )
    path = os.path.join(out_dir, "news.json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
    ok = sum(1 for h in health if h["count"])
    lv = Counter(c["level"] for r in regions.values() for c in r)
    print(f"\n{len(items)} articles from {ok}/{len(health)} feeds -> "
          f"{sum(len(r) for r in regions.values())} events {dict(lv)}  [{data['method']}]  {path} "
          f"({os.path.getsize(path)//1024} KB)")


if __name__ == "__main__":
    main()
