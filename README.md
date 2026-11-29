# 三地新闻

每日新闻 App，分三个栏目：中国内地、全球、德国 · 欧洲。完全免费运行。

```
各媒体官方 RSS ──► GitHub Actions（每 30 分钟） ──► data 分支 news.json ──► 手机 App
                    抓取 · 跨语言归组 · 验证分级        GitHub / jsDelivr
```

## 目录

| 路径 | 内容 |
|---|---|
| `backend/sources.py` | 全部新闻来源：网址、语言、所属集团、阵营 |
| `backend/fetch.py` | 抓取、去重、多语言归组、验证分级、分栏目、德国汇率和罢工监测 |
| `.github/workflows/fetch-news.yml` | 每 30 分钟自动运行，结果推到 `data` 分支 |
| `android/` | Android App（Kotlin + Jetpack Compose，One UI 风格） |

## 验证规则

- **已证实**：至少 3 家互不隶属的媒体报道，其中至少 1 家是通讯社，并且来自至少两个阵营。
- **多源报道**：至少 2 家互不隶属的媒体。
- **单一来源**：只有 1 家报道。不推送，也不进简报。
- **事实核查**：辟谣平台、Correctiv、dpa-Faktencheck、AFP Fact Check 的核查结论单独列出。

同一集团旗下的媒体只算一家，比如人民日报和人民网、ARD 和 rbb24。

阵营分为：中国官方、中国市场化、国际、德国公共广播、德国私营。如果一件事只有中国官方媒体在报道，或者只有德国公共广播在报道，最多只能评为"多源报道"。

## 第一次部署（约 10 分钟）

1. 在 github.com 上新建一个**公开**仓库，名字叫 `sandi-news`。
   仓库必须公开：公开仓库的 Actions 分钟数不限量，私有仓库每月只有 2000 分钟，每 30 分钟运行一次会超额。仓库里只有代码，没有密钥或个人信息。
2. 在本文件夹打开 PowerShell，运行下面的命令，把 `你的用户名` 换成你的 GitHub 用户名：
   ```powershell
   git init -b main
   git add .
   git commit -m "三地新闻"
   git remote add origin https://github.com/你的用户名/sandi-news.git
   git push -u origin main
   ```
   第一次 push 会弹出浏览器窗口，在里面登录 GitHub。
3. 打开仓库的 **Actions** 页面，确认 `fetch-news` 已经运行成功（大约 2 分钟）。之后它会每 30 分钟自动运行一次。
4. 在手机 App 里打开 **设置 › 数据 › GitHub 数据仓库**，填 `你的用户名/sandi-news`，点"保存"。

## 编译 App

```powershell
cd android
$env:ANDROID_HOME = "D:\Android\Sdk"
D:\Android\tools\gradle-8.11.1\bin\gradle assembleRelease
```

生成的安装包在 `android/app/build/outputs/apk/release/app-release.apk`。

签名密钥是 `android/app/sandi-personal.jks`。它不会上传到 GitHub，请自己留一份备份：以后的新版本必须用同一个密钥签名，才能直接覆盖安装。

## 已知限制

- 路透社、美联社、新华社、财新等媒体没有公开的 RSS，这些来源通过 Google 新闻按该媒体网站筛选获取。这类条目没有导语和配图，链接会先经过 Google 跳转。
- 在中国内地，新闻数据会自动改从 jsDelivr 镜像下载，但打开 BBC、Spiegel 等外媒原文仍然需要翻墙。
- 离线翻译模型（德语、英语各约 30 MB）首次需要联网下载，建议在德国先下载好。
