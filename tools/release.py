"""The version of the app people can download today, and what the website may say because of it."""
VERSION = "0.5"  # on Google Play, since 25 December 2026
# The APKs on GitHub are uploaded by hand and can be a version behind.
APK_VERSION = "0.4"


def since(version, new, old):
    """[new] once [version] of the app is out, [old] until then."""
    def key(v):
        return [int(n) for n in v.split(".")]
    return new if key(VERSION) >= key(version) else old
