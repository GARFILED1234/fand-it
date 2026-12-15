import contours from './campusContours.json'
import { seedItems } from './lostItems'

export const palette = {
  教学楼:'#e27c76', 宿舍楼:'#b5a3c9', 食堂:'#27b0dd', 广场:'#d3b175',
  湖泊河道:'#a6d3e6', 功能场地:'#f2c471', 桥梁:'#134f87', 停车场:'#faf7d6'
}

// Keep seed ordering independent of the geometry. Newly mapped buildings start empty.
const seeds = [
  ['library','北门、东侧自习区、西门'],
  ['hall','门厅、台阶'],
  ['center','服务台、东门'],
  ['lake','东岸步道、湖畔长椅'],
  ['tao','一楼取餐区、南门'],
  ['mei','一楼入口、餐具回收处'],
  ['zhu','西门、二楼楼梯口'],
  ['lan','门口车棚、一楼窗口'],
  ['tang','入口、东侧餐桌'],
  ['field','看台、跑道东侧'],
  ['square','中心花坛、南侧台阶'],
  ['gym','更衣室外、正门'],
  ['thunder','湖边、东侧路口'],
  ['northStreetPosts','明德北道 · 55教南侧、明德北道 · 诚园路口'],
  ['ge','1斋门口、3斋车棚'],
  ['cheng','6斋、7斋、8斋'],
  ['zhi','17斋、19斋、20斋'],
  ['qi','13斋、15斋、16斋'],
  ['bo','25斋、26斋'],
  ['ping','21斋、23斋'],
  ['admin','服务窗口、南门'],
  ['park','篮球场、排球场'],
  ['class55','一楼大厅、机房门口'],
  ['class31','报告厅、北门'],
  ['class33','教学区、外语教室'],
  ['class43','中庭、教室外'],
  ['class44','公共教室、楼梯口'],
  ['class45','东门、自习室'],
  ['class46','西门、一楼大厅'],
  ['class50','北门、实验室外'],
  ['class58','门厅、平台入口'],
  ['class37','实验室外、门厅']
]

function regionType(id) {
  if (id.startsWith('class') || id==='hall') return '教学楼'
  if (id.startsWith('bridge')) return '桥梁'
  if (id.startsWith('lot')) return '停车场'

  if (id==='liu'||id.startsWith('dorm')) return '宿舍楼'
  if (['qing','international','tang','lan','tao','zhu','ju','mei'].includes(id)) return '食堂'
  if (['square','tianlin','shutian','thunder','garden'].includes(id)) return '广场'
  if (['lake','respect','dragon'].includes(id)) return '湖泊河道'
  return '功能场地'
}

export function createBlocks(withExamples=true) {
  const blocks=contours.map(([id,name,rings])=>{
    const type=regionType(id)
    const points=rings.flat()
    const xs=points.map(p=>p[0]), ys=points.map(p=>p[1])
    const x=Math.min(...xs), y=Math.min(...ys)
    const w=Math.max(...xs)-x, h=Math.max(...ys)-y
    const path=rings.map(r=>'M'+r.join(' L')+' Z').join(' ')
    const desc=seeds.find(s=>s[0]===id)?.[1] || name
    const [badgeX,badgeY]=({hall:[1481,735],dorm1:[1227,247],class31:[1607,580],class58:[1345,161],lake:[827,591]})[id]||[x+w,y]
    const [labelX,labelY]=({lake:[780,674],square:[1615,736],library:[1095,665],hall:[1515,744]})[id]||[x+w/2,y+h/2]
    return {
      id,name,type,desc,path,bounds:{x,y,w,h},badgeX,badgeY,
      color:palette[type],labelX,labelY,
      hitPath:id==='library' ? 'M'+rings[0].join(' L')+' Z' : path,
      items:[],
      get lostCount(){return this.items.filter(i=>i.status==='寻找中').length},
      get foundCount(){return this.items.length-this.lostCount}
    }
  })
  if(!withExamples) return blocks
  const byId = new Map(blocks.map(b=>[b.id,b]))
  seeds.forEach(([id,desc],index)=>{
    const name=byId.get(id)?.name
    for(const item of seedItems({id,name,desc},index)){
      // The original dormitory posts specify a numbered hall in their location.
      const target=id==='northStreetPosts'
        ? byId.get(item.place.endsWith('诚园路口') ? 'dorm8' : 'class55')
        : byId.get(id) || byId.get('dorm'+parseInt(item.place,10))
      target.items.push({...item,regionId:target.id,region:target.name})
    }
  })
  return blocks
}
export const campusBlocks=createBlocks()
