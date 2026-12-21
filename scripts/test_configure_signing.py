import os
from pathlib import Path
import tempfile
import unittest
from configure_signing import configure, property_value, select


class SigningSelectionTests(unittest.TestCase):
    def setUp(self):
        self.termo = {"TERMO_KEYSTORE_BASE64": "dGVybW8=", "TERMO_KEYSTORE_PASSWORD": "fake-termo-password"}
        self.android = {"ANDROID_KEYSTORE_BASE64": "YW5kcm9pZA==", "ANDROID_KEYSTORE_PASSWORD": "fake-android-password"}

    def test_prefers_dedicated(self):
        chosen = select(self.termo | self.android | {"ANDROID_KEY_ALIAS": "ignored", "ANDROID_KEY_PASSWORD": "ignored"})
        self.assertEqual(chosen, ("TERMO", "dGVybW8=", "fake-termo-password", "termo", "fake-termo-password"))

    def test_repo_fallback(self):
        chosen = select(self.android | {"ANDROID_KEY_ALIAS": "another", "ANDROID_KEY_PASSWORD": "another-pw"})
        self.assertEqual(chosen, ("ANDROID", "YW5kcm9pZA==", "fake-android-password", "another", "another-pw"))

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

    def test_private_files_and_defaults(self):
        with tempfile.TemporaryDirectory() as root:
            self.assertEqual(configure(self.android, root, root), "ANDROID")
            key = Path(root) / "termo.jks"
            props = Path(root) / "keystore.properties"
            self.assertEqual(key.read_bytes(), b"android")
            self.assertIn("keyAlias=termo\n", props.read_text())
            self.assertIn("keyPassword=fake-android-password\n", props.read_text())
            if os.name == "posix":
                self.assertEqual(key.stat().st_mode & 0o777, 0o600)
                self.assertEqual(props.stat().st_mode & 0o777, 0o600)
            with self.assertRaises(ValueError):
                configure(self.android, root, root)
            self.assertEqual(key.read_bytes(), b"android")

    def test_invalid_key_fails_without_writes(self):
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaises(ValueError):
                configure(self.android | {"ANDROID_KEYSTORE_BASE64": "!"}, root, root)
            self.assertEqual(list(Path(root).iterdir()), [])

    def test_properties_escape(self):
        self.assertEqual(property_value(" a\\b\nż"), r"\ a\\b\u000a\u017c")


if __name__ == "__main__":
    unittest.main()
