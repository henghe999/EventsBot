/* Zero-purple 4-band grouping palette:
   yellow (#F7DF72) -> green (#A8CC7A) -> blue (#9EC5E8) -> terracotta (#F0B089) */

export const RATING_BANDS = [
  {
    key: 'foundation',
    name: '基础档',
    min: 0,
    max: 499.99,
    nextThreshold: 500,
    bandClass: 'band-yellow',
    summary: '行列式与矩阵基础',
    rangeLabel: '0–499',
  },
  {
    key: 'steady',
    name: '稳健档',
    min: 500,
    max: 999.99,
    nextThreshold: 1000,
    bandClass: 'band-green',
    summary: '方程组与向量空间',
    rangeLabel: '500–999',
  },
  {
    key: 'advanced',
    name: '深入档',
    min: 1000,
    max: 1799.99,
    nextThreshold: 1800,
    bandClass: 'band-blue',
    summary: '特征值与正交变换',
    rangeLabel: '1000–1799',
  },
  {
    key: 'master',
    name: '高阶档',
    min: 1800,
    max: 3000,
    nextThreshold: null,
    bandClass: 'band-terracotta',
    summary: '二次型与综合证明',
    rangeLabel: '1800–3000',
  },
]

export const CHAPTER_MAP = {
  DET: { code: 'DET', name: '行列式', bandClass: 'band-yellow' },
  MAT: { code: 'MAT', name: '矩阵运算', bandClass: 'band-yellow' },
  LES: { code: 'LES', name: '线性方程组', bandClass: 'band-green' },
  VEC: { code: 'VEC', name: '向量空间', bandClass: 'band-green' },
  EIG: { code: 'EIG', name: '特征值与特征向量', bandClass: 'band-blue' },
  QUAD: { code: 'QUAD', name: '二次型', bandClass: 'band-terracotta' },
}

export const CHAPTER_LIST = Object.values(CHAPTER_MAP)

export function getRatingBand(rating) {
  const value = Math.max(0, Number(rating) || 0)
  for (let i = RATING_BANDS.length - 1; i >= 0; i -= 1) {
    if (value >= RATING_BANDS[i].min) {
      return RATING_BANDS[i]
    }
  }
  return RATING_BANDS[0]
}

export function getNextBandGap(rating) {
  const value = Math.max(0, Number(rating) || 0)
  const current = getRatingBand(value)
  if (!current.nextThreshold) {
    return null
  }
  const nextIndex = RATING_BANDS.findIndex((b) => b.key === current.key) + 1
  const nextBand = RATING_BANDS[nextIndex]
  return {
    nextName: nextBand?.name || '',
    gap: Math.max(0, current.nextThreshold - value),
  }
}

export function getChapterMeta(code) {
  const normalized = String(code || '').toUpperCase()
  return (
    CHAPTER_MAP[normalized] || {
      code: normalized || '-',
      name: normalized || '未分类',
      bandClass: 'band-yellow',
    }
  )
}

/**
 * Maps an answered item into one of the three strict square judgment tiles:
 * - green: correct with full time score (timeScore >= 25 or usedSeconds <= fullTimeSeconds)
 * - yellow: correct with decayed / zero time score
 * - gray: wrong
 */
export function getJudgmentTile(item, fullTimeSeconds = 60) {
  if (!item) {
    return 'empty'
  }
  if (!item.isCorrect) {
    return 'gray'
  }
  const timeScore = item.timeScore !== undefined && item.timeScore !== null ? Number(item.timeScore) : null
  if (timeScore !== null) {
    return timeScore >= 24.99 ? 'green' : 'yellow'
  }
  const used = Number(item.usedSeconds ?? 0)
  return used <= fullTimeSeconds ? 'green' : 'yellow'
}
