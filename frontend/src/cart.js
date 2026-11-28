export function addItem(items, product) {
  const existing = items.find(item => item.id === product.id)
  if (existing) return items.map(item => item.id === product.id ? { ...item, quantity: item.quantity + 1 } : item)
  return [...items, { ...product, quantity: 1 }]
}
export function changeQuantity(items, id, quantity) {
  return items.flatMap(item => item.id !== id ? [item] : quantity > 0 ? [{ ...item, quantity }] : [])
}
export function applyPrices(items, prices) {
  return items.map(item => {
    const price = prices.find(value => value.productId === item.id)
    return price ? { ...item, price: price.unitPrice } : item
  })
}
