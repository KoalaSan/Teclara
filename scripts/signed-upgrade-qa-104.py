"""Only disposable emulator, synthetic custom word and local UI settings. No private clipboard or typing data."""
import re, subprocess, sys, time, xml.etree.ElementTree as ET
from pathlib import Path
SERIAL='emulator-5554'; PACKAGE='es.koalasan.teclara'; IME=PACKAGE+'/net.matasar.keyboard.ime.KeyboardService'; SETTINGS=PACKAGE+'/net.matasar.keyboard.settings.SettingsActivity'
MARK='qaexampleword'
def adb(*args,binary=False):
    r=subprocess.run(['adb','-s',SERIAL,*args],capture_output=True,timeout=45,check=True)
    return r.stdout if binary else r.stdout.decode(errors='replace').strip()
assert adb('emu','avd','name').splitlines()[0]=='teclara-signed-upgrade-ci'
assert any(adb('shell','getprop',key)=='1' for key in ('ro.kernel.qemu','ro.boot.qemu'))
def tree():
    adb('shell','rm','-f','/data/local/tmp/teclara-signed.xml')
    adb('shell','uiautomator','dump','/data/local/tmp/teclara-signed.xml')
    root=ET.fromstring(adb('shell','cat','/data/local/tmp/teclara-signed.xml'))
    # A host emulator can show an unrelated Pixel Launcher ANR on startup.
    # Only dismiss that exact Android-owned prompt, never a Teclara ANR.
    if any(n.get('package')=='android' and n.get('text')=="Pixel Launcher isn't responding" for n in root.iter('node')):
        control=next((n for n in root.iter('node') if n.get('package')=='android' and n.get('text')=='Close app'),None)
        if control is not None:
            tap(control);print('Closed unrelated emulator Pixel Launcher ANR',flush=True)
            adb('shell','rm','-f','/data/local/tmp/teclara-signed.xml')
            adb('shell','uiautomator','dump','/data/local/tmp/teclara-signed.xml')
            root=ET.fromstring(adb('shell','cat','/data/local/tmp/teclara-signed.xml'))
    return root
def label(n):return (n.get('text') or '')+' '+(n.get('content-desc') or '')
def find(root,value,exact=False):
    return next((n for n in root.iter('node') if n.get('package')==PACKAGE and (value in [n.get('text'),n.get('content-desc')] if exact else value in label(n))),None)
def bounds(n):return tuple(map(int,re.findall(r'\d+',n.get('bounds',''))))
def tap(n):
    assert n is not None,'Missing observed control'
    x1,y1,x2,y2=bounds(n)
    assert x2>x1 and y2>y1
    adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2));time.sleep(.4)
def save_evidence(prefix):
    try: Path('reports/'+prefix+'.xml').write_text(ET.tostring(tree(),encoding='unicode'));screenshot(prefix)
    except Exception: pass
def wait(value,exact=False,t=20):
    end=time.monotonic()+t
    while time.monotonic()<end:
        try:
            n=find(tree(),value,exact)
            if n is not None:return n
        except subprocess.CalledProcessError: pass
        time.sleep(.5)
    save_evidence('failure-ui');raise RuntimeError('Missing UI '+value)
