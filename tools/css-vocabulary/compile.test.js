import test from 'node:test'
import assert from 'node:assert/strict'
import { compile } from './compile.js'

function fixture(syntax) {
  return compile({
    properties: { sample: { name: 'sample', syntax }, other: { name: 'other', syntax: 'ok | <length>' } },
    types: {
      recursive: { syntax: '<recursive> | finish' },
      'foo for sample': { syntax: 'scoped' },
      foo: { syntax: 'global' }
    },
    functions: { 'call() for sample': { name: 'call()' } }
  })
}

test('first terms respect sequences, alternatives, multipliers and unordered groups', () => {
  const { properties: { sample } } = fixture("a? [ b | c ] d | [ e && f ] | [ g || h ] | <'other'>")
  assert.deepEqual(sample.keywords, ['a', 'b', 'c', 'e', 'f', 'g', 'h', 'ok'])
  assert.deepEqual(sample.types, ['length'])
})

test('function arguments and trailing terms stay out of property completion', () => {
  const { properties: { sample } } = fixture('fn( a | b ) | <call()> | <foo>')
  assert.deepEqual(sample.functions, ['call', 'fn'])
  assert.deepEqual(sample.keywords, ['scoped'])
})

test('cycles and unresolved names preserve usable alternatives', () => {
  const { properties: { sample }, report } = fixture('<recursive> | <missing> | safe')
  assert.deepEqual(sample.keywords, ['finish', 'safe'])
  assert.deepEqual(report.cycles, ['<recursive>'])
  assert.deepEqual(report.unresolved, ['<missing>'])
})
