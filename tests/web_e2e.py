#!/usr/bin/env python3
"""Smoke test UI web lewat WebDriver Firefox (geckodriver).

Dijalankan di CI setelah server statis dan geckodriver aktif:
  TANIKU_E2E_URL=http://127.0.0.1:8765/ \
  TANIKU_WEBDRIVER=http://127.0.0.1:4444 \
  python3 tests/web_e2e.py
"""
import json
import os
import sys
import time
import urllib.request

BASE_URL = os.environ.get("TANIKU_E2E_URL", "http://127.0.0.1:8765/")
DRIVER = os.environ.get("TANIKU_WEBDRIVER", "http://127.0.0.1:4444")


def request(method, path, payload=None):
    body = None if payload is None else json.dumps(payload).encode()
    req = urllib.request.Request(DRIVER + path, data=body, method=method)
    if body is not None:
        req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, timeout=60) as response:
        raw = response.read()
    value = json.loads(raw).get("value")
    if isinstance(value, dict) and value.get("error"):
        raise RuntimeError(value["error"])
    return value


def js(session, script):
    return request(
        "POST",
        f"/session/{session}/execute/sync",
        {"script": script, "args": []},
    )


def wait_js(session, condition, timeout=10):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if js(session, f"return !!({condition});"):
            return True
        time.sleep(0.25)
    raise AssertionError("Timeout menunggu: " + condition)


def main():
    session = request(
        "POST",
        "/session",
        {
            "capabilities": {
                "alwaysMatch": {
                    "browserName": "firefox",
                    "moz:firefoxOptions": {"args": ["-headless"]},
                }
            }
        },
    )["sessionId"]
    checks = []
    try:
        request("POST", f"/session/{session}/url", {"url": BASE_URL})
        wait_js(session, "document.body && document.body.innerText.includes('Taniku')")

        js(
            session,
            """
            const btn = [...document.querySelectorAll('button')]
              .find(b => b.offsetParent !== null && b.innerText.trim() === 'Lanjutkan tanpa akun');
            if (btn) btn.click();
            return !!btn;
            """,
        )
        time.sleep(0.5)

        pages = js(
            session,
            "return [...document.querySelectorAll('.nav-item')].map(n => n.dataset.page);",
        )
        assert pages == ["home", "lahan", "aktivitas", "panen", "saprotan"], pages
        checks.append("nav 5 item")

        js(session, "document.querySelector('.nav-item[data-page=lahan]').click(); return true;")
        wait_js(session, "!document.getElementById('page-lahan').classList.contains('hidden')")
        active = js(
            session,
            "return [...document.querySelectorAll('.nav-item.active')].map(n => n.dataset.page);",
        )
        assert active == ["lahan"], active
        checks.append("pindah ke Lahan")

        js(session, "openThemeSheet(); return true;")
        wait_js(session, "document.body.innerText.includes('Tema & warna')")
        js(session, "pilihPalette('blue'); return true;")
        palette = js(session, "return document.documentElement.getAttribute('data-palette');")
        assert palette == "blue", palette
        checks.append("palet tema")

        request(
            "POST",
            f"/session/{session}/url",
            {"url": BASE_URL + "?reset=token-uji"},
        )
        wait_js(session, "document.body.innerText.includes('Ganti Kata Sandi')")
        text = js(session, "return document.body.innerText;")
        assert "Selamat datang di Taniku" not in text, "Dialog selamat datang menutupi reset"
        checks.append("tautan reset")

        for check in checks:
            print("PASS", check)
    finally:
        request("DELETE", f"/session/{session}")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print("FAIL", exc, file=sys.stderr)
        sys.exit(1)
