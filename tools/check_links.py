"""Listedeki sayfa ve logo adreslerinin HTTP yanıtını yazar. Yayının oynadığını DOĞRULAMAZ."""
import json
import sys
import urllib.request
from concurrent.futures import ThreadPoolExecutor

AGENT = "Mozilla/5.0 (compatible; CanliTv-link-check; +https://github.com/ahmetaslan2635-cyber/tv-player)"
FIELDS = ("livePageUrl", "youtubeUrl", "logoUrl")


def check(item):
    channel, field, url = item
    try:
        request = urllib.request.Request(url, headers={"User-Agent": AGENT})
        with urllib.request.urlopen(request, timeout=20) as response:
            result = f"{response.status} {response.headers.get_content_type()}"
    except Exception as error:  # rapor için her hata yazılır
        result = f"HATA {error}"
    return f"{channel}\t{field}\t{result}\t{url}"


with open(sys.argv[1], encoding="utf-8") as handle:
    channels = json.load(handle)["channels"]
items = [(c["id"], f, c[f]) for c in channels for f in FIELDS if c.get(f)]
with ThreadPoolExecutor(8) as pool:
    print("\n".join(pool.map(check, items)))
