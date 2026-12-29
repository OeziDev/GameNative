# Writes the graphics card details of a Galaxy S25 Ultra into the app's preference store.
def ld(n,b): return bytes([n<<3|2,len(b)])+b
o=b''
for k,v in (("gpu_renderer2","Adreno (TM) 830"),("gpu_vendor","Qualcomm"),("gpu_version","OpenGL ES 3.2 V@0800.40")):
    o+=ld(1,ld(1,k.encode())+ld(2,ld(5,v.encode())))
open('w.pb','wb').write(o)
