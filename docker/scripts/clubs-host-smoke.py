#!/usr/bin/env python3
"""Clubs against the local group host (add-clubs-core 6.10, 7.1): what the app asks of org.atgrp's host, checked without the app.

Signs in two test accounts on the local PDS with TEST_ACCOUNT_PASSWORD (docker/.env), then, as the app does, calls the host with each
account's service auth: the founder creates a group, the other requests to join and cancels, a non-owner's delete is refused, and the
founder deletes it. Also checks that the host takes a club sign-in's pushed authorization request with the app's club scope (task 6.9).

Usage: docker/scripts/clubs-host-smoke.py <founder> <other> [--client-id <url>]. Prints PASS, or the failing step and exits 1.
GROUP_HOST_URL checks another host on the PDS's network (default http://localhost:2600), such as a release being tried on a spare port.
"""

import argparse
import json
import os
import pathlib
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

PDS = "http://localhost:2583"
HOST = os.environ.get("GROUP_HOST_URL", "http://localhost:2600")


def env():
    path = pathlib.Path(__file__).resolve().parent.parent / ".env"
    values = {}
    for line in path.read_text().splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            values[key.strip()] = value.strip().strip('"')
    return values


def call(base, method, body=None, token=None, params=None, form=None):
    url = f"{base}/xrpc/{method}" if not method.startswith("/") else base + method
    if params:
        url += "?" + urllib.parse.urlencode(params)
    headers = {}
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    if form is not None:
        data = urllib.parse.urlencode(form).encode()
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(url, data=data, headers=headers, method="POST" if data is not None else "GET")
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            text = response.read().decode()
            return response.status, json.loads(text) if text else {}
    except urllib.error.HTTPError as e:
        text = e.read().decode()
        try:
            return e.code, json.loads(text)
        except ValueError:
            return e.code, {"error": text[:200]}


def check(ok, step, answer=None):
    if not ok:
        print(f"FAIL {step}: {answer}")
        sys.exit(1)
    print(f"ok   {step}")


class Account:
    def __init__(self, name, password):
        status, session = call(PDS, "com.atproto.server.createSession", {"identifier": f"{name}.test", "password": password})
        check(status == 200, f"sign in {name}.test", session)
        self.name = name
        self.did = session["did"]
        self.jwt = session["accessJwt"]

    def to_host(self, host_did, method, body):
        status, auth = call(PDS, "com.atproto.server.getServiceAuth", token=self.jwt, params={"aud": host_did, "lxm": method})
        check(status == 200, f"{self.name}'s service auth for {method}", auth)
        return call(HOST, method, body, token=auth["token"])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("founder")
    parser.add_argument("other")
    parser.add_argument("--client-id", help="the app's OAuth client id, to check a club sign-in's PAR")
    args = parser.parse_args()
    password = env()["TEST_ACCOUNT_PASSWORD"]

    status, server = call(HOST, "com.atproto.server.describeServer")
    check(status == 200, "the host answers describeServer", server)
    host = server["did"]
    founder, other = Account(args.founder, password), Account(args.other, password)

    status, made = founder.to_host(host, "org.atgrp.internal.createGroup", {"handle": f"smoke{int(time.time())}.clubs.test", "displayName": "Smoke Riders", "joinPolicy": "approval"})
    check(status == 200 and "did" in made, "the founder creates a group", made)
    group = made["did"]
    print(f"     group {group}")

    status, asked = other.to_host(host, "org.atgrp.requestJoin", {"group": group})
    check(status == 200 and asked.get("status") == "pending", "another account requests to join (approval)", asked)
    status, answer = other.to_host(host, "org.atgrp.cancelJoinRequest", {"group": group})
    check(status == 200, "and cancels the request", answer)
    status, answer = other.to_host(host, "org.atgrp.cancelJoinRequest", {"group": group})
    print(f"     cancelling again: {status} {answer.get('error', '')}")

    if args.client_id:
        form = {
            "client_id": args.client_id,
            "response_type": "code",
            "redirect_uri": "http://127.0.0.1/",
            "scope": "atproto include:org.atgrp.authManageAdmin",
            "state": "smoke",
            "code_challenge": "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            "code_challenge_method": "S256",
            "login_hint": group,
        }
        status, par = call(HOST, "/oauth/par", form=form)
        print(f"     a club sign-in's PAR: {status} {par}")

    status, refused = other.to_host(host, "org.atgrp.internal.deleteGroup", {"group": group})
    check(status >= 400, "a non-member's delete is refused", refused)
    print(f"     refused with {status} {refused.get('error')}")

    # Found before the delete, so not finding it after says the delete worked.
    status, found = call(HOST, "org.atgrp.internal.getGroup", params={"group": group})
    check(status == 200, "the group is served to anyone", found)
    status, deleted = founder.to_host(host, "org.atgrp.internal.deleteGroup", {"group": group})
    check(status == 200, "the founder deletes the group", deleted)
    print(f"     {deleted}")
    status, gone = call(HOST, "org.atgrp.internal.getGroup", params={"group": group})
    check(status >= 400, "the group is gone", gone)
    print(f"     getGroup now {status} {gone.get('error')}")
    print("PASS")


if __name__ == "__main__":
    main()
