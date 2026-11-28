export async function request(path, options = {}) {
  let response
  try { response = await fetch(path, options) } catch { throw new Error('Unable to connect. Check your connection and try again.') }
  const type = response.headers.get('content-type') || ''
  const data = type.includes('json') ? await response.json() : null
  if (!response.ok) {
    const error = new Error(data?.message || `Request failed (${response.status}).`)
    error.data = data
    throw error
  }
  return data
}
export const json = value => ({ 'Content-Type': 'application/json', ...value })
