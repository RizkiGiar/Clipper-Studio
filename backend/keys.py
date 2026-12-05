"""API key disimpan di Keychain (macOS) / Credential Manager (Windows) via keyring,
tidak pernah di DB atau file teks."""
import json
import os
from pathlib import Path

import keyring

from config import WEB

SERVICE = "ClipperStudio"
# Mode web: key disimpan di memori, atau di file JSON (izin 600) kalau CLIPPERSTUDIO_KEYS_FILE di-set
# (dipakai di HP lewat Termux supaya key tidak hilang saat app ditutup).
_KEYS_FILE = os.environ.get("CLIPPERSTUDIO_KEYS_FILE", "").strip()


def _load_web_keys() -> dict:
    if not _KEYS_FILE:
        return {}
    try:
        data = json.loads(Path(_KEYS_FILE).read_text("utf-8"))
        return {k: v for k, v in data.items() if isinstance(k, str) and isinstance(v, str)}
    except (OSError, ValueError, AttributeError):
        return {}


def _save_web_keys() -> None:
    if not _KEYS_FILE:
        return
    path = Path(_KEYS_FILE)
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(".tmp")
    fd = os.open(tmp, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, "w", encoding="utf-8") as f:
        json.dump(_web_keys, f)
    os.replace(tmp, path)


_web_keys = _load_web_keys() if WEB else {}


def get(provider: str):
    if WEB:
        return _web_keys.get(provider) or os.environ.get(f"CLIPPERSTUDIO_{provider.upper()}_API_KEY")
    try:
        return keyring.get_password(SERVICE, provider)
    except Exception:  # noqa: BLE001
        return None


def set_(provider: str, key: str):
    key = (key or "").strip()
    if WEB:
        if key:
            _web_keys[provider] = key
        else:
            _web_keys.pop(provider, None)
        _save_web_keys()
        return
    if key:
        keyring.set_password(SERVICE, provider, key)
    else:
        try:
            keyring.delete_password(SERVICE, provider)
        except Exception:  # noqa: BLE001
            pass


def status(providers) -> dict:
    return {p: bool(get(p)) for p in providers}
