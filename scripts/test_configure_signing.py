import base64
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from configure_signing import configure, property_value, select, STABLE_CERT_SHA256


class SigningSelectionTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.fixture = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.fixture.cleanup)
        root = Path(cls.fixture.name)
        store = root / "synthetic.p12"
        cls.pwd = "fake-store-password"
        for alias in ("not-termo", "other-entry"):
            subprocess.run(["keytool", "-genkeypair", "-alias", alias, "-dname", "CN=Synthetic tests",
                            "-keyalg", "RSA", "-keysize", "2048", "-validity", "1",
                            "-storetype", "PKCS12", "-keystore", str(store),
                            "-storepass", cls.pwd, "-keypass", cls.pwd],
                           capture_output=True, check=True)
        certificate = subprocess.run(["keytool", "-exportcert", "-alias", "not-termo",
                                      "-keystore", str(store), "-storepass", cls.pwd],
                                     capture_output=True, check=True).stdout
        cls.digest = hashlib.sha256(certificate).hexdigest()
        cls.blob = store.read_bytes()
        cls.android = {"ANDROID_KEYSTORE_BASE64": base64.b64encode(cls.blob).decode(),
                       "ANDROID_KEYSTORE_PASSWORD": cls.pwd}
        trust = root / "trusted.p12"
        cert_file = root / "fixture.der"
        cert_file.write_bytes(certificate)
        subprocess.run(["keytool", "-importcert", "-noprompt", "-alias", "trusted-only",
                        "-file", str(cert_file), "-keystore", str(trust), "-storetype", "PKCS12",
                        "-storepass", cls.pwd], capture_output=True, check=True)
        cls.trusted = cls.android | {"ANDROID_KEYSTORE_BASE64": base64.b64encode(trust.read_bytes()).decode()}

    def setUp(self):
        self.termo = {"TERMO_KEYSTORE_BASE64": "dGVybW8=", "TERMO_KEYSTORE_PASSWORD": "fake-termo-password"}

    def test_prefers_dedicated(self):
        chosen = select(self.termo | self.android | {"ANDROID_KEY_ALIAS": "ignored", "ANDROID_KEY_PASSWORD": "ignored"})
        self.assertEqual(chosen, ("TERMO", "dGVybW8=", "fake-termo-password", "", "fake-termo-password"))

    def test_repo_fallback(self):
        chosen = select(self.android | {"ANDROID_KEY_ALIAS": "another", "ANDROID_KEY_PASSWORD": "another-pw"})
        self.assertEqual(chosen, ("ANDROID", self.android["ANDROID_KEYSTORE_BASE64"], self.pwd, "another", "another-pw"))

    def test_partial_never_mixed(self):
        for env in (
            {"TERMO_KEYSTORE_BASE64": "dGVybW8=", "ANDROID_KEYSTORE_PASSWORD": "fake"},
            {"TERMO_KEYSTORE_PASSWORD": "fake"} | self.android,
            {"ANDROID_KEYSTORE_BASE64": "YW5kcm9pZA=="},
            {"TERMO_KEY_ALIAS": "orphan"} | self.android,
        ):
            with self.subTest(env=env), self.assertRaises(ValueError):
                select(env)

    def test_release_missing_fails_nonrelease_debug_allowed(self):
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaises(ValueError):
                configure({"REQUIRE_RELEASE_SIGNING": "true"}, root, root)
            self.assertIsNone(configure({}, root, root))
            self.assertEqual(list(Path(root).iterdir()), [])

    def test_private_files_and_auto_select_matching_certificate(self):
        with tempfile.TemporaryDirectory() as root:
            self.assertEqual(configure(self.android, root, root, self.digest), "ANDROID")
            key = Path(root) / "termo.jks"
            props = Path(root) / "keystore.properties"
            self.assertEqual(key.read_bytes(), self.blob)
            self.assertIn("keyAlias=not-termo\n", props.read_text())
            self.assertIn("keyPassword=" + self.pwd + "\n", props.read_text())
            if os.name == "posix":
                self.assertEqual(key.stat().st_mode & 0o777, 0o600)
                self.assertEqual(props.stat().st_mode & 0o777, 0o600)
            with self.assertRaises(ValueError):
                configure(self.android, root, root, self.digest)
            self.assertEqual(key.read_bytes(), self.blob)

    def test_explicit_alias_is_checked(self):
        with tempfile.TemporaryDirectory() as root:
            self.assertEqual(configure(self.android | {"ANDROID_KEY_ALIAS": "not-termo"}, root, root, self.digest), "ANDROID")

    def test_wrong_cert_alias_password_or_trusted_only_rejected(self):
        for env, cert, error in (
            (self.android, "0" * 64, "No private signing entry"),
            (self.android | {"ANDROID_KEY_ALIAS": "other-entry"}, self.digest, "explicit alias mismatch"),
            (self.android | {"ANDROID_KEYSTORE_PASSWORD": "wrong-store-pass"}, self.digest, "could not be opened"),
            (self.android | {"ANDROID_KEY_PASSWORD": "wrong-key-pass"}, self.digest, "could not be unlocked"),
            (self.trusted, self.digest, "No private signing entry"),
        ):
            with tempfile.TemporaryDirectory() as root, self.subTest(error=error):
                with self.assertRaisesRegex(ValueError, error):
                    configure(env, root, root, cert)
                self.assertEqual(list(Path(root).iterdir()), [])

    def test_invalid_key_fails_without_writes(self):
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaises(ValueError):
                configure(self.android | {"ANDROID_KEYSTORE_BASE64": "!"}, root, root)
            self.assertEqual(list(Path(root).iterdir()), [])

    def test_migration_uses_only_common_android_credentials(self):
        self.assertEqual(select(self.termo | self.android, "paker-migration")[0], "ANDROID")
        self.assertIsNone(select(self.termo, "paker-migration"))
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaises(ValueError):
                configure(self.termo | {"REQUIRE_RELEASE_SIGNING": "true"}, root, root,
                          profile="paker-migration")
            self.assertEqual(list(Path(root).iterdir()), [])
            self.assertEqual(configure(self.termo | self.android, root, root, self.digest,
                                       profile="paker-migration"), "ANDROID")

    def test_migration_cannot_sign_with_legacy_certificate(self):
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaisesRegex(ValueError, "legacy certificate"):
                configure(self.android, root, root, STABLE_CERT_SHA256, "paker-migration")
            self.assertEqual(list(Path(root).iterdir()), [])
        with self.assertRaisesRegex(ValueError, "Unknown"):
            select({}, "invalid")

    def test_properties_escape(self):
        self.assertEqual(property_value(" a\\b\nż"), r"\ a\\b\u000a\u017c")


if __name__ == "__main__":
    unittest.main()

