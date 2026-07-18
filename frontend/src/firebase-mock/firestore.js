const API_BASE_URL = 'http://localhost:8080/api';

// Helper to get authorization headers
const getHeaders = () => {
  const token = localStorage.getItem('auth_token');
  const headers = { 'Content-Type': 'application/json' };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  return headers;
};

// Log errors during API calls
const logApiError = (msg, err) => {
  console.warn(`[FirestoreMock] ${msg}:`, err);
};

// Database structure
const localDb = {
  users: {},
  customers: {},
  dailyCollectionAccounts: {},
  dailyCollections: {},
  dailyCollectionSummary: {},
  bachatAccounts: {},
  bachatCollections: {},
  bachatPenalties: {},
  bachatClosures: {},
  bachatSummary: {},
  customerFinancials: {},
  loanAccounts: {},
  loanSummary: {},
  loans: {},
  emiPayments: {},
  fdAccounts: {},
  notifications: {},
  dailySummaries: {},
  penalties: {},
  financeEntries: {},
  systemCounters: {},
  settings: {},
};

// Load initial values from localStorage for non-backend collections
const LOCAL_STORAGE_COLLECTIONS = [
  'users',
  'dailyCollectionAccounts',
  'dailyCollections',
  'dailyCollectionSummary',
  'bachatPenalties',
  'customerFinancials',
  'loanAccounts',
  'loanSummary',
  'loans',
  'emiPayments',
  'fdAccounts',
  'notifications',
  'dailySummaries',
  'penalties',
  'financeEntries',
  'systemCounters',
  'settings',
];

const loadFromLocalStorage = () => {
  LOCAL_STORAGE_COLLECTIONS.forEach(col => {
    const data = localStorage.getItem(`db_${col}`);
    if (data) {
      try {
        localDb[col] = JSON.parse(data);
      } catch (e) {
        localDb[col] = {};
      }
    }
  });
};

const saveToLocalStorage = (col) => {
  if (LOCAL_STORAGE_COLLECTIONS.includes(col)) {
    localStorage.setItem(`db_${col}`, JSON.stringify(localDb[col]));
  }
};

loadFromLocalStorage();

// Registered real-time listeners
const listeners = {};

export function onSnapshot(queryOrRef, onNext, onError) {
  const collectionName = queryOrRef.collectionName;
  const docId = queryOrRef.docId;
  const isQuery = queryOrRef.isQuery;
  const id = Math.random().toString(36).substring(2, 9);

  if (!listeners[collectionName]) {
    listeners[collectionName] = [];
  }

  const listener = {
    id,
    queryOrRef,
    callback: onNext,
  };

  listeners[collectionName].push(listener);

  // Initial trigger
  setTimeout(async () => {
    // If it's a backend collection, trigger a fetch in the background
    if (['customers', 'bachatAccounts', 'bachatCollections', 'bachatSummary'].includes(collectionName)) {
      await syncCollectionWithBackend(collectionName);
    }
    triggerListener(listener);
  }, 0);

  // Return unsubscribe function
  return () => {
    listeners[collectionName] = listeners[collectionName].filter(l => l.id !== id);
  };
}

const triggerListener = (listener) => {
  const { queryOrRef, callback } = listener;
  const collectionName = queryOrRef.collectionName;

  if (queryOrRef.docId) {
    // Document Listener
    const docData = localDb[collectionName]?.[queryOrRef.docId] || null;
    callback({
      id: queryOrRef.docId,
      exists: () => docData !== null,
      data: () => docData,
    });
  } else {
    // Query/Collection Listener
    let items = Object.values(localDb[collectionName] || {});
    if (queryOrRef.isQuery) {
      items = applyQueryConstraints(items, queryOrRef.constraints);
    }
    callback({
      docs: items.map(item => ({
        id: item.id || item.customerId || item.accountId || '',
        exists: () => true,
        data: () => item,
      })),
      empty: items.length === 0,
      size: items.length,
    });
  }
};

const triggerCollectionListeners = (collectionName) => {
  if (listeners[collectionName]) {
    listeners[collectionName].forEach(triggerListener);
  }
};

