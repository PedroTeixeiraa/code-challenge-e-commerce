export function cents(value) {
  const [whole, fractional = ''] = String(value).split('.')
  return BigInt(whole) * 100n + BigInt((fractional + '00').slice(0, 2))
}
export function formatMoney(value) {
  const whole = (value / 100n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ',')
  return `$${whole}.${(value % 100n).toString().padStart(2, '0')}`
}
