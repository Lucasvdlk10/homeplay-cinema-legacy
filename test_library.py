import json, os, pathlib, secrets, tempfile, threading, urllib.request as req
from http.server import ThreadingHTTPServer
import settings

with tempfile.TemporaryDirectory() as tmp:
 settings.PRIVATE=pathlib.Path(tmp)/'private'
 settings.MEDIA=pathlib.Path(tmp)/'HomePlay'
 os.environ['HOMEPLAY_AUTH_KEY']=secrets.token_hex(32)
 import homeplay_server as hp
 hp.FFMPEG=settings.PRIVATE/'no-ffmpeg.exe'
 http=ThreadingHTTPServer(('127.0.0.1',0),hp.Handler);threading.Thread(target=http.serve_forever,daemon=True).start();base='http://127.0.0.1:'+str(http.server_port)
 def call(path,t,method='GET'):return req.urlopen(req.Request(base+path,method=method,headers={'Authorization':'Bearer '+t}),timeout=8).read()
 tok=json.loads(call('/api/session',hp.AUTH_KEY,'POST'))['token'];lib=lambda:json.loads(call('/api/library',tok));assert lib()==[]
 d=hp.ROOT/'Séries';d.mkdir();(d/'Lua S01E02.mp4').write_bytes(b'video');(d/'Lua S01E02.pt-BR.srt').write_text('1\n00:00:00,000 --> 00:00:04,000\nOlá',encoding='utf8');(d/'Luana.srt').touch()
 item,=lib(); assert len(item.get('subtitles',[]))==1,'legenda pt-BR ausente';assert 'Olá' in call(item['subtitles'][0]['url'],tok).decode();assert item['relativePath'].startswith('Séries/');assert call(item['url'],tok)==b'video';http.shutdown();http.server_close(); print('OK')
