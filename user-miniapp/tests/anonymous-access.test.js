const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const test = require('node:test')

const APP_ROOT = path.resolve(__dirname, '..')

function collectSourceFiles(directory) {
  return fs.readdirSync(directory, { withFileTypes: true }).flatMap(entry => {
    const absolutePath = path.join(directory, entry.name)
    if (entry.isDirectory()) {
      if (entry.name === 'tests') return []
      return collectSourceFiles(absolutePath)
    }
    return /\.(js|wxml|json)$/.test(entry.name) ? [absolutePath] : []
  })
}

test('user miniapp remains anonymous and has no driver authentication dependency', () => {
  const source = collectSourceFiles(APP_ROOT)
    .map(file => fs.readFileSync(file, 'utf8'))
    .join('\n')

  assert.doesNotMatch(source, /wx\.login\s*\(/)
  assert.doesNotMatch(source, /getPhoneNumber|bindgetphonenumber/)
  assert.doesNotMatch(source, /X-Driver-Token|driverInfo|loginToken/)
})
