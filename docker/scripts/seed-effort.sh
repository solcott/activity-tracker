#!/usr/bin/env bash
# Seeds a matchable activity for <name>.test without the app, for testing segment efforts and leaderboards locally
# (segments/segment-track, segments/segment-leaderboards). As the athlete it:
#   - ensures their `self` space (managed by the AppView, as the app makes it) and announces it to the AppView (notifySpace);
#   - turns segment matching on in actor.segmentPrefs, with --hide hiding them from leaderboards;
#   - writes a public feed.activity in their repo, on --date at 07:00 UTC;
#   - writes its feed.segmentTrack in `self`: the GPX's track points, timed as if covered at --speed m/s, with --exclude marking it
#     excluded from leaderboards.
# The AppView syncs `self` and matches the track against the segments it passes (see seed-segment.sh), once it has a signing key.
# Usage: docker/scripts/seed-effort.sh alice track.gpx [--speed 5] [--sport run] [--sub-sport eMountain] [--date 2026-10-20]
#        [--hide] [--exclude] [--pds http://localhost:2583] [--appview http://localhost:8081]
set -euo pipefail

gpx_path="$(cd "$(dirname "${2:?usage: seed-effort.sh <name> <gpx> [options]}")" && pwd)/$(basename "$2")"
cd "$(dirname "$0")/.."
# shellcheck source=lib.sh
source scripts/lib.sh

name=$1
shift 2
TEST_ACCOUNT_PASSWORD="$TEST_ACCOUNT_PASSWORD" python3 -I - "$name" "$gpx_path" "$@" <<'PY'
import argparse, json, os, sys, time, urllib.request

sys.path.insert(0, os.path.join(os.getcwd(), "scripts"))  # docker/scripts: the shell script runs from docker/
from atproto_local import fail, gpx_points, meters, must, tid, xrpc

parser = argparse.ArgumentParser(prog="seed-effort.sh")
parser.add_argument("name")
parser.add_argument("gpx")
parser.add_argument("--speed", type=float, default=5.0)
parser.add_argument("--sport", default="run")
parser.add_argument("--sub-sport")
parser.add_argument("--date", default=time.strftime("%Y-%m-%d", time.gmtime()))
parser.add_argument("--hide", action="store_true")
parser.add_argument("--exclude", action="store_true")
parser.add_argument("--pds", default="http://localhost:2583")
parser.add_argument("--appview", default="http://localhost:8081")
args = parser.parse_args()

NS = "app.activitytracker"
SPACE_TYPE = f"{NS}.space.athlete"

points = gpx_points(args.gpx)
if len(points) < 2:
    fail(f"only {len(points)} track points")

session = must(
    xrpc(args.pds, "com.atproto.server.createSession", "POST",
         body={"identifier": f"{args.name}.test", "password": os.environ["TEST_ACCOUNT_PASSWORD"]}),
    f"createSession as {args.name}.test",
)
did, token = session["did"], session["accessJwt"]
self_space = f"at:space/{did}/{SPACE_TYPE}/self"

# The AppView's service DID, as the app resolves it: the managing app of the space, and the audience of notifySpace.
with urllib.request.urlopen(f"{args.appview}/.well-known/did.json", timeout=10) as resp:
    appview_did = json.loads(resp.read())["id"]

policy = {"$type": "com.atproto.managedspace.policy", "managingApp": f"{appview_did}#activitytracker_space"}
status, payload, _ = xrpc(args.pds, "com.atproto.space.createSpace", "POST", token=token, body={
    "spaceType": SPACE_TYPE, "skey": "self", "policy": policy,
})
if isinstance(payload, dict) and payload.get("error") == "SpaceAlreadyExists":
    # A tunnel restart changes the AppView's DID: point an existing space at the current one, as the app does.
    must(xrpc(args.pds, "com.atproto.space.updateSpace", "POST", token=token,
              body={"space": self_space, "policy": policy}), "updateSpace")
elif not 200 <= status < 300:
    fail(f"createSpace: HTTP {status} {payload}")

notify = f"{NS}.space.notifySpace"
service = must(xrpc(args.pds, "com.atproto.server.getServiceAuth", params={"aud": appview_did, "lxm": notify}, token=token), "getServiceAuth")
must(xrpc(args.appview, notify, "POST", body={"space": self_space}, token=service["token"]), "notifySpace")


def put_space(collection, rkey, record):
    must(xrpc(args.pds, "com.atproto.space.putRecord", "POST", token=token, body={
        "space": self_space, "repo": did, "collection": collection, "rkey": rkey,
        "record": {"$type": collection, **record}, "validate": False,
    }), f"space putRecord {collection}")


now = time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())
prefs = {"matching": True, "updatedAt": now}
if args.hide:
    prefs["hideFromLeaderboards"] = True
put_space(f"{NS}.actor.segmentPrefs", "self", prefs)

# The track timed at a steady speed: seconds from its first point.
distance = [0.0]
for a, b in zip(points, points[1:]):
    distance.append(distance[-1] + meters(a, b))
elapsed = max(1, round(distance[-1] / args.speed))
rkey = tid()
activity_uri = f"at://{did}/{NS}.feed.activity/{rkey}"
activity = {
    "$type": f"{NS}.feed.activity", "sport": args.sport, "startedAt": f"{args.date}T07:00:00Z", "utcOffset": 0,
    "elapsedTime": elapsed, "distance": round(distance[-1]), "createdAt": now,
}
if args.sub_sport:
    activity["subSport"] = args.sub_sport
must(xrpc(args.pds, "com.atproto.repo.putRecord", "POST", token=token, body={
    "repo": did, "collection": f"{NS}.feed.activity", "rkey": rkey, "record": activity, "validate": False,
}), "putRecord feed.activity")

data = {"pieces": [{
    "lat": [round(lat * 1e7) for lat, _ in points],
    "lng": [round(lng * 1e7) for _, lng in points],
    "t": [round(d / args.speed) for d in distance],
}]}
blob = must(xrpc(args.pds, "com.atproto.repo.uploadBlob", "POST", raw=json.dumps(data).encode(), content_type="application/json", token=token), "uploadBlob")["blob"]
track = {"activity": activity_uri, "data": blob, "createdAt": now}
if args.exclude:
    track["excludeFromLeaderboards"] = True
put_space(f"{NS}.feed.segmentTrack", rkey, track)
print(f"ok   {activity_uri} ({distance[-1]:.0f} m in {elapsed} s)")
PY
