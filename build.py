"""Build a local Android TV APK on Windows. See NOTES.md."""
from pathlib import Path as P
import os, subprocess as sp, sys, tempfile, zipfile
from settings import HERE, PRIVATE, SERVER, local_key

os.chdir(HERE)
PRIVATE.mkdir(exist_ok=True)
sdk = P(os.environ['ANDROID_HOME'])
b = sdk / 'build-tools' / '35.0.0'
j = P(os.environ['JAVA_HOME']) / 'bin'
jar = P(os.environ.get('ANDROID_JAR', sdk / 'platforms' / 'android-35' / 'android.jar'))
keystore = PRIVATE / 'dev.p12'
if not keystore.is_file():
    raise SystemExit('Create private/dev.p12 first (NOTES.md)')

def run(*args):
    sp.run(list(map(str, args)), check=True)

output = PRIVATE / 'Cinema-legacy.apk'
with tempfile.TemporaryDirectory(dir=PRIVATE) as tmp:
 t=P(tmp);c=t/'classes';c.mkdir(); a=t/'app.apk';dex=t/'classes.dex'
 source = 'MainActivity.java'
 (t/source).write_text(P(source).read_text(encoding='utf8').replace('192.0.2.10',SERVER),encoding='utf8')
 k=local_key()
 (t/'Key.java').write_text('package org.example.homeplay.cinema.legacy;final class Key{static final String VALUE="'+k+'";}')
 run(j/'javac.exe','-J-Xmx256m','-encoding','UTF-8','-source','8','-target','8','-bootclasspath',str(jar)+os.pathsep+str(b/'core-lambda-stubs.jar'),'-d',c,t/source,'PlayerControls.java','VideoSizing.java','SeekAccumulator.java','CinemaTheme.java',t/'Key.java')
 run(j/'java.exe','-Xmx384m','-cp',b/'lib/d8.jar','com.android.tools.r8.D8','--min-api','26','--lib',jar,'--output',t,*c.rglob('*.class'))
 run(b/'aapt2.exe','compile','--dir','res','-o',t/'res.zip')
 run(b/'aapt2.exe','link','-I',jar,'--manifest','AndroidManifest.xml','-o',a,t/'res.zip')
 with zipfile.ZipFile(a,'a') as z:
  z.write(dex,'classes.dex')
 run(b/'zipalign.exe','-f','4',a,t/'aligned.apk')
 signer = b/'lib/apksigner.jar'
 args = ['--ks-pass','env:HOMEPLAY_STORE_PASS'] if os.environ.get('HOMEPLAY_STORE_PASS') else []
 run(j/'java.exe','-Xmx192m','-jar',signer,'sign','--ks',keystore,*args,'--out',output,t/'aligned.apk')
 run(j/'java.exe','-Xmx192m','-jar',signer,'verify',output)
 print('APK OK:',output.name)
