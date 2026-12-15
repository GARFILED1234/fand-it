export const categories = ['证件', '电子设备', '钥匙', '雨伞', '书籍']
const examples = [
  ['蓝色校园卡','白色学生证','黑色证件套'],
  ['白色蓝牙耳机','银色充电宝','黑色 U 盘'],
  ['小熊挂件钥匙','一串宿舍钥匙','自行车钥匙'],
  ['海蓝色折叠伞','透明长柄伞','米色遮阳伞'],
  ['高等数学笔记','线性代数教材','英语词汇手册']
]

// Deterministic fictional records. Dates use local wall time throughout the demo.
export function seedItems(block, index) {
  const sites = block.desc.split('、')
  return Array.from({length: 2 + index % 3}, (_, j) => {
    const k = (index + j * 2 + 1) % categories.length
    const date = new Date(Date.UTC(2026,11,14,17,45) - (index * 47 + j * 313) * 60000)
    return {
      id: block.id + '-' + j, regionId: block.id, region: block.name, example:true,
      name: examples[k][(index+j)%3], category: categories[k],
      place: sites[j%sites.length], time: date.toISOString().slice(0,16),
      contact: '站内号 TJU' + (1030 + index * 4 + j),
      kind: (index+j)%2 ? '招领' : '失物',
      status: j === 1 && index%3 !== 1 ? '已归还' : '寻找中'
    }
  })
}
