import assert from 'node:assert/strict'
import test from 'node:test'
import { cents, formatMoney } from './money.js'

test('converts decimal price strings to integer cents', () => {
  assert.equal(cents('19.99'), 1999n)
})

test('formats large integer-cent totals with grouping and two decimals', () => {
  assert.equal(formatMoney(123456789n), '$1,234,567.89')
})
