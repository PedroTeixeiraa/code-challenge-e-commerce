import React, { useCallback, useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import { request, json } from './api'
import { addItem, changeQuantity, applyPrices } from './cart'
import { cents, formatMoney } from './money'
import './styles.css'

const money = value => formatMoney(cents(value))
const blank = { name: '', sku: '', description: '', category: '', price: '', stock: '', weightKg: '' }
const initialCart = () => { try { return JSON.parse(localStorage.getItem('market-cart')) || [] } catch { return [] } }
const initialKey = () => localStorage.getItem('market-key') || crypto.randomUUID()

function App() {
  const [view, setView] = useState('shop')
  const [products, setProducts] = useState([])
  const [page, setPage] = useState(0)
  const [pages, setPages] = useState(0)
  const [total, setTotal] = useState(0)
  const [query, setQuery] = useState('')
  const [activeQuery, setActiveQuery] = useState('')
  const [form, setForm] = useState(null)
  const [cart, setCart] = useState(initialCart)
  const [key, setKey] = useState(initialKey)
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)
  const [file, setFile] = useState(null)
  const [job, setJob] = useState(null)
  const [pollAttempt, setPollAttempt] = useState(0)
  const [prices, setPrices] = useState(null)
  const [order, setOrder] = useState(null)
  const [cartBump, setCartBump] = useState(false)

  const refresh = useCallback(async () => {
    try {
      const data = await request(`/api/products?query=${encodeURIComponent(activeQuery)}&page=${page}&size=12`)
      setProducts(data.content || [])
      setPages(data.totalPages || 0)
      setTotal(data.totalElements || 0)
    } catch (error) { setMessage({ type: 'error', text: error.message }) }
  }, [activeQuery, page])
  useEffect(() => { refresh() }, [refresh])
  useEffect(() => { localStorage.setItem('market-cart', JSON.stringify(cart)) }, [cart])
  useEffect(() => { localStorage.setItem('market-key', key) }, [key])
  useEffect(() => {
    if (!job?.id || !['QUEUED', 'PROCESSING'].includes(job.status)) return
    const timer = setTimeout(async () => {
      try { const updated = await request(`/api/imports/${job.id}`); setJob(updated); if (updated.status === 'SUCCEEDED') refresh() }
      catch (error) { setMessage({ type: 'error', text: `${error.message} Retrying import status shortly.` }); setPollAttempt(attempt => attempt + 1) }
    }, pollAttempt ? 5000 : 1000)
    return () => clearTimeout(timer)
  }, [job, refresh, pollAttempt])

  function updateCart(next) { setCart(next); setKey(crypto.randomUUID()); setPrices(null); setOrder(null) }
  function addProduct(product) {
    updateCart(addItem(cart, product))
    setCartBump(true)
    window.setTimeout(() => setCartBump(false), 420)
    setMessage({ type: 'success', text: `${product.name} added to your cart.` })
  }
  function search(event) { event.preventDefault(); setPage(0); setActiveQuery(query.trim()) }
  async function saveProduct(event) {
    event.preventDefault(); setBusy(true); setMessage(null)
    const payload = { name: form.name, sku: form.sku, description: form.description || null, category: form.category || null, price: form.price, stock: Number(form.stock), weightKg: form.weightKg === '' || form.weightKg == null ? null : form.weightKg, ...(form.id ? { version: form.version } : {}) }
    try {
      await request(form.id ? `/api/products/${form.id}` : '/api/products', { method: form.id ? 'PUT' : 'POST', headers: json(), body: JSON.stringify(payload) })
      setForm(null); setMessage({ type: 'success', text: form.id ? 'Product updated.' : 'Product created.' }); await refresh()
    } catch (error) { setMessage({ type: 'error', text: error.message }) } finally { setBusy(false) }
  }
  async function removeProduct(product) {
    if (!window.confirm(`Remove ${product.name} from the catalog? Its SKU will remain reserved.`)) return
    try { await request(`/api/products/${product.id}`, { method: 'DELETE' }); setMessage({ type: 'success', text: 'Product removed from the catalog.' }); await refresh() }
    catch (error) { setMessage({ type: 'error', text: error.message }) }
  }
  async function upload(event) {
    event.preventDefault(); if (!file) return
    setBusy(true); setMessage(null); setJob(null)
    try { const body = new FormData(); body.append('file', file); setJob(await request('/api/imports', { method: 'POST', body })) }
    catch (error) { setMessage({ type: 'error', text: error.message }) } finally { setBusy(false) }
  }
  async function checkout() {
    if (!cart.length) return
    setBusy(true); setMessage(null)
    try {
      const result = await request('/api/orders', { method: 'POST', headers: json({ 'Idempotency-Key': key }), body: JSON.stringify({ items: cart.map(item => ({ productId: item.id, quantity: item.quantity, unitPrice: item.price })) }) })
      setOrder(result); setCart([]); setKey(crypto.randomUUID()); setPrices(null); await refresh()
    } catch (error) {
      if (error.data?.code === 'PRICE_CHANGED' && Array.isArray(error.data.items)) setPrices(error.data.items)
      else setMessage({ type: 'error', text: error.message })
    } finally { setBusy(false) }
  }
  const count = cart.reduce((sum, item) => sum + item.quantity, 0)
  const totalCents = cart.reduce((sum, item) => sum + cents(item.price) * BigInt(item.quantity), 0n)
  return <div className="app"><header className="header"><button className="wordmark" onClick={() => setView('shop')} aria-label="Fieldwork Market home"><span className="mark">F</span><span>fieldwork<small>MARKET</small></span></button><nav aria-label="Main navigation"><button className={view === 'shop' ? 'nav active' : 'nav'} onClick={() => setView('shop')}>Shop</button><button className={view === 'admin' ? 'nav active' : 'nav'} onClick={() => setView('admin')}>Manage products</button><button className={view === 'import' ? 'nav active' : 'nav'} onClick={() => setView('import')}>Import</button></nav><button className={`cart-link${cartBump ? ' cart-bump' : ''}`} onClick={() => setView('cart')}>Cart <span>{count}</span></button></header>
  <main className="main">{message && <div role="status" className={`notice ${message.type}`}><span>{message.text}</span><button aria-label="Dismiss message" onClick={() => setMessage(null)}>×</button></div>}
  {view === 'shop' && <><section className="hero"><div className="hero-copy"><p className="eyebrow">FIELDWORK MARKET · EVERYDAY GOODS</p><h1>Useful things.<br/><span>Chosen well.</span></h1><p>Considered essentials for the everyday.</p><a href="#catalog" className="hero-link">Explore the collection <span>↓</span></a></div><div className="hero-note"><span className="hero-note-label">THE COLLECTION</span><span className="hero-note-count">{total.toString().padStart(2, '0')}</span><span className="hero-note-caption">products, ready to explore</span></div></section><section id="catalog"><div className="section-head"><div><p className="eyebrow">THE COLLECTION</p><h2>Browse products <span className="muted-count">{total}</span></h2></div><Search query={query} setQuery={setQuery} search={search}/></div><Products products={products} onAdd={addProduct}/><Pagination page={page} pages={pages} setPage={setPage}/></section></>}
  {view === 'admin' && <section><div className="page-title"><div><p className="eyebrow">PRODUCT MANAGEMENT</p><h1>Manage your catalog.</h1><p>Create, update or remove products from your store.</p></div><button className="primary" onClick={() => {setForm(blank); setMessage(null)}}>+ Add product</button></div><div className="toolbar"><Search query={query} setQuery={setQuery} search={search}/><button className="text-button" onClick={() => setView('import')}>Import products ↗</button></div><div className="table-wrap"><table><thead><tr><th>Product</th><th>SKU</th><th>Category</th><th>Price</th><th>Stock</th><th><span className="sr-only">Actions</span></th></tr></thead><tbody>{products.map(product => <tr key={product.id}><td><strong>{product.name}</strong></td><td className="mono">{product.sku}</td><td>{product.category || '—'}</td><td>{money(product.price)}</td><td>{product.stock}</td><td><div className="table-actions"><button onClick={() => setForm({ ...product, weightKg: product.weightKg ?? '' })}>Edit</button><button onClick={() => removeProduct(product)}>Remove</button></div></td></tr>)}</tbody></table>{!products.length && <Empty>No products found. Add one or import a CSV to get started.</Empty>}</div><Pagination page={page} pages={pages} setPage={setPage}/></section>}
  {view === 'import' && <section className="narrow"><p className="eyebrow">PRODUCT MANAGEMENT / IMPORT</p><h1>Bring your products in.</h1><p className="lead">Upload a CSV to create products in your catalog.</p><div className="panel"><h2>Import products</h2><p>Only new products can be imported. If any row has an error or an existing SKU, no products will be added.</p><p className="hint">CSV only · Maximum 5 MB and 10,000 nonempty rows</p><form onSubmit={upload}><label htmlFor="csv">Choose a CSV file</label><input id="csv" type="file" accept=".csv,text/csv" onChange={event => setFile(event.target.files[0] || null)}/><button className="primary" disabled={!file || busy || ['QUEUED','PROCESSING'].includes(job?.status)}>{busy ? 'Uploading…' : 'Import products'}</button></form></div>{job && <div className="panel job" aria-live="polite"><p className="eyebrow">IMPORT STATUS</p><h2>{({QUEUED:'Waiting to process',PROCESSING:'Processing your file',SUCCEEDED:'Import complete',REJECTED:'Import needs attention',FAILED:'Import failed',INTERRUPTED:'Import interrupted'})[job.status] || job.status}</h2><p>{job.status === 'SUCCEEDED' ? `${job.importedCount ?? 0} products added to your catalog.` : ['QUEUED','PROCESSING'].includes(job.status) ? 'You can wait here while we check the file.' : 'No products were imported. Correct the file and upload it again.'}</p>{job.errors?.length > 0 && <ul className="error-list">{job.errors.map((error, index) => <li key={index}><strong>{error.line ? `Line ${error.line}` : 'File'}{error.sku ? ` · ${error.sku}` : ''}</strong><span>{error.field ? `${error.field}: ` : ''}{error.message}</span></li>)}</ul>}</div>}</section>}
  {view === 'cart' && <section className="narrow"><p className="eyebrow">YOUR ORDER</p><h1>Your cart <span className="muted-count">{count}</span></h1>{order ? <div className="panel"><h2>Order confirmed.</h2><p>Your simulated payment was approved. Order {order.id}</p><p className="order-total">{money(order.total)}</p><button className="primary" onClick={() => {setOrder(null);setView('shop')}}>Continue shopping</button></div> : !cart.length ? <div className="panel"><h2>Your cart is empty.</h2><p>Explore the collection to find something you like.</p><button className="primary" onClick={() => setView('shop')}>Browse products</button></div> : <><div className="cart-items">{cart.map(item => <div className="cart-item" key={item.id}><div className="cart-icon" aria-hidden="true">✳</div><div className="cart-description"><strong>{item.name}</strong><small>{item.sku} · {money(item.price)} each</small><button className="text-button" onClick={() => updateCart(changeQuantity(cart,item.id,0))}>Remove</button></div><label className="quantity">Qty <input type="number" min="1" step="1" value={item.quantity} onChange={event => {const n = Number(event.target.value); if(Number.isInteger(n) && n > 0) updateCart(changeQuantity(cart,item.id,n))}}/></label><strong>{formatMoney(cents(item.price) * BigInt(item.quantity))}</strong></div>)}</div>{prices && <div className="notice warning"><div><strong>Prices have changed</strong><p>Review the updated prices before placing your order.</p>{prices.map(price => <p key={price.productId}>{cart.find(item => item.id === price.productId)?.name || 'Product'}: {money(price.unitPrice)}</p>)}<button className="text-button" onClick={() => {setCart(applyPrices(cart, prices)); setPrices(null); setKey(crypto.randomUUID())}}>Accept updated prices</button></div></div>}<div className="summary"><div><span>Order total</span><strong>{formatMoney(totalCents)}</strong></div><p>Payment is simulated. No card details are needed.</p><button className="primary wide" disabled={busy || !!prices} onClick={checkout}>{busy ? 'Placing order…' : 'Place order'}</button></div></>}</section>}
  </main><footer><div><strong>fieldwork market</strong><span>Thoughtful things for everyday life.</span></div><span>© {new Date().getFullYear()} Fieldwork Market</span></footer>
  {form && <div className="overlay" onClick={() => setForm(null)}><div className="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title" onClick={event => event.stopPropagation()}><div className="modal-head"><div><p className="eyebrow">PRODUCT DETAILS</p><h2 id="modal-title">{form.id ? 'Edit product' : 'Add product'}</h2></div><button className="close" onClick={() => setForm(null)} aria-label="Close">×</button></div>{message?.type === 'error' && <div className="notice error" role="alert">{message.text}</div>}<form onSubmit={saveProduct} className="form-grid">{[['name','Name','text',true],['sku','SKU','text',true],['category','Category','text',false],['price','Price (USD)','number',true],['stock','Stock','number',true],['weightKg','Weight (kg)','number',false]].map(([name,label,type,required]) => <label key={name}>{label}{!required && <span> optional</span>}<input required={required} disabled={name === 'sku' && !!form.id} type={type} min={type==='number'?'0':undefined} step={name==='price'?'0.01':name==='weightKg'?'any':undefined} value={form[name] ?? ''} onChange={event => setForm({...form,[name]:event.target.value})}/></label>)}<label className="full">Description <span>optional</span><textarea rows="3" value={form.description ?? ''} onChange={event => setForm({...form,description:event.target.value})}/></label><div className="modal-actions full"><button type="button" className="secondary" onClick={() => setForm(null)}>Cancel</button><button className="primary" disabled={busy}>{busy ? 'Saving…' : 'Save product'}</button></div></form></div></div>}
  </div>
}
function Search({query,setQuery,search}) { return <form className="search" onSubmit={search}><label className="sr-only" htmlFor="search">Search products</label><span aria-hidden="true">⌕</span><input id="search" placeholder="Search name, SKU or category" value={query} onChange={event => setQuery(event.target.value)}/><button type="submit">Search</button></form> }
function Products({products,onAdd}) { const [addedId, setAddedId] = useState(null); const timers = React.useRef({}); useEffect(() => () => Object.values(timers.current).forEach(clearTimeout), []); return products.length ? <div className="grid">{products.map((product,index) => <article className="product" key={product.id}><div className={`product-art art-${index%4}`}><span>{product.category || 'Everyday'}</span><div aria-hidden="true">{['✳','◌','◇','◒'][index%4]}</div><small>{product.sku}</small></div><div className="product-info"><div><h3>{product.name}</h3><p>{product.description || 'A useful find for every day.'}</p></div><strong>{money(product.price)}</strong></div><button className={`add${addedId === product.id ? ' added' : ''}`} disabled={product.stock <= 0} onClick={() => { onAdd(product); setAddedId(product.id); clearTimeout(timers.current[product.id]); timers.current[product.id] = setTimeout(() => setAddedId(current => current === product.id ? null : current), 1000) }}>{product.stock <= 0 ? 'Out of stock' : addedId === product.id ? 'Added to cart' : 'Add to cart'} <span>{product.stock > 0 ? addedId === product.id ? '✓' : '+' : '—'}</span></button></article>)}</div> : <Empty>No products found. Try another search or add products in the management area.</Empty> }
function Pagination({page,pages,setPage}) { return pages > 1 && <div className="pagination"><button className="secondary" disabled={page===0} onClick={() => setPage(page-1)}>← Previous</button><span>Page {page+1} of {pages}</span><button className="secondary" disabled={page+1>=pages} onClick={() => setPage(page+1)}>Next →</button></div> }
function Empty({children}) { return <div className="empty">{children}</div> }

createRoot(document.getElementById('root')).render(<App/>)