def scroll(value,limit=44):
    direction=1
    previous=None
    for _ in range(limit):
        root=tree();n=find(root,value,True)
        if n is not None:return n
        signature=tuple(label(x) for x in root.iter('node') if x.get('package')==PACKAGE and label(x).strip())
        # A previous Activity can restore its scroll position; when we hit an edge,
        # scan the other direction. Short, slow drags avoid skipping whole sections.
        if signature==previous: direction=-direction
        previous=signature
        group=next((x for x in root.iter('node') if x.get('package')==PACKAGE and x.get('scrollable')=='true'),None)
        assert group is not None,'No settings scroll container'
        x1,y1,x2,y2=bounds(group)
        mid=(y1+y2)//2; distance=max(160,(y2-y1)//5)
        adb('shell','input','swipe',str((x1+x2)//2),str(mid+direction*distance//2),str((x1+x2)//2),str(mid-direction*distance//2),'650')
        time.sleep(.5)
    save_evidence('failure-scroll');raise RuntimeError('Missing setting '+value)

def screenshot(name):Path('reports/'+name+'.png').write_bytes(adb('exec-out','screencap','-p',binary=True))
def version(expected):
    info=adb('shell','dumpsys','package',PACKAGE)
    assert 'versionName='+expected in info and 'DEBUGGABLE' not in info
    return re.search(r'uid:(\d+)',adb('shell','pm','list','packages','-U',PACKAGE))[1]
def open_settings():
    adb('shell','am','start','-W','-f','0x10008000','-n',SETTINGS)
    wait('Teclara settings',True)
def number_switch():
    text=scroll('Number row');x1,y1,x2,y2=bounds(text);y=(y1+y2)/2
    root=tree()
    options=[n for n in root.iter('node') if n.get('package')==PACKAGE and (n.get('class')=='android.widget.Switch' or n.get('checkable')=='true') and n.get('checked') in ('true','false')]
    assert options,'No accessible switch'
    closest=min(options,key=lambda n:abs((bounds(n)[1]+bounds(n)[3])/2-y))
    assert abs((bounds(closest)[1]+bounds(closest)[3])/2-y)<130,'Number row switch not near label'
    return closest
def active_ime():
    assert adb('shell','settings','get','secure','default_input_method')==IME,'Default keyboard changed'
    assert IME in adb('shell','ime','list','-s'),'Keyboard disabled'
def words():
    open_settings()
    scroll('Custom words');time.sleep(1)
    end=time.monotonic()+25
    while time.monotonic()<end:
        root=tree()
        if any(n.get('package')==PACKAGE and n.get('class')=='android.widget.EditText' for n in root.iter('node')) and 'CustomWordsActivity' in adb('shell','dumpsys','activity','activities'):
            return
        target=find(root,'Custom words',True)
        if target is not None:tap(target)
        time.sleep(1)
    save_evidence('words-page-missing')
    raise RuntimeError('Custom words editor did not open')
def keyboard_active():
    end=time.monotonic()+12
    while time.monotonic()<end:
        info=adb('shell','dumpsys','input_method')
        if 'mIsInputViewShown=true' in info:
            return
        time.sleep(.5)
    save_evidence('keyboard-missing');raise RuntimeError('Selected IME did not show')
try:
    if sys.argv[1]=='seed':
        Path('reports/old-uid.txt').write_text(version('1.0.3'));active_ime();open_settings()
        tap(wait('Dark',True))
        n=number_switch()
        if n.get('checked')!='true':tap(n)
        assert number_switch().get('checked')=='true','Number row not persisted'
        words()
        root=tree()
        field=next((x for x in root.iter('node') if x.get('package')==PACKAGE and x.get('class')=='android.widget.EditText'),None)
        tap(field);keyboard_active();adb('shell','input','text',MARK)
        adb('shell','input','keyevent','KEYCODE_BACK')
        tap(wait('Add',True));wait(MARK,True);wait('Added',True)
        print('PASS old signed APK: selected IME showed; synthetic local custom word and number row preference stored')
        screenshot('old-word')
        open_settings();assert number_switch().get('checked')=='true'
    else:
        assert version('1.0.4')==Path('reports/old-uid.txt').read_text(),'UID changed'
        active_ime();open_settings()
        assert number_switch().get('checked')=='true','Number row not preserved'
        words();wait(MARK,True);wait('Added',True);screenshot('signed-word')
        root=tree();field=next((x for x in root.iter('node') if x.get('package')==PACKAGE and x.get('class')=='android.widget.EditText'),None)
        tap(field);keyboard_active();screenshot('signed-keyboard');adb('shell','input','keyevent','KEYCODE_BACK')
        open_settings();scroll('Nicolás Rivas (@KoalaSan)');screenshot('signed-maintainer')
        scroll('Original credits and licences');screenshot('signed-credits')
        print('PASS actual signed update preserved app UID, chosen and enabled keyboard, visible IME, number row, synthetic custom dictionary word, and maintainer/credits')
        Path('reports/PASS.txt').write_text('Synthetic production upgrade verified: UID, active IME, number row, custom word.\n')
except Exception:
    save_evidence('failure')
    raise
