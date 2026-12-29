# Test only: the emulator offers translated apps no Vulkan device, so the four questions about the
# graphics card get the answers of a Galaxy S25 Ultra. Everything else in the APK stays as it is.
import sys,zipfile,io
from elftools.elf.elffile import ELFFile
src,dst=sys.argv[1:]
w=lambda *a:b''.join(x.to_bytes(4,'little') for x in a)
def text(s): return w(0xF9400008,0xF9400000|(167<<10)|(8<<5)|8,0x10000000|(2<<5)|1,0xD61F0100)+s+b'\0'
J='Java_com_winlator_core_'
P={'libwinlator_11.so':{J+'GPUHelper_vkGetApiVersion':w(0x52800000|(0x3000<<5),0x72A00000|(0x40<<5),0xD65F03C0)},
   'libextras.so':{J+'GPUInformation_getRenderer':text(b'Adreno (TM) 830'),J+'GPUInformation_getVulkanVersion':text(b'1.3.284'),J+'GPUInformation_getVendorID':w(0x52800000|(0x5143<<5),0xD65F03C0)}}
zi=zipfile.ZipFile(src); zo=zipfile.ZipFile(dst,'w')
for n in zi.infolist():
    if n.filename.startswith('META-INF/') and n.filename.endswith(('.RSA','.SF','.MF')): continue
    b=zi.read(n); so=n.filename.split('/')[-1]
    if 'arm64-v8a' in n.filename and so in P:
        f=ELFFile(io.BytesIO(b))
        for s in f.get_section_by_name('.dynsym').iter_symbols():
            if s.name in P[so]:
                a=s['st_value']; c=P[so][s.name]; assert s['st_size']>=len(c),(s.name,s['st_size'])
                g=[x for x in f.iter_segments() if x['p_type']=='PT_LOAD' and x['p_vaddr']<=a<x['p_vaddr']+x['p_filesz']][0]
                o=a-g['p_vaddr']+g['p_offset']; b=b[:o]+c+b[o+len(c):]; print('patched',so,s.name)
    zo.writestr(n,b)
zo.close()
