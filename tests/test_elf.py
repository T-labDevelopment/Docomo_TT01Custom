import sys, unittest, tempfile, struct
from pathlib import Path
from unittest.mock import patch
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from check_elf import check
class TestElf(unittest.TestCase):
    def fixture(self, cls=1, machine=40, kind=3):
        h=bytearray(52); h[:6]=b'\x7fELF'+bytes([cls,1]); struct.pack_into('<HH',h,16,kind,machine)
        f=tempfile.NamedTemporaryFile(); f.write(h); f.flush(); self.addCleanup(f.close); return f.name
    def test_reject_arm64(self):
        with self.assertRaises(ValueError): check('android',self.fixture(2,183))
    def test_android(self):
        with patch('check_elf.subprocess.check_output',return_value='[Requesting program interpreter: /system/bin/linker]'):
            check('android',self.fixture())
    def test_android_reject_glibc(self):
        with patch('check_elf.subprocess.check_output',return_value='[Requesting program interpreter: /system/bin/linker] libc.so.6'):
            with self.assertRaises(ValueError): check('android',self.fixture())
    def test_linux(self):
        with patch('check_elf.subprocess.check_output',return_value='[Requesting program interpreter: /lib/ld-linux-armhf.so.3]'):
            check('linux',self.fixture(kind=2))
    def test_cross_target(self):
        with patch('check_elf.subprocess.check_output',return_value='[Requesting program interpreter: /lib/ld-linux-armhf.so.3]'):
            with self.assertRaises(ValueError): check('android',self.fixture())
if __name__=='__main__': unittest.main()
