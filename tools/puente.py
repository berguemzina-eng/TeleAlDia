"""La tele virtual no escucha en el puerto 5555 como una de verdad. Primero se prueba si su adbd contesta por
el puerto del emulador; si no, este puente habla el protocolo y hace las órdenes con adb shell."""
import os, socket, struct, subprocess, sys, threading
N = {0x4e584e43: 'CNXN', 0x48545541: 'AUTH', 0x4e45504f: 'OPEN', 0x59414b4f: 'OKAY', 0x45534c43: 'CLSE', 0x45545257: 'WRTE'}
C = {v: k for k, v in N.items()}


def manda(s, o, a, b, d=b''):
    s.sendall(struct.pack('<6I', C[o], a, b, len(d), sum(d) & 0xffffffff, C[o] ^ 0xffffffff) + d)


def lee(s):
    def n(k):
        r = b''
        while len(r) < k:
            x = s.recv(k - len(r))
            if not x: raise EOFError
            r += x
        return r
    o, a, b, l, _, _ = struct.unpack('<6I', n(24))
    return N.get(o, hex(o)), a, b, n(l)


if sys.argv[1] == 'mira':
    try:
        s = socket.create_connection(('127.0.0.1', int(sys.argv[2])), 5); s.settimeout(6)
        manda(s, 'CNXN', 0x01000000, 262144, b'host::prueba\0'); print('real', lee(s)[0])
    except Exception as e: print('nada', type(e).__name__, e)
    sys.exit()


def atiende(s):
    aceptada, claves = False, 0
    try:
        while True:
            o, a, b, d = lee(s)
            if o == 'CNXN': manda(s, 'AUTH', 1, 0, os.urandom(20))
            elif o == 'AUTH':
                if a == 3: open('/tmp/clave.txt', 'wb').write(d)
                if a == 3 or os.path.exists('/tmp/clave.txt'): manda(s, 'CNXN', 0x01000000, 4096, b'device::\0')
                else: manda(s, 'AUTH', 1, 0, os.urandom(20))
                print('AUTH', a, len(d), flush=True)
            elif o == 'OPEN':
                q = d.rstrip(b'\0').decode()[6:]; print('orden:', q, flush=True)
                r = subprocess.run(['adb', 'shell', q], capture_output=True).stdout
                manda(s, 'OKAY', a + 100, a)
                for i in range(0, len(r), 4096):
                    manda(s, 'WRTE', a + 100, a, r[i:i + 4096])
                    while lee(s)[0] != 'OKAY': pass
                manda(s, 'CLSE', a + 100, a)
    except (EOFError, OSError): pass


srv = socket.create_server(('127.0.0.1', 5600))
while True: threading.Thread(target=atiende, args=(srv.accept()[0],), daemon=True).start()
