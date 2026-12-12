#!/usr/bin/env python3
"""Sync publicly listed Boykot Dedektifi category records into brands.json."""
import json, re, time
from datetime import datetime, timezone
from html.parser import HTMLParser
from urllib.parse import urljoin, urlparse, parse_qs, urlencode, urlunparse
from urllib.request import Request, urlopen
from concurrent.futures import ThreadPoolExecutor, as_completed

BASE = "https://boykotdedektifi.com"
OUT = "BoykotDedektifiWeb/brands.json"
STATUS_RE = re.compile(r"\b(Kesin\s+Boykot|İkincil\s+Boykot|Boykot|Uygun|Şüpheli|Araştırılıyor|Araştırma\s+Aşamasında)\b", re.I)

class PageParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.anchors = []
        self.current = None
        self.h1 = []
        self.in_h1 = False
    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "a" and attrs.get("href"):
            self.current = {"href": attrs["href"], "parts": [], "images": []}
        if tag == "img" and self.current is not None:
            src = attrs.get("src") or attrs.get("data-src") or attrs.get("data-lazy-src")
            if src:
                self.current["images"].append(src)
        if tag == "h1":
            self.in_h1 = True
    def handle_endtag(self, tag):
        if tag == "a" and self.current is not None:
            self.anchors.append(self.current)
            self.current = None
        if tag == "h1":
            self.in_h1 = False
    def handle_data(self, data):
        if self.current is not None:
            self.current["parts"].append(data)
        if self.in_h1:
            self.h1.append(data)

def get(url, attempts=3):
    for i in range(attempts):
        try:
            req = Request(url, headers={"User-Agent":"EhlibeytGenclikMerkezi-BoykotListSync/1.0 (public category index)", "Accept":"text/html"})
            with urlopen(req, timeout=25) as r:
                return r.read().decode("utf-8", "replace")
        except Exception:
            if i == attempts - 1:
                raise
            time.sleep(1.5 * (i + 1))

def parse(url, html):
    p = PageParser()
    p.feed(html)
    return p

def category_urls():
    found = {}
    for path in ("/categories", "/site-haritasi"):
        p = parse(BASE + path, get(BASE + path))
        for a in p.anchors:
            href = urljoin(BASE, a["href"])
            if urlparse(href).netloc.endswith("boykotdedektifi.com") and re.match(r"^/c/", urlparse(href).path):
                found[href.split("#")[0]] = " ".join("".join(a["parts"]).split())
    if not found:
        raise RuntimeError("Kategori bağlantıları bulunamadı; kaynak sayfa yapısı değişmiş olabilir.")
    return sorted(found)

def page_url(base, page):
    u = urlparse(base)
    q = parse_qs(u.query)
    if page > 1:
        q["pageNumber"] = [str(page)]
    else:
        q.pop("pageNumber", None)
    return urlunparse((u.scheme,u.netloc,u.path,u.params,urlencode(q,doseq=True),u.fragment))

def brand_records(url, html, fallback_category=""):
    p = parse(url, html)
    category = " ".join("".join(p.h1).split()) or fallback_category
    out = []
    for a in p.anchors:
        href = urljoin(BASE, a["href"])
        if not re.match(r"^/b/", urlparse(href).path):
            continue
        raw = " ".join("".join(a["parts"]).split())
        m = STATUS_RE.search(raw)
        if not m:
            continue
        name = raw[:m.start()].strip(" •|–-")
        bits = name.split()
        if len(bits) > 1 and len(bits[0]) == 1:
            name = " ".join(bits[1:])
        name = re.sub(r"^[A-ZÇĞİÖŞÜ]\s+", "", name, flags=re.I).strip()
        if not name:
            continue
        reason = raw[m.end():].strip(" •|–-")
        out.append({
            "name": name,
            "category": category,
            "status": m.group(1),
            "aliases": [],
            "source": "Boykot Dedektifi",
            "sourceUrl": href,
            "logoUrl": urljoin(BASE, a["images"][0]) if a.get("images") else "",
            "reason": reason[:1800]
        })
    return out, category


class LogoParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.images = []
        self.og_image = ""
    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "meta":
            prop = (attrs.get("property") or attrs.get("name") or "").lower()
            if prop in ("og:image", "twitter:image") and attrs.get("content") and not self.og_image:
                self.og_image = attrs["content"]
        if tag == "img":
            src = attrs.get("src") or attrs.get("data-src") or attrs.get("data-lazy-src")
            if src:
                self.images.append((src, attrs.get("alt", "")))

def brand_logo(row):
    try:
        req = Request(row["sourceUrl"], headers={"User-Agent":"EhlibeytGenclikMerkezi-BoykotListSync/1.0", "Accept":"text/html"})
        with urlopen(req, timeout=18) as response:
            html = response.read().decode("utf-8", "replace")
        parser = LogoParser()
        parser.feed(html)
        name = row["name"].casefold()
        matched = [src for src, alt in parser.images if alt and (name in alt.casefold() or alt.casefold() in name)]
        candidates = matched or ([parser.og_image] if parser.og_image else []) or [src for src, _ in parser.images]
        if candidates:
            row["logoUrl"] = urljoin(row["sourceUrl"], candidates[0])
    except Exception:
        pass
    return row

def main():
    cats = category_urls()
    jobs = []
    for cat_url in cats:
        html = get(cat_url)
        p = parse(cat_url, html)
        first_rows, _ = brand_records(cat_url, html)
        pages = {1}
        for a in p.anchors:
            href = urljoin(BASE, a["href"])
            q = parse_qs(urlparse(href).query)
            if "pageNumber" in q:
                try: pages.add(int(q["pageNumber"][0]))
                except (ValueError, IndexError): pass
        count_match = re.search(r"(\d+)\s*Marka\s*Listeleniyor", html, re.I)
        if count_match and first_rows:
            total = int(count_match.group(1))
            page_size = len(first_rows)
            if page_size:
                pages.update(range(1, (total + page_size - 1) // page_size + 1))
        for n in sorted(pages):
            jobs.append((cat_url, n, page_url(cat_url, n)))
    records = {}
    errors = []
    def work(job):
        cat_url, n, url = job
        html = get(url)
        rows, cat = brand_records(url, html)
        return rows, cat, url
    with ThreadPoolExecutor(max_workers=4) as pool:
        futures = [pool.submit(work, job) for job in jobs]
        for future in as_completed(futures):
            try:
                rows, cat, url = future.result()
                for row in rows:
                    records[row["sourceUrl"]] = row
            except Exception as exc:
                errors.append(str(exc))
    if not records:
        raise RuntimeError("Marka kayıtları alınamadı; mevcut brands.json korunuyor.")
    print(f"Collected {len(records)} brand records; checking available brand logos.")
    with ThreadPoolExecutor(max_workers=8) as pool:
        logo_futures = [pool.submit(brand_logo, row) for row in records.values()]
        for future in as_completed(logo_futures):
            try:
                future.result()
            except Exception as exc:
                errors.append(f"logo: {exc}")
    logo_count = sum(1 for row in records.values() if row.get("logoUrl"))
    print(f"Found {logo_count} brand logos.")
    data = {
        "checkedAt": datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds"),
        "title": "Boykot Dedektifi kaynaklı marka kayıtları",
        "source": BASE + "/",
        "sourceMethod": "Boykot Dedektifi'nin herkese açık kategori sayfaları",
        "categoryPagesFound": len(cats),
        "categoryPagesFetched": len(jobs),
        "recordCount": len(records),
        "syncWarnings": errors[:20],
        "brands": sorted(records.values(), key=lambda x: x["name"].casefold())
    }
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")
    print(f"Saved {len(records)} unique brand records from {len(cats)} category pages ({len(jobs)} paginated pages), with {logo_count} available logos.")
    if errors:
        print(f"Warnings: {len(errors)} pages failed; review syncWarnings in JSON.")

if __name__ == "__main__":
    main()
