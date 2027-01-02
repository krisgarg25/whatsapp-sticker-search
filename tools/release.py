"""The version of the app people can download today, and what the website may say because of it."""
VERSION = "0.9"  # on Google Play
# The APKs on GitHub are uploaded by hand and can be a version behind.
APK_VERSION = "0.10"


def _key(version):
    return [int(n) for n in version.split(".")]


def since(version, new, old):
    """[new] once [version] of the app is on Google Play, [old] until then."""
    return new if _key(VERSION) >= _key(version) else old


def since_any(version, new, old):
    """[new] once [version] can be had anywhere: the privacy policy has to cover the APKs on GitHub too."""
    return new if max(_key(VERSION), _key(APK_VERSION)) >= _key(version) else old
