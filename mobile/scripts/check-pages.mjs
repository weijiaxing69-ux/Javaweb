import { existsSync, readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import path from 'node:path'

const root = fileURLToPath(new URL('../', import.meta.url))
const pagesConfig = JSON.parse(readFileSync(path.join(root, 'pages.json'), 'utf8'))
const registered = new Set(pagesConfig.pages.map(page => page.path))
const expected = [
  'pages/modules/recognition/samples/list',
  'pages/modules/recognition/samples/detail',
  'pages/modules/recognition/samples/create',
  'pages/modules/recognition/samples/edit',
  'pages/modules/recognition/observations/list',
  'pages/modules/recognition/observations/detail',
  'pages/modules/recognition/observations/create',
  'pages/modules/recognition/observations/edit'
]

const missing = expected.filter(page => !registered.has(page) || !existsSync(path.join(root, `${page}.vue`)))
if (missing.length) {
  console.error(`Missing or unregistered recognition pages:\n${missing.join('\n')}`)
  process.exit(1)
}

console.log('8 recognition pages verified')
