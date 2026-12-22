import hashlib
import hmac
import secrets
import threading
import time
import json
import mimetypes
import subprocess
import socket
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import quote, unquote, urlparse

from settings import MEDIA, PRIVATE, BIND, local_key

ROOT = MEDIA
CACHE = PRIVATE / 'media-cache'
GAMES_FILE = PRIVATE / 'games.json'
FFMPEG = Path(__file__).resolve().parent / "media-runtime" / "ffmpeg.exe"
FFPROBE = FFMPEG.with_name("ffprobe.exe")
PLAYBACK_CACHE = CACHE / "playback"
HOST, PORT = BIND, 8097
DISCOVERY_PORT = 8098
DISCOVERY_REQUEST = b"HOMEPLAY_DISCOVER_V1"
AUTH_KEY = local_key()
SESSION_TTL_SECONDS = 120
SESSIONS = {}
SESSIONS_LOCK = threading.Lock()
TRANSCODE_LOCK = threading.Lock()
EXTENSIONS = {".mp4", ".mkv", ".avi", ".mov", ".m4v", ".webm", ".ts", ".m2ts"}
ROOT.mkdir(parents=True, exist_ok=True)
CACHE.mkdir(parents=True, exist_ok=True)
PLAYBACK_CACHE.mkdir(parents=True, exist_ok=True)


def discovery_payload(request, host):
    try:
        command, nonce = request.decode("ascii").strip().split(" ", 1)
    except (UnicodeDecodeError, ValueError):
        return None
    if command != DISCOVERY_REQUEST.decode("ascii") or not nonce or len(nonce) > 128 or any(char.isspace() for char in nonce):
        return None
    signed = f"{nonce}|{host}|{PORT}".encode("utf-8")
    signature = hmac.new(AUTH_KEY.encode("ascii"), signed, hashlib.sha256).hexdigest()
    return json.dumps({"service": "HomePlay", "version": 1, "host": host, "port": PORT, "nonce": nonce, "signature": signature}, separators=(",", ":")).encode("utf-8")


def local_ip_for(peer_ip):
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect((peer_ip, 9))
        return probe.getsockname()[0]
    finally:
        probe.close()


def serve_discovery(stop_event=None):
    stop_event = stop_event or threading.Event()
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    sock.bind((HOST, DISCOVERY_PORT))
    sock.settimeout(1.0)
    print(f"HomePlay discovery listening on UDP {DISCOVERY_PORT}", flush=True)
    try:
        while not stop_event.is_set():
            try:
                request, address = sock.recvfrom(1024)
            except socket.timeout:
                continue
            except OSError as error:
                if stop_event.is_set():
                    break
                print(f"HomePlay discovery receive error: {error.__class__.__name__}", flush=True)
                time.sleep(0.1)
                continue
            try:
                payload = discovery_payload(request, local_ip_for(address[0]))
                if payload is not None:
                    sock.sendto(payload, address)
            except OSError as error:
                print(f"HomePlay discovery packet error: {error.__class__.__name__}", flush=True)
    finally:
        sock.close()


def compatible_media(path):
    stat = path.stat()
    key = hashlib.sha256(f"{path}:{stat.st_size}:{stat.st_mtime_ns}:android-tv-h264-v1".encode()).hexdigest()
    output = PLAYBACK_CACHE / f"{key}.mp4"
    try:
        probe = subprocess.run([str(FFPROBE), "-v", "quiet", "-print_format", "json", "-show_streams", "-show_format", str(path)], capture_output=True, text=True, timeout=30, creationflags=subprocess.CREATE_NO_WINDOW)
        data = json.loads(probe.stdout or "{}")
        video = next((s for s in data.get("streams", []) if s.get("codec_type") == "video"), {})
        audio = next((s for s in data.get("streams", []) if s.get("codec_type") == "audio"), None)
        direct = path.suffix.lower() in (".mp4", ".m4v") and video.get("codec_name") == "h264" and video.get("pix_fmt") == "yuv420p" and int(video.get("width", 0)) <= 1920 and int(video.get("height", 0)) <= 1080 and (audio is None or audio.get("codec_name") == "aac")
        if direct: return path, "direct"
    except (OSError, ValueError, StopIteration, subprocess.TimeoutExpired):
        pass
    if output.exists() and output.stat().st_size > 0: return output, "converted"
    with TRANSCODE_LOCK:
        if output.exists() and output.stat().st_size > 0: return output, "converted"
        part = output.with_suffix(".part.mp4")
        command = [str(FFMPEG), "-hide_banner", "-loglevel", "error", "-nostdin", "-y", "-i", str(path), "-map", "0:v:0", "-map", "0:a:0?", "-vf", "scale=w='min(1920,iw)':h='min(1080,ih)':force_original_aspect_ratio=decrease:force_divisible_by=2,format=yuv420p", "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-profile:v", "high", "-level:v", "4.1", "-c:a", "aac", "-b:a", "192k", "-ac", "2", "-ar", "48000", "-movflags", "+faststart", str(part)]
        result = subprocess.run(command, timeout=21600, creationflags=subprocess.CREATE_NO_WINDOW)
        if result.returncode != 0 or not part.exists(): raise RuntimeError("transcode_failed")
        part.replace(output)
    return output, "converted"


