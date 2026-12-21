"""Configure release signing from exactly one complete GitHub secret family.

The output files are runner-local and never uploaded. No credential values are
printed, passed as command-line arguments, or shared between secret families.
"""
from pathlib import Path
import base64
import os
import sys


def select(env):
    for family in ("TERMO", "ANDROID"):
        values = {key: env.get(f"{family}_{key}", "") for key in
                  ("KEYSTORE_BASE64", "KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD")}
        if not any(values.values()):
            continue
        if not values["KEYSTORE_BASE64"] or not values["KEYSTORE_PASSWORD"]:
            raise ValueError(f"{family}: incomplete key/password pair; refusing to mix secret families")
        return family, values["KEYSTORE_BASE64"], values["KEYSTORE_PASSWORD"], values["KEY_ALIAS"] or "termo", values["KEY_PASSWORD"] or values["KEYSTORE_PASSWORD"]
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


def configure(env, runner_dir, project_dir):
    chosen = select(env)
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
    props = {
        "storeFile": str(key_path.resolve()),
        "storePassword": pwd,
        "keyAlias": alias,
        "keyPassword": key_pwd,
    }
    # Exclusive creation prevents accidentally using or overwriting another key.
    def write_private(path, data):
        fd = os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        with os.fdopen(fd, "wb") as target:
            target.write(data)
    wrote_key = False
    try:
        write_private(key_path, blob)
        wrote_key = True
        write_private(props_path, "".join(f"{k}={property_value(v)}\n" for k, v in props.items()).encode("ascii"))
    except OSError:
        if wrote_key:
            key_path.unlink(missing_ok=True)
        raise ValueError("Could not create private runner-local signing files") from None
    return family


def main():
    try:
        family = configure(os.environ, os.environ["RUNNER_TEMP"], "android")
    except (ValueError, KeyError) as e:
        print(f"Signing configuration rejected: {e}", file=sys.stderr)
        return 1
    print(f"Selected {family} signing credential family; certificate verification required." if family else
          "No signing credentials configured; non-release debug build only.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
