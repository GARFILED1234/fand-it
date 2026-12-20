const descriptionLimit = 300
const labels = { title: '标题', color: '颜色', description: '描述', categoryId: '类别' }

// 地点与正文共用接口的 300 字上限，计数方式与 textarea.maxLength 一致。
export function descriptionBudget(building, description) {
  const prefix = building ? '【' + building + '】' : ''
  const remaining = Math.max(0, descriptionLimit - prefix.length)
  return { prefix, remaining, excess: Math.max(0, description.length - remaining) }
}

// 只裁剪新采纳的建议，切换地点时保留手填原文。
function fitDescription(text, limit) {
  return text
    .slice(0, limit)
    .replace(/[\uD800-\uDBFF]$/, '')
    .trimEnd()
}

export function planSuggestion(draft, fields, { categoryChosen, mode }) {
  const changes = {}
  const skipped = []
  const messages = []
  const { remaining } = descriptionBudget(draft.building, draft.description)

  for (const [field, label] of Object.entries(labels)) {
    const value = fields[field]
    if (value == null) continue
    const filled = field === 'categoryId' ? categoryChosen : draft[field].trim() !== ''
    if (mode === 'all' && filled) {
      skipped.push(label)
      continue
    }
    if (field !== 'description') {
      changes[field] = value
      continue
    }

    changes.description = fitDescription(value, remaining)
    if (value.length > remaining) {
      messages.push('已为地点预留字数，建议描述已缩短至 ' + changes.description.length + ' 字。')
    }
  }
  if (skipped.length) messages.push('已保留' + skipped.join('、') + '。如需替换，请逐项采纳。')
  return { changes, notice: messages.join(' ') }
}
