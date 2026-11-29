"""News sources.

Fields
  id      short unique id
  name    display name
  region  which tab the feed mainly serves: cn / gl / de
  lang    zh / en / de
  tier    wire (news agency) / public (public broadcaster) / paper / market / state / intl / factcheck
  owner   media group. Sources with the same owner do not count as independent confirmation.
  bloc    editorial camp. "已证实" needs at least two different blocs, so a story that only
          Chinese state media (or only German public broadcasters) carry stays at "多源报道".
  url     RSS/Atom feed
  gnews   True when the feed is a Google News search limited to that outlet's own site
          (used for outlets such as Reuters and AP that no longer publish public RSS).
"""

def gnews(site, lang="en", query="", days=1):
    hl = {"en": ("en-US", "US", "US:en"), "zh": ("zh-CN", "CN", "CN:zh-Hans"), "de": ("de", "DE", "DE:de")}[lang]
    q = (query + " " if query else "") + f"site:{site} when:{days}d"
    from urllib.parse import quote
    return f"https://news.google.com/rss/search?q={quote(q)}&hl={hl[0]}&gl={hl[1]}&ceid={hl[2]}"


SOURCES = [
    # ---------------- 中国内地 ----------------
    dict(id="chinanews", name="中国新闻网", region="cn", lang="zh", tier="state", owner="chinanews", bloc="cn_state",
         url="https://www.chinanews.com.cn/rss/scroll-news.xml"),
    dict(id="people", name="人民网", region="cn", lang="zh", tier="state", owner="peoples_daily", bloc="cn_state",
         url=gnews("people.com.cn", "zh")),
    
    dict(id="xinhua", name="新华社", region="cn", lang="zh", tier="wire", owner="xinhua", bloc="cn_state",
         url=gnews("news.cn", "zh")),
    dict(id="cctv", name="央视新闻", region="cn", lang="zh", tier="state", owner="cmg", bloc="cn_state",
         url=gnews("news.cctv.com", "zh")),
    dict(id="caixin", name="财新", region="cn", lang="zh", tier="market", owner="caixin", bloc="cn_market",
         url=gnews("caixin.com", "zh")),
    dict(id="thepaper", name="澎湃新闻", region="cn", lang="zh", tier="market", owner="thepaper", bloc="cn_market",
         url=gnews("thepaper.cn", "zh")),
    dict(id="yicai", name="第一财经", region="cn", lang="zh", tier="market", owner="yicai", bloc="cn_market",
         url=gnews("yicai.com", "zh")),
    dict(id="bbc_zh", name="BBC 中文", region="cn", lang="zh", tier="public", owner="bbc", bloc="intl",
         url="https://feeds.bbci.co.uk/zhongwen/simp/rss.xml"),
    dict(id="dw_zh", name="DW 中文", region="cn", lang="zh", tier="public", owner="dw", bloc="intl",
         url="https://rss.dw.com/rdf/rss-chi-all"),
    dict(id="zaobao", name="联合早报", region="cn", lang="zh", tier="paper", owner="sph", bloc="intl",
         url=gnews("zaobao.com.sg", "zh")),
    dict(id="reuters_cn", name="Reuters", region="cn", lang="en", tier="wire", owner="reuters", bloc="intl",
         url=gnews("reuters.com", "en", "China")),

    # ---------------- 全球 ----------------
    dict(id="reuters", name="Reuters", region="gl", lang="en", tier="wire", owner="reuters", bloc="intl",
         url=gnews("reuters.com/world", "en")),
    dict(id="ap", name="AP", region="gl", lang="en", tier="wire", owner="ap", bloc="intl",
         url=gnews("apnews.com", "en")),
    dict(id="afp", name="AFP", region="gl", lang="en", tier="wire", owner="afp", bloc="intl",
         url=gnews("afp.com", "en")),
    dict(id="bbc", name="BBC", region="gl", lang="en", tier="public", owner="bbc", bloc="intl",
         url="https://feeds.bbci.co.uk/news/world/rss.xml"),
    dict(id="guardian", name="Guardian", region="gl", lang="en", tier="paper", owner="guardian", bloc="intl",
         url="https://www.theguardian.com/world/rss"),
    dict(id="aljazeera", name="Al Jazeera", region="gl", lang="en", tier="intl", owner="aljazeera", bloc="intl",
         url="https://www.aljazeera.com/xml/rss/all.xml"),
    dict(id="france24", name="France 24", region="gl", lang="en", tier="public", owner="fmm", bloc="intl",
         url="https://www.france24.com/en/rss"),
    dict(id="npr", name="NPR", region="gl", lang="en", tier="public", owner="npr", bloc="intl",
         url="https://feeds.npr.org/1004/rss.xml"),
    dict(id="dw_en", name="DW", region="gl", lang="en", tier="public", owner="dw", bloc="intl",
         url="https://rss.dw.com/rdf/rss-en-world"),
    dict(id="nhk", name="NHK World", region="gl", lang="en", tier="public", owner="nhk", bloc="intl",
         url=gnews("www3.nhk.or.jp/nhkworld", "en")),
    dict(id="un", name="UN News", region="gl", lang="en", tier="public", owner="un", bloc="intl",
         url="https://news.un.org/feed/subscribe/en/news/all/rss.xml"),
    dict(id="xinhua_en", name="新华社英文", region="gl", lang="en", tier="wire", owner="xinhua", bloc="cn_state",
         url=gnews("english.news.cn", "en")),

    # ---------------- 德国 · 欧洲 ----------------
    dict(id="tagesschau", name="tagesschau", region="de", lang="de", tier="public", owner="ard", bloc="de_public",
         url="https://www.tagesschau.de/index~rss2.xml"),
    dict(id="dlf", name="Deutschlandfunk", region="de", lang="de", tier="public", owner="dradio", bloc="de_public",
         url="https://www.deutschlandfunk.de/nachrichten-100.rss"),
    dict(id="zdf", name="ZDF heute", region="de", lang="de", tier="public", owner="zdf", bloc="de_public",
         url="https://www.zdf.de/rss/zdf/nachrichten"),
    dict(id="dw_de", name="DW", region="de", lang="de", tier="public", owner="dw", bloc="de_public",
         url="https://rss.dw.com/xml/rss-de-all"),
    dict(id="dpa", name="dpa", region="de", lang="de", tier="wire", owner="dpa", bloc="de_private",
         url="https://newsfeed.zeit.de/news/index"),
    dict(id="spiegel", name="Spiegel", region="de", lang="de", tier="paper", owner="spiegel", bloc="de_private",
         url="https://www.spiegel.de/schlagzeilen/index.rss"),
    dict(id="faz", name="FAZ", region="de", lang="de", tier="paper", owner="faz", bloc="de_private",
         url="https://www.faz.net/rss/aktuell/"),
    dict(id="sz", name="SZ", region="de", lang="de", tier="paper", owner="swmh", bloc="de_private",
         url="https://rss.sueddeutsche.de/rss/Topthemen"),
    dict(id="zeit", name="Zeit", region="de", lang="de", tier="paper", owner="zeit", bloc="de_private",
         url="https://newsfeed.zeit.de/index"),
    dict(id="handelsblatt", name="Handelsblatt", region="de", lang="de", tier="paper", owner="handelsblatt", bloc="de_private",
         url="https://www.handelsblatt.com/contentexport/feed/top-themen"),
    dict(id="tagesspiegel", name="Tagesspiegel", region="de", lang="de", tier="paper", owner="tagesspiegel", bloc="de_private",
         url="https://www.tagesspiegel.de/contentexport/feed/home"),
    dict(id="rbb", name="rbb24", region="de", lang="de", tier="public", owner="ard", bloc="de_public",
         url="https://www.rbb24.de/aktuell/index.xml/feed=rss.xml"),
    dict(id="reuters_de", name="Reuters", region="de", lang="en", tier="wire", owner="reuters", bloc="intl",
         url=gnews("reuters.com", "en", "Germany")),
    dict(id="euronews_de", name="Euronews", region="de", lang="de", tier="intl", owner="euronews", bloc="intl",
         url="https://de.euronews.com/rss"),
    dict(id="politico_eu", name="Politico EU", region="de", lang="en", tier="paper", owner="politico", bloc="intl",
         url="https://www.politico.eu/feed/"),

    # ---------------- 事实核查 ----------------
    dict(id="correctiv", name="Correctiv Faktencheck", region="de", lang="de", tier="factcheck", owner="correctiv", bloc="factcheck",
         url="https://correctiv.org/faktencheck/feed/"),
    dict(id="dpa_fc", name="dpa-Faktencheck", region="de", lang="de", tier="factcheck", owner="dpa", bloc="factcheck",
         url=gnews("dpa-factchecking.com", "de", days=7)),
    dict(id="afp_fc", name="AFP Fact Check", region="gl", lang="en", tier="factcheck", owner="afp", bloc="factcheck",
         url=gnews("factcheck.afp.com", "en", days=7)),
    dict(id="piyao", name="中国互联网联合辟谣平台", region="cn", lang="zh", tier="factcheck", owner="piyao", bloc="factcheck",
         url=gnews("piyao.org.cn", "zh", days=7)),
]