def thumbnail_for(path):
    stat = path.stat()
    key = hashlib.sha1(f"{path}:{stat.st_size}:{stat.st_mtime_ns}".encode()).hexdigest()
    thumb = CACHE / f"{key}.jpg"
    if thumb.exists(): return thumb
    for second in (60, 5, 1):
        try:
            result = subprocess.run([str(FFMPEG), "-hide_banner", "-loglevel", "error", "-y", "-ss", str(second), "-i", str(path), "-frames:v", "1", "-vf", "scale=640:-2", "-q:v", "3", str(thumb)], timeout=30, creationflags=subprocess.CREATE_NO_WINDOW)
        except (OSError, subprocess.TimeoutExpired): result = None
        if result and result.returncode == 0 and thumb.exists(): return thumb
    return None


def captions(video):
    rows=[]
    for sub in sorted(video.parent.iterdir()):
        if sub.suffix.lower() not in ('.srt','.vtt') or not sub.is_file() or not sub.resolve().is_relative_to(ROOT): continue
        stem=video.stem.casefold()
        if sub.stem.casefold()==stem or sub.stem.casefold().startswith(stem+'.'):
            rows.append({'label':sub.stem[len(video.stem):].strip('.') or 'Original','url':'/subtitle/'+quote(sub.relative_to(ROOT).as_posix(),safe='/')})
    return rows

def load_games():
    try:
        return [g for g in json.loads(GAMES_FILE.read_text(encoding="utf-8")) if Path(g.get("command", "")).is_file()]
    except (OSError, ValueError, TypeError): return []


