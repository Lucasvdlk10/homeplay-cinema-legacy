from pathlib import Path
import subprocess as sp
import tempfile

with tempfile.TemporaryDirectory() as tmp:
    sources = [p for p in Path('.').glob('*.java') if p.name != 'MainActivity.java']
    sp.run(['javac', '-J-Xmx192m', '-encoding', 'UTF-8', '-d', tmp, *sources], check=True)
    for test in sorted(Path('.').glob('*Test.java')):
        sp.run(['java', '-Xmx96m', '-ea', '-cp', tmp, 'org.example.homeplay.cinema.legacy.' + test.stem], check=True)
