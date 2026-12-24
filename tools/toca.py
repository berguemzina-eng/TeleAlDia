import re,subprocess,sys
def sh(*a):
    try: return subprocess.run(['adb',*a],capture_output=True,text=True,timeout=40).stdout
    except subprocess.TimeoutExpired: print('ADB COLGADO'); sys.exit()
sh('shell','uiautomator','dump','/sdcard/u.xml'); x=sh('shell','cat','/sdcard/u.xml')
modo,q=sys.argv[1],(sys.argv+[''])[2]
if modo=='url':
    m=re.search(r'http://[0-9.]+:(\d+)/([0-9a-z]+)',x); print(m.group(1),m.group(2)) if m else print('nada'); sys.exit()
for n in re.findall(r'<node[^>]*>',x):
    if ('text="'+q in n) or ('content-desc="'+q in n):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups()); X,Y=str((a+c)//2),str((b+d)//2)
        sh('shell','input','swipe',X,Y,X,Y,'1200' if modo=='largo' else '60'); print('ok',q,X,Y); break
else: print('NO ENCONTRADO',q)
