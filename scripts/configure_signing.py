"""Configure release signing from exactly one complete GitHub secret family.

The output files are runner-local and never uploaded. No credential values are
printed, passed as command-line arguments, or shared between secret families.
"""
from pathlib import Path
import base64
import os
import sys
import subprocess

# Reviewed digest of the sole production signer of the released v0.5 APK.
# The workflow independently compares the old/new APK certificates after signing.
STABLE_CERT_SHA256 = "cb649f6e1c8bfdcec6bfd9d893ef2563702230101debc2afe06c2ad94ce4b88e"
# Production signer of QR by Paker 1.1.12; independently verified in CI.
PAKER_CERT_SHA256 = "41cfeca5c189ed0f0ecea3f90f7b012234dab2f45ddd4f7878f026061ae8f03e"


def select(env, profile="legacy"):
    families = {"legacy": ("TERMO", "ANDROID"), "paker-migration": ("ANDROID",)}
    if profile not in families:
        raise ValueError("Unknown signing identity")
    for family in families[profile]:
        values = {key: env.get(f"{family}_{key}", "") for key in
                  ("KEYSTORE_BASE64", "KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD")}
        if not any(values.values()):
            continue
        if not values["KEYSTORE_BASE64"] or not values["KEYSTORE_PASSWORD"]:
            raise ValueError(f"{family}: incomplete key/password pair; refusing to mix secret families")
        return family, values["KEYSTORE_BASE64"], values["KEYSTORE_PASSWORD"], values["KEY_ALIAS"], values["KEY_PASSWORD"] or values["KEYSTORE_PASSWORD"]
    return None


def property_value(v):
    # Java Properties.load(InputStream) expects ISO-8859-1 plus escapes.
    out = []
    for c in v:
        if c in (" ", "\\", ":", "=", "#", "!"):
            out.append("\\" + c)
        elif ord(c) < 32 or ord(c) > 126:
            units = c.encode("utf-16-be")
            out.extend("\\u" + units[i:i+2].hex() for i in range(0, len(units), 2))
        else:
            out.append(c)
    return "".join(out)


def find_matching_alias(key_path, pwd, specified, key_pwd, expected):
    # The helper receives secrets only in its environment, never command arguments.
    java_env = {key: os.environ[key] for key in ("PATH", "JAVA_HOME", "HOME", "LANG", "SYSTEMROOT")
                if key in os.environ}
    java_env.update(LOCAL_STORE_PASSWORD=pwd, LOCAL_KEY_PASSWORD=key_pwd,
                    LOCAL_REQUESTED_ALIAS=specified)
    try:
        result = subprocess.run(
            ["java", str(Path(__file__).with_name("ResolveSigningAlias.java").resolve()),
             str(key_path.resolve()), expected], env=java_env,
            stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=60, check=False)
    except (OSError, subprocess.TimeoutExpired):
        raise ValueError("Could not run private signing certificate lookup") from None
    errors = {
        2: "Keystore could not be opened; check original key file and store password",
        3: "No private signing entry with the required production certificate (or explicit alias mismatch)",
        4: "Multiple matching signing entries; specify the alias in the selected credential family",
        5: "Matching signing entry could not be unlocked; check key password in the selected family",
    }
    if result.returncode:
        raise ValueError(errors.get(result.returncode, "Private signing certificate lookup failed"))
    try:
        alias = base64.b64decode(result.stdout, validate=True).decode("utf-8")
        if not alias:
            raise ValueError()
        return alias
    except (ValueError, UnicodeError):
        raise ValueError("Private signing certificate lookup returned an invalid alias") from None


def configure(env, runner_dir, project_dir, expected=None, profile="legacy"):
    if profile not in ("legacy", "paker-migration"):
        raise ValueError("Unknown signing identity")
    if expected is None:
        expected = STABLE_CERT_SHA256 if profile == "legacy" else PAKER_CERT_SHA256
    if profile == "paker-migration" and expected == STABLE_CERT_SHA256:
        raise ValueError("Migration profile cannot use the legacy certificate")
    chosen = select(env, profile)
    if chosen is None:
        if env.get("REQUIRE_RELEASE_SIGNING") == "true":
            raise ValueError("No complete production signing credential family is configured for a release")
        return None
    family, encoded, pwd, alias, key_pwd = chosen
    try:
        blob = base64.b64decode("".join(encoded.split()), validate=True)
        if not blob:
            raise ValueError()
    except (ValueError, TypeError):
        raise ValueError(f"{family}: encoded keystore is empty or invalid Base64") from None
    key_path = Path(runner_dir) / "termo.jks"
    props_path = Path(project_dir) / "keystore.properties"
    # Exclusive creation prevents accidentally using or overwriting another key.
    def write_private(path, data):
        fd = os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        with os.fdopen(fd, "wb") as target:
            target.write(data)
    wrote_key = False
    try:
        write_private(key_path, blob)
        wrote_key = True
        alias = find_matching_alias(key_path, pwd, alias, key_pwd, expected)
        props = {"storeFile": str(key_path.resolve()), "storePassword": pwd,
                 "keyAlias": alias, "keyPassword": key_pwd}
        write_private(props_path, "".join(f"{k}={property_value(v)}\n" for k, v in props.items()).encode("ascii"))
    except (OSError, ValueError) as error:
        if wrote_key:
            key_path.unlink(missing_ok=True)
        if isinstance(error, ValueError):
            raise
        raise ValueError("Could not create private runner-local signing files") from None
    return family


def main():
    try:
        family = configure(os.environ, os.environ["RUNNER_TEMP"], "android",
                           profile=os.environ.get("SIGNING_PROFILE", "legacy"))
    except (ValueError, KeyError) as e:
        print(f"Signing configuration rejected: {e}", file=sys.stderr)
        return 1
    print(f"Selected {family} signing credential family; matching pinned production certificate and unlocked private entry confirmed (APK certificate verification still required)." if family else
          "No signing credentials configured; non-release debug build only.")
    return 0


if __name__ == "__main__":
    sys.exit(main())

