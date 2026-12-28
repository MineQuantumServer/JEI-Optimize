# coding: utf-8
"""Build or verify Just Enough Threads 269. All paths passed to this script are local."""
import os, sys, subprocess, zipfile, tempfile
from pathlib import Path
root=Path(__file__).resolve().parent

def expand(source):
    """Select the NeoForge side of the checked-in Stonecutter blocks."""
    lines = []
    state = 'common'
    opening = False
    for line in source.splitlines():
        token = line.strip()
        if token.startswith('//? if '):
            if state != 'common' or token not in ('//? if neoforge {', '//? if forge {'):
                raise ValueError('Unsupported Stonecutter block: ' + token)
            state = 'neo' if token == '//? if neoforge {' else 'forge'
            opening = state == 'neo'
        elif token == '//?} else {':
            if state != 'forge':
                raise ValueError('Unexpected Stonecutter else')
            state, opening = 'neo', True
        elif token in ('*///?}', '//?}'):
            if state == 'common' or (state == 'neo') != (token == '*///?}'):
                raise ValueError('Unexpected Stonecutter end')
            state, opening = 'common', False
        elif state == 'forge':
            lines.append('')
        else:
            if opening:
                if not token.startswith('/*'):
                    raise ValueError('Restore the Forge-active checkout before building the port')
                line = line.replace('/*', '', 1)
                opening = False
            lines.append(line)
    if state != 'common':
        raise ValueError('Unclosed Stonecutter block')
    return '\n'.join(lines) + '\n'


def prepare(dest):
    base = root.parents[1] / 'src'
    for kind in ('main/java', 'test/java', 'main/resources/assets'):
        folder = base / kind
        if not folder.is_dir():
            raise FileNotFoundError(folder)
        for path in folder.rglob('*'):
            if not path.is_file() or path.name == 'IngredientFilterMixin.java':
                continue
            target = dest / path.relative_to(base)
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(expand(path.read_text('utf-8-sig')).encode('utf8'))
    overlay = root / 'src'
    for path in overlay.rglob('*'):
        if path.is_file() and path.suffix in ('.java', '.json', '.mcmeta', '.toml'):
            target = dest / path.relative_to(overlay)
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(path.read_text('utf8').encode('utf8'))


def build():
    if len(sys.argv)<3:
        sys.exit("python rebuild.py <JDK21 home> <NeoForge development classpath> [test]")
    jdk=Path(sys.argv[1])/'bin'
    cp=sys.argv[2]
    if not cp: raise ValueError("Empty classpath")
    build=root/'build'
    build.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=build) as tmp:
        sources = Path(tmp) / "src"
        prepare(sources)
        def compile_src(kind,classpath):
            dest=Path(tmp)/kind
            dest.mkdir()
            files=sorted((sources/kind/'java').rglob('*.java'))
            args=Path(tmp)/(kind+'.args')
            args.write_text('\n'.join('"'+f.as_posix()+'"' for f in files),'utf8')
            subprocess.run([str(jdk/'javac'),'-J-Dfile.encoding=UTF-8','-J-XX:ActiveProcessorCount=4','-encoding','UTF-8','--release','21','-proc:none','-cp',classpath,'-d',str(dest),'@'+str(args)],check=True)
            return dest,files
        classes,files=compile_src('main',cp)
        result=build/'justenoughthreads-0.14.2-mq.8-jei484.269.1+1.21.1.jar'
        with zipfile.ZipFile(result,'w',zipfile.ZIP_DEFLATED)as jar:
            jar.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\r\nImplementation-Version: 0.14.2-mq.8-jei484.269.1\r\nSource-Commit: 177a6ecc050cfe49b8e878950bcf899ee2c15a0b\r\n\r\n')
            for folder in (classes,sources/'main/resources'):
                for p in sorted(folder.rglob('*')):
                    if p.is_file():jar.write(p,p.relative_to(folder).as_posix())
        print(result)
        if len(sys.argv)>3 and sys.argv[3]=='test':
            jei,mek=cp.split(os.pathsep)[:2]
            test_cp=str(result)+os.pathsep+cp
            tests,testfiles=compile_src('test',test_cp)
            for f in testfiles:
                name=f.relative_to(sources/'test/java').as_posix()[:-5].replace('/','.')
                extra={'TooltipAbiTest':[jei],'Tooltip269ContractTest':[jei,mek]}.get(f.stem,[])
                subprocess.run([str(jdk/'java'),'-Xmx512m','-XX:ActiveProcessorCount=2','-cp',str(tests)+os.pathsep+test_cp,name,*extra],check=True)
            print(len(testfiles),'tests passed')
if __name__=='__main__':build()