// Sync with Spring Boot REST API
const syncCollectionWithBackend = async (collectionName) => {
  try {
    const headers = getHeaders();
    if (collectionName === 'customers') {
      const response = await fetch(`${API_BASE_URL}/customers?size=100`, { headers });
      if (response.ok) {
        const result = await response.json();
        const content = result.data?.content || [];
        const newCustomers = {};
        content.forEach(cust => {
          newCustomers[cust.customerId] = {
            id: cust.customerId,
            customerId: cust.customerId,
            fullName: cust.fullName,
            shopName: cust.shopName || '',
            ownerName: cust.ownerName || '',
            mobile: cust.mobile,
            alternateMobile: cust.alternateMobile || '',
            address: cust.address,
            aadhaarNumber: cust.aadhaarNumber || '',
            panNumber: cust.panNumber || '',
            photoUrl: cust.photoUrl || '',
            photo: cust.photoUrl || '',
            status: cust.status?.toLowerCase() || 'active',
            notes: cust.notes || '',
            createdAt: cust.createdAt,
            updatedAt: cust.updatedAt,
          };
        });
        localDb.customers = newCustomers;
      }
    } else if (collectionName === 'bachatAccounts') {
      const response = await fetch(`${API_BASE_URL}/bachat/accounts?size=100`, { headers });
      if (response.ok) {
        const result = await response.json();
        const content = result.content || result.data?.content || [];
        const newAccounts = {};
        content.forEach(acc => {
          newAccounts[acc.customerId] = {
            id: acc.customerId,
            accountId: acc.id, // backend database UUID
            accountNumber: acc.accountNumber,
            customerId: acc.customerId,
            customerName: acc.customerName,
            dailyAmount: acc.dailyAmount,
            startDateKey: acc.startDate,
            startDate: acc.startDate,
            expectedEndDate: acc.expectedEndDate,
            durationMonths: acc.durationMonths,
            maturityReward: acc.configuredRewardAmount,
            interestEligibilityMonths: acc.interestEligibilityMonths,
            interestPercentage: acc.interestPercentage,
            status: acc.status?.toLowerCase() || 'active',
            remarks: acc.remarks || '',
            notes: acc.remarks || '',
            createdAt: acc.createdAt,
          };
        });
        localDb.bachatAccounts = newAccounts;
      }
    } else if (collectionName === 'bachatCollections') {
      const response = await fetch(`${API_BASE_URL}/bachat/collections?size=100`, { headers });
      if (response.ok) {
        const result = await response.json();
        const content = result.content || result.data?.content || [];
        const newCollections = {};
        content.forEach(coll => {
          newCollections[coll.id] = {
            id: coll.id,
            collectionId: coll.id,
            bachatAccountId: coll.bachatAccountId,
            accountNumber: coll.accountNumber,
            customerId: coll.customerId,
            customerName: coll.customerName,
            amount: coll.collectionAmount,
            collectionDate: coll.collectionDate,
            paymentMethod: coll.paymentMethod?.toLowerCase() || 'cash',
            transactionReference: coll.transactionReference || '',
            remarks: coll.remarks || '',
            createdAt: coll.createdAt,
            collectorId: coll.collectorId,
            collectorName: coll.collectorUsername,
          };
        });
        localDb.bachatCollections = newCollections;
      }
    } else if (collectionName === 'bachatSummary') {
      // Sync from backend bachat dashboard
      const response = await fetch(`${API_BASE_URL}/bachat/dashboard`, { headers });
      if (response.ok) {
        const result = await response.json();
        const dash = result.data || result;
        localDb.bachatSummary['main'] = {
          id: 'main',
          activeAccounts: dash.totalActiveAccounts || 0,
          totalCollected: dash.todayTotalCollections || 0,
          totalBachatAmount: dash.totalSavings || 0,
          penalties: dash.totalPenaltyAmount || 0,
          todayCollection: dash.todayTotalCollections || 0,
          todayPendingAmount: dash.totalPendingAmount || 0,
          summaryDayKey: dash.calculatedAsOf || '',
        };
      }
    }
  } catch (err) {
    logApiError(`syncCollectionWithBackend(${collectionName})`, err);
  }
};

