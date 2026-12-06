import fs from 'node:fs'
import path from 'node:path'
import { describe, expect, it } from 'vitest'

const srcDir = import.meta.dirname
const read = (p) => fs.readFileSync(p, 'utf8')

const listCssModules = (dir) =>
  fs.readdirSync(dir, { withFileTypes: true }).flatMap(e => {
    const p = path.join(dir, e.name)
    if (e.isDirectory()) return listCssModules(p)
    return e.name.endsWith('.module.css') ? [p] : []
  })

describe('index.html', () => {
  const indexHtml = read(path.join(srcDir, '..', 'index.html'))

  it('UI は日本語なので lang は ja', () => {
    expect(indexHtml).toMatch(/<html[^>]*\slang="ja"/)
  })

  it('タブ名は雛形のままの "frontend" ではなくアプリ名', () => {
    expect(indexHtml).not.toMatch(/<title>\s*frontend\s*<\/title>/)
    expect(indexHtml).toMatch(/<title>\s*Trello Clone\s*<\/title>/)
  })
})

// css: false のため見た目はテストできないが、「outline を消したのに :focus の代替が無い」ことは文字列で検出できる。
describe('CSS Modules: outline: none を使うクラスには :focus のスタイルがある（#53）', () => {
  const files = listCssModules(srcDir)

  it('対象の CSS ファイルを読めている（一覧が空で素通りしない）', () => {
    expect(files.length).toBeGreaterThan(5)
  })

  for (const file of files) {
    it(path.relative(srcDir, file).split(path.sep).join('/'), () => {
      const css = read(file)
      const rules = [...css.matchAll(/([^{}]+)\{([^{}]*)\}/g)].map(m => ({ selector: m[1].trim(), body: m[2] }))
      const noOutline = rules.filter(r => /outline:\s*none/.test(r.body) && !r.selector.includes(':focus'))
      const missing = noOutline.filter(r => !rules.some(o => o.selector === `${r.selector}:focus`))
      expect(missing.map(r => r.selector)).toEqual([])
    })
  }
})
