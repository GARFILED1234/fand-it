
import cv2 as cv, numpy as np, json
from PIL import Image
from geometry import trace,base,checks,X,Y,W,H
from pathlib import Path
import hashlib
source=Path('src/assets/beiyangyuan.png')
assert hashlib.sha256(source.read_bytes()).hexdigest()=='76b20c5b2db17725a645bb40cd9e4ad2e57917444683782850f0719b705c03bc'
p=Image.open(source)
pal=np.array(p.getpalette(),int).reshape(-1,3)
base(np.asarray(p)[Y:Y+H,X:X+W],pal)
# Original labelling window must stay fixed for connected component IDs.
a=np.asarray(p)[730:6030,1059:8559]
colors=[(226,124,118),(181,163,201),(39,176,221),(242,196,113),(211,177,117),(19,79,135),(250,247,214),(166,211,230)]
def mask(k):
 d=np.linalg.norm(pal-colors[k],axis=1)
 m=((d<26).astype('uint8'))[a]
 m[:1520,:2160]=0
 m[3950:,:1680]=0
 m=cv.morphologyEx(m,cv.MORPH_CLOSE,np.ones((8,8),'uint8'))
 return m
def bounds(k):
 m=mask(k)
 num,labels,stats,cen=cv.connectedComponentsWithStats(m)
 return labels,[(n,*np.rint([x/4,y/4,w/4,h/4]).astype(int).tolist()) for n,(x,y,w,h,area) in enumerate(stats) if n and area>270]

# Component IDs are specific to the supplied indexed PNG and OpenCV 5.1.0.
# The JPG starts at (1060,748), at one quarter of the source resolution.
out=[]
audit={}
original=np.asarray(p)[Y:Y+H,X:X+W]
def load(k):
 global labels,raw
 labels,_=bounds(k)
 raw=(np.linalg.norm(pal-colors[k],axis=1)<12)[original]

def region(key,name,parts,area=None):
 if isinstance(parts,int): parts=[parts]
 y,x=np.where(np.isin(labels,parts))
 if area:
  x1,y1,x2,y2=area
  select=(x>=4*x1+1)&(x<4*x2+1)&(y>=4*y1+18)&(y<4*y2+18)
  x,y=x[select],y[select]
 assert len(x), key
 dx,dy=x.min(),y.min()
 m=np.zeros((y.max()-dy+3,x.max()-dx+3),'uint8')
 m[y-dy+1,x-dx+1]=1
 cs,h=cv.findContours(m,cv.RETR_CCOMP,cv.CHAIN_APPROX_SIMPLE)
 for i,c in enumerate(cs):
  if h[0][i][3]>=0 and cv.contourArea(c)<1800:
   cv.drawContours(m,[c],-1,1,cv.FILLED)
 # Account for the padded mask (1), 8x8 close anchor offset (1) and ROI.
 paths=trace(m,key,int(dx)+1059-X-2,int(dy)+730-Y-2)
 # Compare against the unprocessed palette pixels, including neighbouring offsets.
 ox,oy=int(dx)+1059-X-2,int(dy)+730-Y-2
 height,width=m.shape
 scores=[int(np.count_nonzero(m & raw[oy+j:oy+j+height,ox+i:ox+i+width]))
         for j in (-1,0,1) for i in (-1,0,1)]
 audit[key]=scores
 if key=='library': paths.sort(key=lambda r: -max(x for x,y in r))
 assert paths,key
 out.append([key,name,paths])

load(0)
for num,parts in {58:[1,2,3],59:4,52:5,54:6,51:7,53:8,50:9,55:10,49:12,46:13,45:22,33:24,44:25,57:30,43:31,37:32,56:33,42:34,36:[35,36],41:37,39:[38,39],40:40,38:41,35:42,34:43}.items():
 region('class'+str(num),str(num)+'教',parts)
region('class31','31教',11,(1450,560,1620,648))
region('hall','求实会堂',11,(1450,710,1590,800))
region('class32','32教',11,(1450,648,1595,710))
region('class48','48教',21,(1270,700,1360,741))
region('class47','47教',21,(1270,741,1360,810))
load(1)
region('liu','留园',[1,2])
dorms=[
 ('格园',[3,6,5]),('知园',[9,11]),('诚园',[21,46,31]),('正园',[168,167]),
 ('修园',[223,222]),('齐园',[275,282,273,278]),('治园',[274,280,[272,276,277],283]),
 ('平园',[[23,26],[39,55],[22,29],[42,50]]),('博学园',[271,281]),('三问园',[49,25,24,48])
]
number=0
for garden,buildings in dorms:
 for pieces in buildings:
  number+=1
  region('dorm'+str(number),garden+str(number)+'斋',pieces)
load(2)
for key,name,n in [('qing','青园食堂',1),('international','留园食堂',2),('tang','棠园食堂',4),('lan','兰园食堂',5),('tao','桃园食堂',6),('zhu','竹园食堂',7)]:region(key,name,n)
region('ju','菊园食堂',3,(1150,365,1220,397))
region('mei','梅园食堂',3,(1150,397,1220,440))
load(3)
for key,name,ids in [
 ('faculty','教师公寓',[*range(1,14),19,27]),('clinic','北洋门诊部',28),('power','变电站',30),
 ('field','体育场',31),('courts','东区球场',[32,51]),('energyA','能源站A',68),('energyD','能源站D',69),
 ('security','安保中心',70),('admin','行政服务中心',71),('network','信息与网络中心',72),('energyC','能源站C',79),
 ('library','郑东图书馆',83),('office','学生社区服务中心',84),('center','大通学生中心',85),
 ('park','体育公园',[223,232,233,235,236,237,238,243,244,254,255]),('energyB','能源站B',234)]:region(key,name,ids)
region('gym','综合体育馆',29,(1390,245,1460,390))
region('pool','游泳馆',29,(1390,390,1460,440))
load(4)
region('tianlin','天麟广场',422)
region('square','北洋广场',429)
region('shutian','书田广场',434)
region('thunder','太雷广场',444)
region('garden','幼儿园',[449,450,452])
load(5)
for n,name in zip([43,44,45,70,91,92,93],['张国藩桥','李曙森桥','茅以升桥','三问桥','丁家立桥','王助廉桥','刘仙洲桥']):
 region('bridge'+str(n),name,n)
load(6)
for n,name in zip([82,131,132,201,225,226],['北区地下停车场','停车楼地下停车场','停车楼地上停车场','东区地上停车场','南区地下停车场','西区地下停车场']):
 region('lot'+str(n),name,n)
load(7)
for key,name,ids in [('lake','青年湖',47),('respect','敬业湖',43),('dragon','龙园',44),]:region(key,name,ids)
with open('src/data/campusContours.json','w',encoding='utf8') as f:
 json.dump(out,f,ensure_ascii=False,separators=(',',':'))
print(len(out),len(checks),sum(c[1] for c in checks),sum(c[2] for c in checks))
Path('tools/geometry-check.json').write_text(json.dumps(checks,indent=1))
Path('tools/source-check.json').write_text(json.dumps(audit,indent=1))
print('Off-centre maxima:',[k for k,s in audit.items() if s[4]<max(s)])