const applyQueryConstraints = (items, constraints) => {
  let filtered = [...items];
  
  // Apply where clauses
  const whereClauses = constraints.filter(c => c.type === 'where');
  whereClauses.forEach(clause => {
    const { field, op, value } = clause;
    filtered = filtered.filter(item => {
      const itemVal = item[field];
      if (op === '==') return itemVal === value;
      if (op === '>=') return itemVal >= value;
      if (op === '<=') return itemVal <= value;
      if (op === 'array-contains') {
        return Array.isArray(itemVal) && itemVal.includes(value);
      }
      return true;
    });
  });

  // Apply orderBy
  const orderByClause = constraints.find(c => c.type === 'orderBy');
  if (orderByClause) {
    const { field, dir = 'asc' } = orderByClause;
    filtered.sort((a, b) => {
      const va = a[field];
      const vb = b[field];
      if (va === undefined && vb === undefined) return 0;
      if (va === undefined) return 1;
      if (vb === undefined) return -1;
      if (va < vb) return dir === 'desc' ? 1 : -1;
      if (va > vb) return dir === 'desc' ? -1 : 1;
      return 0;
    });
  }

  // Apply limit
  const limitClause = constraints.find(c => c.type === 'limit');
  if (limitClause) {
    filtered = filtered.slice(0, limitClause.value);
  }

  return filtered;
};

// Firestore Classes / Interfaces
class DocumentReference {
  constructor(collectionName, docId) {
    this.collectionName = collectionName;
    this.docId = docId;
    this.id = docId;
    this.path = `${collectionName}/${docId}`;
  }
}

class CollectionReference {
  constructor(collectionName) {
    this.collectionName = collectionName;
    this.id = collectionName;
    this.path = collectionName;
  }
}

class Query {
  constructor(collectionReference, constraints = []) {
    this.collectionReference = collectionReference;
    this.collectionName = collectionReference.collectionName;
    this.constraints = constraints;
    this.isQuery = true;
  }
}

export function collection(db, collectionName) {
  return new CollectionReference(collectionName);
}

export function doc(dbOrCol, pathOrId, docId) {
  if (dbOrCol instanceof CollectionReference) {
    return new DocumentReference(dbOrCol.collectionName, pathOrId);
  }
  return new DocumentReference(pathOrId, docId);
}

export function query(collectionRef, ...constraints) {
  return new Query(collectionRef, constraints);
}

export function where(field, op, value) {
  return { type: 'where', field, op, value };
}

export function orderBy(field, dir = 'asc') {
  return { type: 'orderBy', field, dir };
}

export function limit(value) {
  return { type: 'limit', value };
}

export function startAfter(doc) {
  return { type: 'startAfter', doc };
}

// Special sentinels
class IncrementSentinel {
  constructor(value) {
    this.value = value;
  }
}
export function increment(value) {
  return new IncrementSentinel(value);
}

class ArrayUnionSentinel {
  constructor(values) {
    this.values = values;
  }
}
export function arrayUnion(...values) {
  return new ArrayUnionSentinel(values);
}

class ArrayRemoveSentinel {
  constructor(values) {
    this.values = values;
  }
}
export function arrayRemove(...values) {
  return new ArrayRemoveSentinel(values);
}

export function serverTimestamp() {
  return new Date().toISOString();
}

export function deleteField() {
  return '__DELETE_FIELD__';
}

// Transaction API
export async function runTransaction(db, updateFunction) {
  const transaction = {
    get: async (docRef) => {
      return getDoc(docRef);
    },
    set: (docRef, data, options) => {
      setDoc(docRef, data, options);
      return transaction;
    },
    update: (docRef, data) => {
      updateDoc(docRef, data);
      return transaction;
    },
    delete: (docRef) => {
      deleteDoc(docRef);
      return transaction;
    }
  };
  return await updateFunction(transaction);
}

// Document Operations
export async function getDoc(docRef) {
  const colName = docRef.collectionName;
  const docId = docRef.docId;

  // Background sync for specific collections on getDoc
  if (['customers', 'bachatAccounts'].includes(colName)) {
    await syncCollectionWithBackend(colName);
  }

  const docData = localDb[colName]?.[docId] || null;
  return {
    id: docId,
    exists: () => docData !== null,
    data: () => docData,
  };
}

