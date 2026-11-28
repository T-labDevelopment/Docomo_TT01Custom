import struct, subprocess, sys
from pathlib import Path

def check(mode, path):
    with open(path, 'rb') as f: h=f.read(52)
    if len(h)!=52 or h[:6]!=b'\x7fELF\x01\x01' or struct.unpack_from('<H',h,18)[0]!=40:
        raise ValueError('Expected ELF32 little-endian ARM')
    info=subprocess.check_output(['readelf','-l','-d',str(path)],text=True)
    if mode=='android':
        if struct.unpack_from('<H',h,16)[0]!=3 or 'Requesting program interpreter: /system/bin/linker]' not in info or 'libc.so.6' in info or 'libopus.so' in info:
            raise ValueError('Expected Android PIE with Bionic and static Opus')
    elif mode=='linux':
        if 'Requesting program interpreter: /lib/ld-linux-armhf.so.3]' not in info:
            raise ValueError('Expected Linux armhf interpreter')
    else: raise ValueError('Unknown target')
    print('ELF target PASS:',path)
if __name__=='__main__':
    check(sys.argv[1],Path(sys.argv[2]))
