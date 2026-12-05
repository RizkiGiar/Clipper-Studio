"""Bootstrap Clipper Studio di dalam APK: siapkan mesin lalu jalankan web.py di 127.0.0.1."""
import os
import sys
import threading
import traceback

_lock = threading.Lock()
_server = None
_error = ""

BINARIES = {"ffmpeg": "libffmpeg.so", "ffprobe": "libffprobe.so", "qjs": "libqjs.so"}


def _link_binaries(native_dir: str, bin_dir: str) -> None:
    os.makedirs(bin_dir, exist_ok=True)
    for name, lib in BINARIES.items():
        src = os.path.join(native_dir, lib)
        dst = os.path.join(bin_dir, name)
        if os.path.islink(dst) or os.path.exists(dst):
            if os.path.islink(dst) and os.readlink(dst) == src:
                continue
            os.remove(dst)
        os.symlink(src, dst)


def start(app_dir: str, native_dir: str, data_dir: str, output_dir: str, cache_dir: str, port: int = 8765) -> str:
    """Dipanggil dari EngineService. Mengembalikan "" kalau sukses, atau pesan error."""
    global _server, _error
    with _lock:
        if _server is not None:
            return _error
        try:
            engine = os.path.join(app_dir, "engine")
            _link_binaries(native_dir, os.path.join(engine, "bin"))
            for d in (data_dir, output_dir, cache_dir):
                os.makedirs(d, exist_ok=True)
            os.environ.update({
                "CLIPPERSTUDIO_ENGINE": engine,
                "CLIPPERSTUDIO_DATA": data_dir,
                "CLIPPERSTUDIO_OUTPUT": output_dir,
                "CLIPPERSTUDIO_KEYS_FILE": os.path.join(data_dir, "keys.json"),
                "CLIPPERSTUDIO_JS_RUNTIME": "quickjs",
                "CLIPPERSTUDIO_ANDROID": "1",
                "TMPDIR": cache_dir,
                "HOME": data_dir,
            })
            backend = os.path.join(app_dir, "backend")
            if backend not in sys.path:
                sys.path.insert(0, backend)

            import uvicorn
            import web

            config = uvicorn.Config(web.app, host="127.0.0.1", port=port, log_level="warning", access_log=False)
            _server = uvicorn.Server(config)
            threading.Thread(target=_server.run, name="clipperstudio-web", daemon=True).start()
            _error = ""
        except Exception:  # noqa: BLE001
            _error = traceback.format_exc()
            _server = None
            print(_error, file=sys.stderr)
        return _error
