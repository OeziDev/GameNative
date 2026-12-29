import re,sys
import xml.etree.ElementTree as E
# centre of the smallest element whose text or description is the given one
t=sys.argv[2]; best=None
for n in E.parse(sys.argv[1]).iter('node'):
    if t in (n.get('text'),n.get('content-desc')) or (n.get('text') or '').startswith(t):
        x0,y0,x1,y1=map(int,re.findall(r'\d+',n.get('bounds'))); a=(x1-x0)*(y1-y0)
        if a>0 and (best is None or a<best[0]): best=(a,(x0+x1)//2,(y0+y1)//2)
if not best: sys.exit(1)
print(best[1],best[2])
