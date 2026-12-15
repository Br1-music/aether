// Runtime configuration injected at deploy time (keeps optional custom keys out of source control).
// TheSportsDB API v1 free tier uses public key '123' out of the box; optional Patreon key can be injected via secrets.THESPORTSDB_API_KEY.
window.__AETHER_THESPORTSDB_KEY__ = window.__AETHER_THESPORTSDB_KEY__ || '123';