export async function getDocs(queryObj) {
  const collectionName = queryObj.collectionName;
  
  if (['customers', 'bachatAccounts', 'bachatCollections'].includes(collectionName)) {
    await syncCollectionWithBackend(collectionName);
  }

  let items = Object.values(localDb[collectionName] || {});
  if (queryObj.isQuery) {
    items = applyQueryConstraints(items, queryObj.constraints);
  }

  return {
    docs: items.map(item => ({
      id: item.id || item.customerId || item.accountId || '',
      exists: () => true,
      data: () => item,
    })),
    empty: items.length === 0,
    size: items.length,
  };
}

// Resolves special sentinels like increment, arrayUnion, deleteField
const resolveSentinels = (currentData = {}, updates = {}) => {
  const resolved = { ...currentData };
  Object.keys(updates).forEach(key => {
    const value = updates[key];
    if (value === '__DELETE_FIELD__') {
      delete resolved[key];
    } else if (value instanceof IncrementSentinel) {
      resolved[key] = (resolved[key] || 0) + value.value;
    } else if (value instanceof ArrayUnionSentinel) {
      const arr = Array.isArray(resolved[key]) ? [...resolved[key]] : [];
      value.values.forEach(v => {
        if (!arr.includes(v)) arr.push(v);
      });
      resolved[key] = arr;
    } else if (value instanceof ArrayRemoveSentinel) {
      const arr = Array.isArray(resolved[key]) ? [...resolved[key]] : [];
      resolved[key] = arr.filter(v => !value.values.includes(v));
    } else {
      resolved[key] = value;
    }
  });
  return resolved;
};

export async function setDoc(docRef, data, options = {}) {
  const colName = docRef.collectionName;
  const docId = docRef.docId;

  if (!localDb[colName]) {
    localDb[colName] = {};
  }

  const existing = localDb[colName][docId] || {};
  const merged = options.merge ? resolveSentinels(existing, data) : resolveSentinels({}, data);
  merged.id = docId;

  // Sync write to Spring Boot backend
  try {
    const headers = getHeaders();
    if (colName === 'customers') {
      // If customer exists in backend, do PUT, else POST
      const exists = Object.keys(localDb.customers).includes(docId);
      const url = exists ? `${API_BASE_URL}/customers/${docId}` : `${API_BASE_URL}/customers`;
      const method = exists ? 'PUT' : 'POST';
      
      const payload = {
        fullName: merged.fullName,
        shopName: merged.shopName || '',
        ownerName: merged.ownerName || '',
        mobile: merged.mobile,
        alternateMobile: merged.alternateMobile || '',
        address: merged.address,
        aadhaarNumber: merged.aadhaarNumber || '',
        panNumber: merged.panNumber || '',
        photoUrl: merged.photoUrl || '',
        notes: merged.notes || '',
      };

      const response = await fetch(url, {
        method,
        headers,
        body: JSON.stringify(payload)
      });
      if (response.ok) {
        const result = await response.json();
        // Update local state with latest response from backend
        merged.customerId = result.data.customerId;
        merged.id = result.data.customerId;
      } else {
        const errJson = await response.json().catch(() => ({}));
        throw new Error(errJson.message || `Failed to sync customer to backend.`);
      }
    } else if (colName === 'bachatAccounts') {
      // Check if account already exists
      const exists = Object.keys(localDb.bachatAccounts).includes(docId);
      if (!exists) {
        // Enrolling a customer in Bachat
        const payload = {
          customerId: merged.customerId,
          dailyAmount: merged.dailyAmount,
          startDate: merged.startDateKey || merged.startDate,
          durationMonths: merged.durationMonths || 60,
          configuredRewardAmount: merged.maturityReward || 0.00,
          interestEligibilityMonths: merged.interestEligibilityMonths || 24,
          interestPercentage: merged.interestPercentage || 0.006,
          remarks: merged.remarks || merged.notes || '',
        };

        const response = await fetch(`${API_BASE_URL}/bachat/accounts`, {
          method: 'POST',
          headers,
          body: JSON.stringify(payload)
        });
        if (response.ok) {
          const result = await response.json();
          merged.accountId = result.id;
        } else {
          const errJson = await response.json().catch(() => ({}));
          throw new Error(errJson.message || 'Failed to enroll customer in Bachat.');
        }
      } else {
        // Updating bachat account
        const accountUUID = existing.accountId;
        if (accountUUID) {
          const payload = {
            dailyAmount: merged.dailyAmount,
            startDate: merged.startDateKey || merged.startDate,
            durationMonths: merged.durationMonths,
            configuredRewardAmount: merged.maturityReward || 0.00,
            interestEligibilityMonths: merged.interestEligibilityMonths,
            interestPercentage: merged.interestPercentage,
            remarks: merged.remarks || merged.notes || '',
          };
          await fetch(`${API_BASE_URL}/bachat/accounts/${accountUUID}`, {
            method: 'PUT',
            headers,
            body: JSON.stringify(payload)
          });
        }
      }
    } else if (colName === 'bachatClosures') {
      // Permanent closure of a Bachat Account
      // Resolve bachat account UUID from cache
      const account = localDb.bachatAccounts[docId];
      const accountUUID = account?.accountId;
      if (accountUUID) {
        const payload = {
          remarks: merged.remarks || merged.notes || ''
        };
        const response = await fetch(`${API_BASE_URL}/bachat/closure/${accountUUID}`, {
          method: 'POST',
          headers,
          body: JSON.stringify(payload)
        });
        if (!response.ok) {
          const errJson = await response.json().catch(() => ({}));
          throw new Error(errJson.message || 'Failed to close Bachat account.');
        }
      }
    }
  } catch (err) {
    logApiError(`setDoc(${colName}, ${docId})`, err);
    throw err;
  }

  localDb[colName][docId] = merged;
  saveToLocalStorage(colName);
  triggerCollectionListeners(colName);
  return Promise.resolve();
}

