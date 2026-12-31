"""Helpers the Python in docker/scripts shares: XRPC calls against the local stack, TIDs, and GPX track points.

Standard library only. The scripts run with `python3 -I`, which leaves the script's folder off sys.path, so each puts this folder on it
before importing: `sys.path.insert(0, <docker/scripts>)`.
"""

import json
import math
import random
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

TID_ALPHABET = "234567abcdefghijklmnopqrstuvwxyz"


def fail(msg):
    print(f"FAIL {msg}", file=sys.stderr, flush=True)
    sys.exit(1)


def xrpc(base, method, verb="GET", params=None, body=None, headers=None, raw=None, content_type=None, token=None):
    """One XRPC call; returns (status, parsed JSON or raw bytes, response headers). Never raises on an HTTP error status."""
    url = f"{base}/xrpc/{method}"
    if params:
        url += "?" + urllib.parse.urlencode(params)
    data = None
    hdrs = dict(headers or {})
    if token:
        hdrs["Authorization"] = f"Bearer {token}"
    if body is not None:
        data = json.dumps(body).encode()
        hdrs["Content-Type"] = "application/json"
    elif raw is not None:
        data = raw
        hdrs["Content-Type"] = content_type or "application/octet-stream"
    return request(url, verb, data, hdrs)


def request(url, verb="GET", data=None, headers=None):
    """One HTTP call, for what isn't XRPC (a form POST, say); returns as xrpc does."""
    req = urllib.request.Request(url, data=data, headers=headers or {}, method=verb)
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            status, payload, rh = resp.status, resp.read(), dict(resp.headers)
    except urllib.error.HTTPError as e:
        status, payload, rh = e.code, e.read(), dict(e.headers)
    try:
        return status, json.loads(payload), rh
    except ValueError:
        return status, payload, rh


def create_session(pds, name, password):
    """createSession for NAME.test on PDS; returns as xrpc does."""
    return xrpc(pds, "com.atproto.server.createSession", "POST", body={"identifier": f"{name}.test", "password": password})


def get_service_auth(pds, token, aud, lxm):
    """getServiceAuth for a call of LXM at AUD, as the account TOKEN signs in; returns as xrpc does."""
    return xrpc(pds, "com.atproto.server.getServiceAuth", params={"aud": aud, "lxm": lxm}, token=token)


def must(result, what):
    """The payload of an xrpc result, or fail naming WHAT on a non-2xx."""
    status, payload, _ = result
    if not 200 <= status < 300:
        fail(f"{what}: HTTP {status} {str(payload)[:400]}")
    return payload


def tid():
    """A fresh record key: microseconds since the epoch and a random clock id, base32-sortable."""
    value = (int(time.time() * 1_000_000) << 10) | random.randrange(1024)
    return "".join(TID_ALPHABET[(value >> (5 * i)) & 31] for i in reversed(range(13)))


def meters(a, b):
    """Great-circle distance between two (lat, lng) points, in meters."""
    lat1, lat2 = math.radians(a[0]), math.radians(b[0])
    dlat, dlng = lat2 - lat1, math.radians(b[1] - a[1])
    h = math.sin(dlat / 2) ** 2 + math.cos(lat1) * math.cos(lat2) * math.sin(dlng / 2) ** 2
    return 2 * 6_371_000 * math.asin(math.sqrt(h))


def gpx_points(path):
    """A GPX file's track points as (lat, lng) pairs, in order."""
    return [(float(p.get("lat")), float(p.get("lon"))) for p in ET.parse(path).iter() if p.tag.rsplit("}", 1)[-1] == "trkpt"]
