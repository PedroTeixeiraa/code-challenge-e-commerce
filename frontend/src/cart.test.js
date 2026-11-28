import assert from 'node:assert/strict'
import test from 'node:test'
import { addItem, applyPrices, changeQuantity } from './cart.js'

test('adding an existing product increments its quantity without duplicating it', () => {
  const items = [{ id: 'p-1', name: 'Bag', quantity: 1 }]

  assert.deepEqual(addItem(items, { id: 'p-1', name: 'Bag' }), [
    { id: 'p-1', name: 'Bag', quantity: 2 },
  ])
})

test('changing quantity to zero removes the product from the cart', () => {
  const items = [{ id: 'p-1', quantity: 2 }, { id: 'p-2', quantity: 1 }]

  assert.deepEqual(changeQuantity(items, 'p-1', 0), [{ id: 'p-2', quantity: 1 }])
})

test('applying checkout prices updates only products returned by the server', () => {
  const items = [
    { id: 'p-1', price: '10.00', quantity: 1 },
    { id: 'p-2', price: '5.00', quantity: 2 },
  ]

  assert.deepEqual(applyPrices(items, [{ productId: 'p-1', unitPrice: '12.00' }]), [
    { id: 'p-1', price: '12.00', quantity: 1 },
    { id: 'p-2', price: '5.00', quantity: 2 },
  ])
})