export async function updateDoc(docRef, data) {
  return setDoc(docRef, data, { merge: true });
}

export async function deleteDoc(docRef) {
  const colName = docRef.collectionName;
  const docId = docRef.docId;

  if (localDb[colName]?.[docId]) {
    delete localDb[colName][docId];
    saveToLocalStorage(colName);
    triggerCollectionListeners(colName);
  }
  return Promise.resolve();
}

export async function addDoc(collectionRef, data) {
  const colName = collectionRef.collectionName;
  const docId = Math.random().toString(36).substring(2, 15);
  const docRef = new DocumentReference(colName, docId);

  // If adding a bachat collection
  if (colName === 'bachatCollections') {
    try {
      const headers = getHeaders();
      // Resolve bachat account database UUID from customerId
      const customerId = data.customerId;
      const account = localDb.bachatAccounts[customerId];
      const accountUUID = account?.accountId;
      
      if (!accountUUID) {
        throw new Error(`Bachat account not found locally for customer ${customerId}`);
      }

      const payload = {
        bachatAccountId: accountUUID,
        collectionDate: data.collectionDate,
        collectionAmount: data.amount,
        paymentMethod: data.paymentMethod?.toUpperCase() || 'CASH',
        transactionReference: data.transactionReference || '',
        remarks: data.remarks || '',
      };

      const response = await fetch(`${API_BASE_URL}/bachat/collections`, {
        method: 'POST',
        headers,
        body: JSON.stringify(payload)
      });
      if (response.ok) {
        const result = await response.json();
        data.collectionId = result.id;
        data.id = result.id;
      } else {
        const errJson = await response.json().catch(() => ({}));
        throw new Error(errJson.message || 'Failed to submit Bachat collection.');
      }
    } catch (err) {
      logApiError('addDoc(bachatCollections)', err);
      throw err;
    }
  }

  await setDoc(docRef, data);
  return docRef;
}

export function initializeFirestore(app, config) {
  return {};
}

export function persistentLocalCache(config) {
  return {};
}

export function persistentMultipleTabManager() {
  return {};
}
