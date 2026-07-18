import { apiRequest } from './apiClient'

export const db = Object.freeze({ type: 'spring-mysql' })

const randomId = () => crypto.randomUUID?.() || `${Date.now()}_${Math.random().toString(36).slice(2)}`
const refSnapshot = (reference, value) => ({ id: reference.id, exists: () => value != null, data: () => value })
const listSnapshot = (items) => ({
  docs: items.map((item) => refSnapshot({ id: item.id }, item)),
  empty: items.length === 0,
  size: items.length,
})

class FieldValue { constructor(type, value) { this.type = type; this.value = value } }
export const increment = (value) => new FieldValue('increment', value)
export const arrayUnion = (...value) => new FieldValue('arrayUnion', value)
export const arrayRemove = (...value) => new FieldValue('arrayRemove', value)
export const deleteField = () => new FieldValue('delete')
export const serverTimestamp = () => new Date().toISOString()

export const collection = (_database, collectionName) => ({ collectionName, id: collectionName, path: collectionName })
export const doc = (databaseOrCollection, collectionOrId, possibleId) => {
  const collectionName = databaseOrCollection?.collectionName || collectionOrId
  const id = databaseOrCollection?.collectionName ? (collectionOrId || randomId()) : (possibleId || randomId())
  return { collectionName, id, docId: id, path: `${collectionName}/${id}` }
}
export const where = (field, op, value) => ({ type: 'where', field, op, value })
export const orderBy = (field, dir = 'asc') => ({ type: 'orderBy', field, dir })
export const limit = (value) => ({ type: 'limit', value })
export const startAfter = (snapshot) => ({ type: 'startAfter', snapshot })
export const query = (reference, ...constraints) => ({
  ...reference,
  constraints: [...(reference.constraints || []), ...constraints],
})

const valueAt = (item, field) => field.split('.').reduce((value, key) => value?.[key], item)
const applyConstraints = (items, constraints = []) => {
  let result = [...items]
  constraints.filter(({ type }) => type === 'where').forEach(({ field, op, value }) => {
    result = result.filter((item) => {
      const current = valueAt(item, field)
      if (op === '==') return current === value
      if (op === '>=') return current >= value
      if (op === '<=') return current <= value
      if (op === '>') return current > value
      if (op === '<') return current < value
      if (op === 'in') return value.includes(current)
      if (op === 'array-contains') return Array.isArray(current) && current.includes(value)
      return true
    })
  })
  constraints.filter(({ type }) => type === 'orderBy').reverse().forEach(({ field, dir }) => {
    result.sort((left, right) => {
      const a = valueAt(left, field)
      const b = valueAt(right, field)
      if (a == null) return 1
      if (b == null) return -1
      return (a < b ? -1 : a > b ? 1 : 0) * (dir === 'desc' ? -1 : 1)
    })
  })
  const cursor = constraints.find(({ type }) => type === 'startAfter')?.snapshot
  if (cursor) result = result.slice(Math.max(0, result.findIndex(({ id }) => id === cursor.id) + 1))
  const maximum = constraints.find(({ type }) => type === 'limit')?.value
  return maximum ? result.slice(0, maximum) : result
}

const resolveFields = (current, changes) => {
  const next = { ...current }
  Object.entries(changes).forEach(([key, value]) => {
    if (!(value instanceof FieldValue)) next[key] = value
    else if (value.type === 'delete') delete next[key]
    else if (value.type === 'increment') next[key] = Number(next[key] || 0) + Number(value.value)
    else if (value.type === 'arrayUnion') next[key] = [...new Set([...(next[key] || []), ...value.value])]
    else if (value.type === 'arrayRemove') next[key] = (next[key] || []).filter((item) => !value.value.includes(item))
  })
  return next
}

export const getDoc = async (reference) => {
  try { return refSnapshot(reference, await apiRequest(`/data/${reference.collectionName}/${encodeURIComponent(reference.id)}`)) }
  catch (error) { if (error.status === 404) return refSnapshot(reference, null); throw error }
}
export const getDocs = async (reference) => {
  const items = await apiRequest(`/data/${reference.collectionName}`)
  return listSnapshot(applyConstraints(items, reference.constraints))
}
export const setDoc = async (reference, data, options = {}) => {
  let resolved = data
  const hasFieldValues = Object.values(data).some((value) => value instanceof FieldValue)
  if (hasFieldValues) {
    const existing = options.merge ? (await getDoc(reference)).data() || {} : {}
    resolved = resolveFields(existing, data)
  }
  return apiRequest(`/data/${reference.collectionName}/${encodeURIComponent(reference.id)}`, {
    method: 'PUT', body: JSON.stringify({ data: resolved, merge: hasFieldValues ? false : Boolean(options.merge) }),
  })
}
export const updateDoc = (reference, data) => setDoc(reference, data, { merge: true })
export const deleteDoc = (reference) => apiRequest(`/data/${reference.collectionName}/${encodeURIComponent(reference.id)}`, { method: 'DELETE' })

export const runTransaction = async (_database, handler) => {
  const operations = []
  const transaction = {
    get: getDoc,
    set: (reference, data, options = {}) => { operations.push({ type: 'set', reference, data, merge: Boolean(options.merge) }); return transaction },
    update: (reference, data) => { operations.push({ type: 'set', reference, data, merge: true }); return transaction },
    delete: (reference) => { operations.push({ type: 'delete', reference }); return transaction },
  }
  const result = await handler(transaction)
  const payload = []
  for (const operation of operations) {
    let data = operation.data
    const hasFieldValues = data && Object.values(data).some((value) => value instanceof FieldValue)
    if (hasFieldValues) {
      const current = operation.merge ? (await getDoc(operation.reference)).data() || {} : {}
      data = resolveFields(current, data)
    }
    payload.push({ type: operation.type, collectionName: operation.reference.collectionName,
      documentId: operation.reference.id, data, merge: hasFieldValues ? false : operation.merge })
  }
  if (payload.length) await apiRequest('/data/batch', { method: 'POST', body: JSON.stringify(payload) })
  return result
}

export const onSnapshot = (reference, callback, onError) => {
  let active = true
  Promise.resolve(reference.docId ? getDoc(reference) : getDocs(reference))
    .then((snapshot) => { if (active) callback(snapshot) })
    .catch((error) => { if (active) onError?.(error) })
  return () => { active = false }
}
