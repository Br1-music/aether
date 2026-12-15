/**
 * Aether Web — IndexedDB Persistent Cache Layer
 * Stores parsed playlists, precomputed category indexes, and local M3U raw files
 * in IndexedDB instead of localStorage (eliminating the 5 MB quota limit and
 * enabling instant startup from cache).
 */

const DB_NAME = 'aether_web_db_v1';
const DB_VERSION = 1;
const STORE_CATALOGS = 'catalogs';
const STORE_RAW_SOURCES = 'rawSources';

let dbPromise = null;

function isIndexedDbSupported() {
  return typeof indexedDB !== 'undefined' && indexedDB !== null;
}

function openDatabase() {
  if (!isIndexedDbSupported()) {
    return Promise.resolve(null);
  }
  if (dbPromise) return dbPromise;

  dbPromise = new Promise((resolve) => {
    try {
      const request = indexedDB.open(DB_NAME, DB_VERSION);

      request.onupgradeneeded = (event) => {
        const db = event.target.result;
        if (!db.objectStoreNames.contains(STORE_CATALOGS)) {
          db.createObjectStore(STORE_CATALOGS, { keyPath: 'profileId' });
        }
        if (!db.objectStoreNames.contains(STORE_RAW_SOURCES)) {
          db.createObjectStore(STORE_RAW_SOURCES, { keyPath: 'profileId' });
        }
      };

      request.onsuccess = () => {
        const db = request.result;
        db.onversionchange = () => {
          db.close();
          dbPromise = null;
        };
        resolve(db);
      };

      request.onerror = () => {
        dbPromise = null;
        resolve(null);
      };

      request.onblocked = () => {
        resolve(null);
      };
    } catch {
      dbPromise = null;
      resolve(null);
    }
  });

  return dbPromise;
}

function runTransaction(storeName, mode, operation) {
  return openDatabase().then((db) => {
    if (!db) return null;
    return new Promise((resolve) => {
      try {
        const tx = db.transaction(storeName, mode);
        const store = tx.objectStore(storeName);
        const req = operation(store);

        let result = null;
        if (req) {
          req.onsuccess = () => {
            result = req.result ?? null;
          };
          req.onerror = () => {
            result = null;
          };
        }

        tx.oncomplete = () => resolve(result);
        tx.onerror = () => resolve(null);
        tx.onabort = () => resolve(null);
      } catch {
        resolve(null);
      }
    });
  });
}

/**
 * Retrieve cached parsed catalog & precomputed categories for a profile.
 * @param {string} profileId
 * @returns {Promise<{profileId:string, live:Array, movies:Array, series:Array, categories:Object, updatedAt:number}|null>}
 */
export async function getCachedCatalog(profileId) {
  if (!profileId) return null;
  const record = await runTransaction(STORE_CATALOGS, 'readonly', (store) => store.get(profileId));
  if (!record || !Array.isArray(record.live) || !Array.isArray(record.movies) || !Array.isArray(record.series)) {
    return null;
  }
  return record;
}

/**
 * Persist parsed catalog and precomputed categories to IndexedDB.
 * @param {string} profileId
 * @param {{live:Array, movies:Array, series:Array, categories:Object}} catalogData
 */
export async function saveCachedCatalog(profileId, catalogData) {
  if (!profileId || !catalogData) return false;
  const record = {
    profileId,
    live: catalogData.live || [],
    movies: catalogData.movies || [],
    series: catalogData.series || [],
    categories: catalogData.categories || { live: [], movies: [], series: [] },
    updatedAt: Date.now(),
  };
  await runTransaction(STORE_CATALOGS, 'readwrite', (store) => store.put(record));
  return true;
}

/**
 * Delete cached catalog for a specific profile.
 */
export async function deleteCachedCatalog(profileId) {
  if (!profileId) return;
  await runTransaction(STORE_CATALOGS, 'readwrite', (store) => store.delete(profileId));
}

/**
 * Persist raw local M3U content in IndexedDB (for M3U_INLINE profiles).
 */
export async function saveRawM3uSource(profileId, rawM3u) {
  if (!profileId || typeof rawM3u !== 'string') return false;
  await runTransaction(STORE_RAW_SOURCES, 'readwrite', (store) =>
    store.put({ profileId, rawM3u, updatedAt: Date.now() })
  );
  return true;
}

/**
 * Retrieve raw local M3U content from IndexedDB.
 */
export async function getRawM3uSource(profileId) {
  if (!profileId) return null;
  const record = await runTransaction(STORE_RAW_SOURCES, 'readonly', (store) => store.get(profileId));
  return record && typeof record.rawM3u === 'string' ? record.rawM3u : null;
}

/**
 * Delete raw local M3U content from IndexedDB.
 */
export async function deleteRawM3uSource(profileId) {
  if (!profileId) return;
  await runTransaction(STORE_RAW_SOURCES, 'readwrite', (store) => store.delete(profileId));
}

/**
 * Delete all cached data (both parsed catalog and raw M3U) for a profile.
 */
export async function clearProfileIndexedData(profileId) {
  await Promise.all([deleteCachedCatalog(profileId), deleteRawM3uSource(profileId)]);
}

/**
 * Clear all cached parsed catalogs from IndexedDB (keeps raw local M3U sources intact).
 */
export async function clearAllCachedCatalogs() {
  await runTransaction(STORE_CATALOGS, 'readwrite', (store) => store.clear());
}