class Handler(SimpleHTTPRequestHandler):
    def do_HEAD(self): self.send_error(405)
    server_version = "HomePlay/1.5"
    def log_message(self, fmt, *args): pass
    def send_json(self, payload, status=200):
        body = json.dumps(payload, ensure_ascii=False).encode()
        self.send_response(status); self.send_header("Content-Type", "application/json; charset=utf-8"); self.send_header("Content-Length", str(len(body))); self.send_header("Cache-Control", "no-store"); self.end_headers(); self.wfile.write(body)
    def bearer(self):
        header = self.headers.get("Authorization", "")
        return header[7:] if header.startswith("Bearer ") else ""
    def require_session(self):
        token = self.bearer(); now = time.monotonic()
        with SESSIONS_LOCK:
            for key in [key for key, session in SESSIONS.items() if session[0] <= now]: SESSIONS.pop(key, None)
            session = SESSIONS.get(token)
            valid = session is not None and session[1] == self.client_address[0]
        if not valid: self.send_json({"error": "unauthorized"}, 401)
        return valid
    def do_GET(self):
        route = urlparse(self.path).path
        if route == "/api/health": return self.send_json({"service":"HomePlay","version":"1.5.0","status":"ok"})
        if route in ("/api/library", "/api/games") and not self.require_session(): return
        if route == "/api/library":
            items=[]
            for path in sorted(ROOT.rglob("*"), key=lambda p: str(p).lower()):
                if path.is_file() and path.resolve().is_relative_to(ROOT) and path.suffix.lower() in EXTENSIONS and not any(part.startswith(".") for part in path.relative_to(ROOT).parts):
                    rel=path.relative_to(ROOT).as_posix(); stat=path.stat(); thumb=thumbnail_for(path)
                    playback, mode = path, "direct"
                    stream_url = f"/media/{quote(rel,safe='/')}" if playback == path else f"/prepared/{playback.name}"
                    items.append({"id":hashlib.sha1(rel.encode()).hexdigest(),"subtitles":captions(path),"name":path.stem,"fileName":path.name,"relativePath":rel,"url":stream_url,"playbackMode":mode,"thumbnailUrl":f"/thumb/{thumb.name}" if thumb else "","size":stat.st_size,"modified":int(stat.st_mtime)})
            return self.send_json(items)
        if route == "/api/games": return self.send_json([{"id":g["id"],"name":g["name"],"coverUrl":g.get("coverUrl","")} for g in load_games()])
        if route.startswith('/subtitle/'):
            if not self.require_session(): return
            path=(ROOT/unquote(route[10:])).resolve()
            if not path.is_relative_to(ROOT) or not path.is_file() or path.suffix.lower() not in ('.srt','.vtt') or path.stat().st_size>4000000: return self.send_error(404)
            raw=path.read_bytes()
            try: text=raw.decode('utf-8-sig')
            except UnicodeError: text=raw.decode('cp1252','replace')
            body=text.encode(); self.send_response(200); self.send_header('Content-Type','text/plain; charset=utf-8'); self.send_header('Content-Length',str(len(body))); self.end_headers(); self.wfile.write(body); return
        if route.startswith("/thumb/"):
            path=(CACHE/Path(unquote(route)).name).resolve()
            try: path.relative_to(CACHE)
            except ValueError: return self.send_error(403)
            return self.send_static(path,"image/jpeg") if path.is_file() and path.suffix.lower()==".jpg" else self.send_error(404)
        if route.startswith("/media/"):
            path=(ROOT/unquote(route[len('/media/'):])).resolve()
            try: path.relative_to(ROOT)
            except ValueError: return self.send_error(403)
            return self.send_media(path) if path.is_file() and path.suffix.lower() in EXTENSIONS else self.send_error(404)
        if route.startswith("/prepared/"):
            path=(PLAYBACK_CACHE/Path(unquote(route)).name).resolve()
            try: path.relative_to(PLAYBACK_CACHE)
            except ValueError: return self.send_error(403)
            return self.send_media(path) if path.is_file() and path.suffix.lower()==".mp4" else self.send_error(404)
        self.send_error(404)
    def do_POST(self):
        route = urlparse(self.path).path
        if route == "/api/session":
            if not hmac.compare_digest(self.bearer(), AUTH_KEY): return self.send_json({"error":"unauthorized"},401)
            token=secrets.token_urlsafe(32)
            with SESSIONS_LOCK: SESSIONS[token]=(time.monotonic()+SESSION_TTL_SECONDS, self.client_address[0])
            return self.send_json({"token":token,"expiresIn":SESSION_TTL_SECONDS})
        if route == "/api/session/heartbeat":
            if not self.require_session(): return
            token=self.bearer()
            with SESSIONS_LOCK: SESSIONS[token]=(time.monotonic()+SESSION_TTL_SECONDS, self.client_address[0])
            return self.send_json({"active":True,"expiresIn":SESSION_TTL_SECONDS})
        if route != "/api/games/launch": return self.send_error(404)
        if not self.require_session(): return
        try:
            payload=json.loads(self.rfile.read(min(int(self.headers.get("Content-Length","0")),4096)).decode()); game=next(g for g in load_games() if g["id"]==payload.get("id"))
            subprocess.Popen([game["command"],*game.get("args",[])],cwd=game.get("cwd") or str(Path(game["command"]).parent),creationflags=subprocess.DETACHED_PROCESS,close_fds=True)
            self.send_json({"launched":True,"name":game["name"]})
        except (OSError,ValueError,TypeError,StopIteration): self.send_json({"launched":False,"error":"launch_failed"},400)
    def send_media(self,path):
        size=path.stat().st_size; start,end=0,size-1; partial=False; header=self.headers.get("Range")
        if header and header.startswith("bytes="):
            try:
                value=header[6:]
                if "," in value: raise ValueError
                first,last=value.split("-",1)
                if not first:
                    suffix=int(last)
                    if suffix <= 0: raise ValueError
                    start=max(0,size-suffix); end=size-1
                else:
                    start=int(first); end=min(int(last) if last else size-1,size-1)
                if start<0 or start>=size or start>end: raise ValueError
                partial=True
            except ValueError:
                self.send_response(416); self.send_header("Content-Range",f"bytes */{size}"); self.end_headers(); return
        length=end-start+1; self.send_response(206 if partial else 200); self.send_header("Content-Type",self.guess_type(str(path))); self.send_header("Accept-Ranges","bytes"); self.send_header("Content-Length",str(length))
        if partial: self.send_header("Content-Range",f"bytes {start}-{end}/{size}")
        self.end_headers()
        try:
            with path.open("rb") as media:
                media.seek(start); remaining=length
                while remaining:
                    chunk=media.read(min(1024*1024,remaining))
                    if not chunk: break
                    self.wfile.write(chunk); remaining-=len(chunk)
        except (BrokenPipeError, ConnectionResetError, ConnectionAbortedError):
            return
    def send_static(self,path,content_type):
        size=path.stat().st_size; self.send_response(200); self.send_header("Content-Type",content_type); self.send_header("Content-Length",str(size)); self.send_header("Cache-Control","public, max-age=86400"); self.end_headers()
        with path.open("rb") as source:
            while chunk:=source.read(1024*1024): self.wfile.write(chunk)
    def guess_type(self,path): return mimetypes.guess_type(path)[0] or "application/octet-stream"


if __name__ == "__main__":
    threading.Thread(target=serve_discovery, name="homeplay-discovery", daemon=True).start()
    ThreadingHTTPServer((HOST,PORT),Handler).serve_forever()
