# Test only: makes vkGetApiVersion answer "1.3.0" at once, because the emulator lists no Vulkan device.
import sys,zipfile,shutil
from elftools.elf.elffile import ELFFile
import io
src,dst=sys.argv[1:]
zi=zipfile.ZipFile(src); zo=zipfile.ZipFile(dst,'w')
for n in zi.infolist():
    b=zi.read(n)
    if n.filename.endswith('arm64-v8a/libwinlator_11.so'):
        f=ELFFile(io.BytesIO(b)); a=[s for s in f.get_section_by_name('.dynsym').iter_symbols() if s.name=='Java_com_winlator_core_GPUHelper_vkGetApiVersion'][0]['st_value']
        g=[s for s in f.iter_segments() if s['p_type']=='PT_LOAD' and s['p_vaddr']<=a<s['p_vaddr']+s['p_filesz']][0]
        o=a-g['p_vaddr']+g['p_offset']
        # movz w0,#0x3000 ; movk w0,#0x40,lsl#16 ; ret
        code=(0x52800000|(0x3000<<5)).to_bytes(4,'little')+(0x72A00000|(0x40<<5)).to_bytes(4,'little')+(0xD65F03C0).to_bytes(4,'little')
        b=b[:o]+code+b[o+12:]; print('patched',n.filename,hex(o))
    zo.writestr(n,b)
zo.close()
