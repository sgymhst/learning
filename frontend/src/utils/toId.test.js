import { describe, expect, it } from 'vitest'
import { toId } from './toId'

describe('toId', () => {
  it('数字の文字列は整数に変換する', () => {
    expect(toId('12')).toBe(12)
    expect(toId('0')).toBe(0)
  })

  it('undefined / null / 空文字は NaN ではなく null を返す', () => {
    expect(toId(undefined)).toBeNull()
    expect(toId(null)).toBeNull()
    expect(toId('')).toBeNull()
  })

  it('数値でない文字列・小数は null を返す', () => {
    expect(toId('abc')).toBeNull()
    expect(toId('1.5')).toBeNull()
  })
})
