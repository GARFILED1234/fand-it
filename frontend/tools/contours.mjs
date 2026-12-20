import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

// The source is on a quarter-pixel grid. Relative h/v preserve each step exactly.
export function compileContours(data) {
  return data.map(([id, name, rings]) => {
    let left = Infinity,
      top = Infinity,
      right = -Infinity,
      bottom = -Infinity
    const parts = rings.map((ring) => {
      let d = ''
      for (const [i, [x, y]] of ring.entries()) {
        left = Math.min(left, x)
        top = Math.min(top, y)
        right = Math.max(right, x)
        bottom = Math.max(bottom, y)
        if (!i) {
          d += 'M' + x + ' ' + y
          continue
        }
        const [px, py] = ring[i - 1]
        if (x === px) d += 'v' + (y - py)
        else if (y === py) d += 'h' + (x - px)
        else d += 'L' + x + ' ' + y
      }
      return d + 'Z'
    })
    return [
      id,
      name,
      parts.join(''),
      left,
      top,
      right - left,
      bottom - top,
      id === 'library' ? parts[0] : null,
    ]
  })
}

export function campusContours() {
  const file = fileURLToPath(new URL('../src/data/campusContours.json', import.meta.url))
  const id = 'virtual:campus-paths'
  return {
    name: 'campus-paths',
    resolveId(source) {
      if (source === id) return '\0' + id
    },
    load(source) {
      if (source !== '\0' + id) return
      this.addWatchFile(file)
      return (
        'export default ' + JSON.stringify(compileContours(JSON.parse(readFileSync(file, 'utf8'))))
      )
    },
  }
}
