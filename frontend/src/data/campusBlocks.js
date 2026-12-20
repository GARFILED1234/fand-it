import contours from 'virtual:campus-paths'

export const palette = {
  教学楼: '#e27c76',
  宿舍楼: '#b5a3c9',
  食堂: '#27b0dd',
  广场: '#d3b175',
  湖泊河道: '#a6d3e6',
  功能场地: '#f2c471',
  桥梁: '#134f87',
  停车场: '#faf7d6',
}

function regionType(id) {
  if (id.startsWith('class') || id === 'hall') return '教学楼'
  if (id.startsWith('bridge')) return '桥梁'
  if (id.startsWith('lot')) return '停车场'

  if (id === 'liu' || id.startsWith('dorm')) return '宿舍楼'
  if (['qing', 'international', 'tang', 'lan', 'tao', 'zhu', 'ju', 'mei'].includes(id))
    return '食堂'
  if (['square', 'tianlin', 'shutian', 'thunder', 'garden'].includes(id)) return '广场'
  if (['lake', 'respect', 'dragon'].includes(id)) return '湖泊河道'
  return '功能场地'
}

export function createBlocks() {
  return contours.map(([id, name, path, x, y, w, h, hit]) => {
    const type = regionType(id)
    const [badgeX, badgeY] = {
      hall: [1481, 735],
      dorm1: [1227, 247],
      class31: [1607, 580],
      class58: [1345, 161],
      lake: [827, 591],
    }[id] || [x + w, y]
    const [labelX, labelY] = {
      lake: [780, 674],
      square: [1615, 736],
      library: [1095, 665],
      hall: [1515, 744],
    }[id] || [x + w / 2, y + h / 2]
    return {
      id,
      name,
      type,
      path,
      bounds: { x, y, w, h },
      badgeX,
      badgeY,
      color: palette[type],
      labelX,
      labelY,
      hitPath: hit || path,
      items: [],
      get lostCount() {
        return this.items.filter((i) => i.status === '寻找中').length
      },
      get foundCount() {
        return this.items.filter((i) => i.status === '已归还').length
      },
    }
  })
}
export const campusBlocks = createBlocks()
