"""Trace pixel edges, not pixel centres. Verify every scanline using even-odd fill."""
from pathlib import Path
import cv2 as cv
import numpy as np

X, Y, W, H = 1060, 748, 7520, 5272
checks = []
def trace(mask, name, left=0, top=0):
    # Directed runs of the four sides of occupied pixels. A corner may join two rings.
    edges = {}
    def runs(lines, vertical, reverse):
        ys,xs=np.nonzero(np.diff(lines,axis=1,prepend=False,append=False))
        for y,x1,x2 in zip(ys[::2].tolist(),xs[::2].tolist(),xs[1::2].tolist()):
            a,b=((y,x1),(y,x2)) if vertical else ((x1,y),(x2,y))
            if reverse: a,b=b,a
            edges.setdefault(a,[]).append(b)
    m=np.pad(mask.astype(bool),1)
    runs(m[1:,1:-1] & ~m[:-1,1:-1],False,False)
    runs(m[:-1,1:-1] & ~m[1:,1:-1],False,True)
    runs((m[1:-1,1:] & ~m[1:-1,:-1]).T,True,True)
    runs((m[1:-1,:-1] & ~m[1:-1,1:]).T,True,False)
    rings=[]
    while edges:
        start=cur=next(reversed(edges))
        ring=[]
        while True:
            ring.append([(cur[0]+left)/4,(cur[1]+top)/4])
            nxt=edges[cur].pop()
            if not edges[cur]: del edges[cur]
            cur=nxt
            if cur==start: break
        rings.append(ring)
    # Compare output vertices against the input, without browser antialiasing.
    toggle=np.zeros((mask.shape[0],mask.shape[1]+1),np.uint8)
    for ring in rings:
        for (x,y),(u,v) in zip(ring,ring[1:]+ring[:1]):
            if x==u:
                toggle[int(min(y,v)*4)-top:int(max(y,v)*4)-top,int(x*4)-left]^=1
    diff=np.count_nonzero(np.bitwise_xor.accumulate(toggle[:,:-1],axis=1)!=mask)
    assert not diff, (name,diff)
    checks.append([name,int(mask.sum()),int(diff)])
    return rings

def paths(rings):
    result=[]
    for ring in rings:
        x,y=ring[0]
        result.append(f'M{int(4*x)} {int(4*y)}')
        for u,v in ring[1:]:
            result.append(f'h{int(4*(u-x))}' if v==y else f'v{int(4*(v-y))}')
            x,y=u,v
        result.append('Z')
    return ''.join(result)

def repair_outer_roads(m):
    # Coordinates are in viewBox units. Pair the two visible edges at each
    # interruption, overlapping the original by a few pixels to avoid seams.
    spans = [
        # NW inset: two parallel roads and the crossing from the west edge.
        [(0,266),(540,42.75),(540,78),(0,301.25)],
        [(313,376.5),(540,282),(540,348.5),(471.5,376.5)],
        [(0,305),(0,257),(64,380),(39,380)],
        # NE compass: continue both arms through the intersection.
        [(1728.5,70),(1745.75,70),(1797.25,195),(1780,195)],
        [(1700,134.25),(1812,87.75),(1812,105.25),(1700,151.5)],
        # The source map has a white frame at the eastern crop boundary.
        [(1871,63.25),(1880,59.5),(1880,77.25),(1871,81)],
        [(1871,327.5),(1880,338.5),(1880,362),(1871,352.5)],
        [(1871,455.5),(1880,442.5),(1880,469.5),(1871,483)],
        [(1871,542.75),(1880,546),(1880,563),(1871,560)],
    ]
    for points in spans:
        cv.fillConvexPoly(m,np.rint(np.asarray(points)*4).astype(np.int32),1)
    # Test continuity across the inset, compass and lower legend cuts.
    for x1,y1,x2,y2 in [(5,281,550,56),(365,388,555,309),(15,309,61,397),
                        (1731,55,1790,200),(1690,147,1820,93),(245,955,413,1016)]:
        x,y=np.rint(np.linspace([x1*4,y1*4],[x2*4,y2*4],800)).astype(int).T
        assert m[y,x].all(), (x1,y1,x2,y2)

def base(a,pal):
    svg=['<svg xmlns="http://www.w3.org/2000/svg" width="1880" height="1318" viewBox="0 0 1880 1318">',
         '<title>天津大学北洋园校区 · 道路与水系</title>',
         '<rect width="1880" height="1318" fill="#d3e7d5"/>',
         '<g transform="scale(.25)" fill-rule="evenodd">']
    for key,color,threshold in [('land',(187,218,190),90),('water',(166,211,230),800),('roads',(255,255,255),180)]:
        m=(np.linalg.norm(pal-color,axis=1)<12).astype('uint8')[a]
        # The inset and the university logo aren't map geometry.
        m[:1480,:2140]=0
        # Keep the diagonal expressway above the university logo.
        m[3980:,:960]=0
        m[4016:,:1140]=0
        m[4190:,:1540]=0
        m[:,7488:]=0
        count,labels,stats,_=cv.connectedComponentsWithStats(m)
        keep=stats[:,4]>=threshold*16
        keep[0]=False
        if key=='water':
            # Separate lake layers already represented in the interactive data.
            for x,y in [(765,635),(603,656),(1668,520)]:
                i=labels[y*4,x*4]
                assert i!=0,(x,y)
                keep[i]=False
        if key=='roads':
            # Ignore detached white elements of the north arrow.
            keep[(stats[:,0]>1710*4)&(stats[:,1]<158*4)&(stats[:,2]<48*4)]=False
        m=keep[labels].astype('uint8')
        del labels
        if key=='land':
            # Fill the interior under the overlay, including footprints that touch roads.
            # This seed polygon stays inside the shoreline, never replacing its edge.
            interior=[(255,600),(1460,105),(1600,426),(1782,558),
                      (1510,1196),(625,896)]
            cv.fillPoly(m,[np.int32(interior)*4],1)
        if key=='roads':
            # Restore straight edges interrupted by printed characters or oval tags.
            # Only bridge gaps within a single isolated straight road segment.
            for x,y,w,bh in [(1548,121,24,34),(1641,360,30,36),
                             (1762,631,36,37),(1612,1068,38,36),
                             (1372,380,20,32),(1058,1049,55,42),
                             (702,374,59,39),(1154,186,56,40),
                             (1578,340,36,56),(752,949,58,49),
                             (1227,1119,57,40),(1547,1083,38,55)]:
                patch=m[4*y:4*(y+bh),4*x:4*(x+w)]
                pts=cv.findNonZero(patch)
                if pts is not None:
                    cv.fillConvexPoly(patch,cv.convexHull(pts),1)
        # Hide printing inside road surfaces, keeping islands and the roundabout.
        contours,h=cv.findContours(m,cv.RETR_CCOMP,cv.CHAIN_APPROX_SIMPLE)
        for i,c in enumerate(contours):
            limit=180
            if key=='roads':
                x,y,w,bh=cv.boundingRect(c)
                if x<540*4 or y<220*4 or y>995*4 or x>1580*4:
                    limit=420
            if h[0,i,3]>=0 and (key=='land' or cv.contourArea(c)<16*limit):
                cv.drawContours(m,[c],-1,1,cv.FILLED)
        if key=='roads':
            repair_outer_roads(m)
        data=paths(trace(m,key))
        svg.append(f'<path id="{key}" fill="rgb{color}" d="{data}"/>')
    svg.extend(['</g>',Path('tools/road-labels.svgfrag').read_text(encoding='utf8'),'</svg>'])
    Path('public/campus-base.svg').write_text(chr(10).join(svg),encoding='utf8')
