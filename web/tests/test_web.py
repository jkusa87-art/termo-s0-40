"""Wersja przeglądarkowa: temperatury porównane z wzorcem ht301_hacklib (Python) i obsługa strony w Chromium.
Klatki są sztuczne - to nie jest test kamery ani kalibracji."""
import functools, http.server, math, os, pathlib, struct, sys, tempfile, threading, unittest
import numpy as np
from playwright.sync_api import sync_playwright

WEB = pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0, str(WEB.parent / "python" / "ht301_hacklib-master"))
import ht301_hacklib

SHOTS = os.environ.get("TERMO_SHOTS")


def make_raw(w=256, h=192, emiss=0.98, dist=1):
    a = np.zeros(w * (h + 4), dtype="<u2")
    y, x = np.mgrid[0:h, 0:w]
    a[:w * h] = (3600 + 700 * np.exp(-((x - w * .3) ** 2 + (y - h * .4) ** 2) / (w * 4)) + x // 2).astype(int).ravel()
    n = w * h
    base = n + w * (3 if w >= 384 else 1)
    user = base + 127
    def f32(i, v): a[i:i + 2] = np.frombuffer(struct.pack("<f", v), "<u2")
    a[base:base + 3] = 4000, 2982, 2991
    for i, v in zip(range(base + 3, base + 13, 2), (0.01, 2, 0.00001, 0.0002, 0.05)): f32(i, v)
    a[n + 1] = {256: 8617, 240: 7800, 384: 7800, 640: 6867}[w] - 150
    for i, v in zip(range(user, user + 10, 2), (0.2, 24, 23, 0.45, emiss)): f32(i, v)
    a[user + 10] = dist
    return a


def reference(a, w, h, high=False):
    cam = object.__new__(ht301_hacklib.Camera)
    for k, v in {"width": w, "height": h, "ZEROC": 273.15, "range": 120, "fourLinePara": w * h, "distance_multiplier": 1.0,
                 "offset_temp_shutter": 0.0, "offset_temp_fpa": 0.0, "cal_00_offset": 390.0, "cal_00_fpamul": 7.05,
                 "correction_coefficient_m": 1.17 if high else 1, "correction_coefficient_b": -40.9 if high else 0}.items():
        setattr(cam, k, v)
    cam.init_parameters()
    cam.userArea = cam.amountPixels + 127
    cam.frame_raw_u16 = a
    with np.errstate(all="ignore"):
        _, lut = cam.info()
    return lut[a[:w * h] & 0x3FFF].astype(np.float32)


class Quiet(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *args): pass


class WebTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(Quiet, directory=str(WEB)))
        threading.Thread(target=cls.server.serve_forever, daemon=True).start()
        cls.pw = sync_playwright().start()
        cls.browser = cls.pw.chromium.launch()
        cls.tmp = pathlib.Path(tempfile.mkdtemp())

    @classmethod
    def tearDownClass(cls):
        cls.browser.close(); cls.pw.stop(); cls.server.shutdown()

    def page(self, lang="pl", w=1200, h=760, **kw):
        ctx = self.browser.new_context(locale=lang, viewport={"width": w, "height": h}, **kw)
        ctx.route(lambda u: not u.startswith("http://127.0.0.1"), lambda r: r.abort())
        p = ctx.new_page()
        self.errors = []
        p.on("pageerror", lambda e: self.errors.append(str(e)))
        p.goto(f"http://127.0.0.1:{self.server.server_port}/")
        self.addCleanup(ctx.close)
        return p

    def shot(self, p, name):
        if SHOTS: p.screenshot(path=os.path.join(SHOTS, f"web_{name}.png"))

    def files(self, high=False, info=True, floats=True):
        a = make_raw(); t = reference(a, 256, 192, high)
        a.tofile(self.tmp / "termo_1.raw"); t.astype("<f4").tofile(self.tmp / "termo_1_C.f32")
        (self.tmp / "termo_1.txt").write_text("kamera=S0-40 szer=256 wys=196 min=1 max=2 emis=0.980 " +
            (f"zakresM={1.17 if high else 1:.3f} zakresB={-40.9 if high else 0:.3f} " if info else "") + "obrot=180\n", encoding="utf-8")
        names = ["termo_1.raw", "termo_1.txt"] + (["termo_1_C.f32"] if floats else [])
        return t, [str(self.tmp / n) for n in names]

    def test_temperatures_match_reference(self):
        p = self.page()
        for w, h in ((256, 192), (240, 180), (384, 288), (640, 512)):
            for emiss, dist, high in ((0.98, 1, False), (0.6, 40, False), (0.95, 5, True)):
                a = make_raw(w, h, emiss, dist); want = reference(a, w, h, high)
                self.assertTrue(np.isfinite(want).all())
                got = p.evaluate("""([b, high]) => { const u = Uint16Array.from(b);
                    return Array.from(TermoCore.decode(u.buffer, {range: TermoCore.RANGE[high ? 'high' : 'normal']}).t); }""", [a.tolist(), high])
                self.assertLess(np.abs(np.array(got) - want).max(), 0.02, (w, emiss, high))

    def test_open_measure_and_fullscreen(self):
        p = self.page()
        want, files = self.files()
        self.assertTrue(p.locator("#snapshot").is_disabled())
        self.shot(p, "start")
        p.set_input_files("#file", files)
        p.wait_for_selector("#view:not([hidden])")
        status = p.inner_text("#status")
        for v in (want.min(), want.max(), want.mean()): self.assertIn(f"{v:.1f}".replace(".", ","), status)
        self.assertIn("S0-40", status)
        self.assertIn("180°", p.inner_text("#rotate"))
        p.click("#rotate"); p.click("#rotate")
        box = p.locator("#view").bounding_box()
        p.click("#area")
        p.mouse.move(box["x"] + 200, box["y"] + 200); p.mouse.down(); p.mouse.move(box["x"] + 420, box["y"] + 330); p.mouse.up()
        self.shot(p, "pomiar")
        with p.expect_download() as d: p.click("#snapshot")
        self.assertEqual(d.value.suggested_filename, "termo_1.png")
        if SHOTS: d.value.save_as(os.path.join(SHOTS, "web_zrzut.png"))
        before = p.inner_text("#status")
        p.select_option("#emis", "0.5")
        self.assertNotEqual(before, p.inner_text("#status")); self.assertIn("ε 0.50", p.inner_text("#status"))
        p.click("#fullscreen"); p.wait_for_timeout(500)
        self.shot(p, "pelny")
        view = p.evaluate("[document.querySelector('#view').clientWidth, innerWidth, document.querySelector('#view').clientHeight, innerHeight]")
        self.assertEqual(view[0], view[1]); self.assertEqual(view[2], view[3])
        p.click("#exit"); p.wait_for_timeout(300)
        self.assertFalse(p.evaluate("document.documentElement.classList.contains('full') || !!document.fullscreenElement"))
        self.assertTrue(p.locator("#paker-ad").is_visible())
        self.assertEqual(self.errors, [])

    def test_high_range_is_detected_without_description(self):
        p = self.page("en")
        want, files = self.files(high=True, info=False)
        p.set_input_files("#file", files)
        p.wait_for_selector("#view:not([hidden])")
        self.assertIn("High range", p.inner_text("#status")); self.assertIn(f"max {want.max():.1f}", p.inner_text("#status"))

    def test_single_file_from_phone(self):
        p = self.page()
        a = make_raw(); want = reference(a, 256, 192, True)
        f = self.tmp / "termo_2.termo"
        f.write_bytes(a.tobytes() + b"\nTERMO1\nkamera=S0-40 szer=256 wys=196 zakresM=1.170 zakresB=-40.900 obrot=90\n")
        p.set_input_files("#file", str(f)); p.wait_for_selector("#view:not([hidden])")
        status = p.inner_text("#status")
        self.assertIn(f"max {want.max():.1f}".replace(".", ","), status); self.assertIn("S0-40", status); self.assertIn("Wysoki", status)
        self.assertIn("90°", p.inner_text("#rotate"))

    def test_bad_files(self):
        p = self.page()
        bad = self.tmp / "x.raw"; bad.write_bytes(b"123")
        p.set_input_files("#file", str(bad)); p.wait_for_selector("#status.bad")
        zero = self.tmp / "zero.raw"; zero.write_bytes(bytes(256 * 196 * 2))
        p.set_input_files("#file", str(zero)); p.wait_for_function("document.querySelector('#status').textContent.includes('klatka')")
        self.assertFalse(p.locator("#view").is_visible())

    def test_languages_and_phone(self):
        for lang in "pl en zh de fr es it pt nl cs sk uk ru tr".split():
            p = self.page(lang, 360, 740, has_touch=True)
            self.assertEqual(p.evaluate("document.documentElement.lang"), lang)
            p.click("#demo")
            wide = p.evaluate("[document.documentElement.scrollWidth, innerWidth]")
            self.assertLessEqual(*wide, lang)
            side, status = p.locator("#side").bounding_box(), p.locator("#status").bounding_box()
            self.assertGreaterEqual(status["y"], side["y"] + side["height"] - 1, lang)
            for e in p.locator("[data-t]").all(): self.assertTrue(e.text_content().strip())
            if lang in ("pl", "de"): self.shot(p, "telefon_" + lang)
            self.assertEqual(self.errors, [])


if __name__ == "__main__":
    unittest.main()
